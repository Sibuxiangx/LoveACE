package diagnostics

import (
	"context"
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"html"
	"regexp"
	"strings"
	"sync"
	"time"
	"unicode/utf8"

	"github.com/Sibuxiangx/loveace-analytics-server/internal/r2"
)

const (
	Schema          = "loveace.login-diagnostics/v1"
	MaxBytes        = 1048576
	TTL             = 3 * 24 * time.Hour
	cleanupPageSize = 1000
	cleanupMaxScan  = 5000
)

var validOutcomes = map[string]string{
	"success":                "登录成功",
	"invalidCredentials":     "账号或密码错误",
	"captchaRequired":        "需要验证码",
	"captchaInvalid":         "验证码错误",
	"passwordChangeRequired": "需要修改密码",
	"network":                "网络错误",
	"other":                  "其他失败",
	"cancelled":              "已取消",
	"unfinished":             "未完成",
}

type AppInfo struct {
	Platform string `json:"platform"`
	Version  string `json:"version"`
	Build    string `json:"build"`
}

type DeviceInfo struct {
	Model     string `json:"model"`
	OS        string `json:"os"`
	OSVersion string `json:"osVersion"`
	Timezone  string `json:"timezone"`
	Locale    string `json:"locale"`
}

type Attempt struct {
	ID        string   `json:"id"`
	StartedAt string   `json:"startedAt"`
	EndedAt   *string  `json:"endedAt"`
	Account   string   `json:"account"`
	Mode      string   `json:"mode"`
	Outcome   string   `json:"outcome"`
	Message   *string  `json:"message"`
	HTTPCount int      `json:"httpCount"`
	Lines     []string `json:"lines"`
}

type DiagnosticV1 struct {
	Schema    string     `json:"schema"`
	CreatedAt string     `json:"createdAt"`
	App       AppInfo    `json:"app"`
	Device    DeviceInfo `json:"device"`
	Attempts  []Attempt  `json:"attempts"`
}

type Stored struct {
	ID        string `json:"id"`
	URL       string `json:"url"`
	LLMURL    string `json:"llmUrl"`
	ExpiresAt string `json:"expiresAt"`
}

type metaInfo struct {
	ID         string
	UploadedAt string
	ExpiresAt  string
}

var (
	isoRe              = regexp.MustCompile(`^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d{1,9})?)?(Z|[+-]\d{2}:\d{2})$`)
	uuidRe             = regexp.MustCompile(`^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$`)
	placeholderStartRe = regexp.MustCompile(`^<[^<>]+>`)
	placeholderRe      = regexp.MustCompile(`<[^<>]*>`)
	sensitiveKVRules   = []*regexp.Regexp{
		regexp.MustCompile(`(?i)(?:password|passwd|pwd)[ \t]*=`),
		regexp.MustCompile(`(?i)cookie[ \t]*(?::[ \t]*|=)`),
		regexp.MustCompile(`(?i)(?:jsessionid|twfid|ticket|token|captcha|rand_code)[ \t]*=`),
	}
	sensitiveXMLRules = []*regexp.Regexp{
		regexp.MustCompile(`(?i)<twfid\b[^>]*>[^<\r\n]+</twfid>`),
		regexp.MustCompile(`(?i)<jsessionid\b[^>]*>[^<\r\n]+</jsessionid>`),
		regexp.MustCompile(`(?i)<token\b[^>]*>[^<\r\n]+</token>`),
		regexp.MustCompile(`(?i)<password\b[^>]*>[^<\r\n]+</password>`),
		regexp.MustCompile(`(?i)<passwd\b[^>]*>[^<\r\n]+</passwd>`),
		regexp.MustCompile(`(?i)<pwd\b[^>]*>[^<\r\n]+</pwd>`),
		regexp.MustCompile(`(?i)<cookie\b[^>]*>[^<\r\n]+</cookie>`),
		regexp.MustCompile(`(?i)<ticket\b[^>]*>[^<\r\n]+</ticket>`),
	}
	longTokenRe = regexp.MustCompile(`[A-Za-z0-9+/=_-]{40,}`)
	digitRe     = regexp.MustCompile(`\d`)
)

// Parse validates raw JSON against DiagnosticV1 and runs the sensitive-content guard.
// Returns (value, "") on success, or (nil, "invalid_schema"|"sensitive_content_detected").
func Parse(body []byte) (*DiagnosticV1, string) {
	var raw any
	dec := json.NewDecoder(strings.NewReader(string(body)))
	dec.UseNumber()
	if err := dec.Decode(&raw); err != nil {
		return nil, "invalid_schema"
	}
	val, ok := validateDiagnostic(raw)
	if !ok {
		return nil, "invalid_schema"
	}
	for _, a := range val.Attempts {
		if a.Message != nil && HasSensitiveText(*a.Message) {
			return nil, "sensitive_content_detected"
		}
		for _, line := range a.Lines {
			if HasSensitiveText(line) {
				return nil, "sensitive_content_detected"
			}
		}
	}
	return val, ""
}

func HasSensitiveText(value string) bool {
	for _, rule := range sensitiveKVRules {
		matches := rule.FindAllStringIndex(value, -1)
		for _, loc := range matches {
			rest := strings.TrimLeft(value[loc[1]:], `"'`)
			idx := strings.IndexAny(rest, " \t\r\n&\"'")
			tok := rest
			if idx >= 0 {
				tok = rest[:idx]
			}
			if tok != "" && !placeholderStartRe.MatchString(tok) {
				return true
			}
		}
	}
	for _, xmlRule := range sensitiveXMLRules {
		if xmlRule.MatchString(value) {
			return true
		}
	}
	cleaned := placeholderRe.ReplaceAllString(value, " ")
	for _, run := range longTokenRe.FindAllString(cleaned, -1) {
		if digitRe.MatchString(run) {
			return true
		}
	}
	return false
}

func validateDiagnostic(raw any) (*DiagnosticV1, bool) {
	root, ok := objectWith(raw, []string{"schema", "createdAt", "app", "device", "attempts"}, nil)
	if !ok {
		return nil, false
	}
	schema, ok := root["schema"].(string)
	if !ok || schema != Schema {
		return nil, false
	}
	createdAt, ok := isoTime(root["createdAt"])
	if !ok {
		return nil, false
	}
	appMap, ok := objectWith(root["app"], []string{"platform", "version", "build"}, nil)
	if !ok {
		return nil, false
	}
	platform, ok := appMap["platform"].(string)
	if !ok || (platform != "ios" && platform != "android") {
		return nil, false
	}
	appVer, ok := textField(appMap["version"], 20)
	if !ok {
		return nil, false
	}
	appBuild, ok := textField(appMap["build"], 20)
	if !ok {
		return nil, false
	}
	devMap, ok := objectWith(root["device"], []string{"model", "os", "osVersion", "timezone", "locale"}, nil)
	if !ok {
		return nil, false
	}
	model, ok := textField(devMap["model"], 64)
	if !ok {
		return nil, false
	}
	osName, ok := textField(devMap["os"], 32)
	if !ok {
		return nil, false
	}
	osVer, ok := textField(devMap["osVersion"], 32)
	if !ok {
		return nil, false
	}
	tz, ok := textField(devMap["timezone"], 8)
	if !ok {
		return nil, false
	}
	locale, ok := textField(devMap["locale"], 32)
	if !ok {
		return nil, false
	}
	rawAttempts, ok := root["attempts"].([]any)
	if !ok || len(rawAttempts) < 1 || len(rawAttempts) > 10 {
		return nil, false
	}
	attempts := make([]Attempt, 0, len(rawAttempts))
	for _, item := range rawAttempts {
		a, ok := validateAttempt(item)
		if !ok {
			return nil, false
		}
		attempts = append(attempts, a)
	}
	return &DiagnosticV1{
		Schema:    Schema,
		CreatedAt: createdAt,
		App:       AppInfo{Platform: platform, Version: appVer, Build: appBuild},
		Device:    DeviceInfo{Model: model, OS: osName, OSVersion: osVer, Timezone: tz, Locale: locale},
		Attempts:  attempts,
	}, true
}

func validateAttempt(raw any) (Attempt, bool) {
	m, ok := objectWith(
		raw,
		[]string{"id", "startedAt", "endedAt", "account", "mode", "outcome", "message", "httpCount", "lines"},
		[]string{"endedAt", "message"},
	)
	if !ok {
		return Attempt{}, false
	}
	id, ok := m["id"].(string)
	if !ok || !uuidRe.MatchString(id) {
		return Attempt{}, false
	}
	startedAt, ok := isoTime(m["startedAt"])
	if !ok {
		return Attempt{}, false
	}
	var endedAt *string
	if v, exists := m["endedAt"]; exists && v != nil {
		s, ok := isoTime(v)
		if !ok {
			return Attempt{}, false
		}
		endedAt = &s
	}
	account, ok := textField(m["account"], 16)
	if !ok {
		return Attempt{}, false
	}
	mode, ok := textField(m["mode"], 16)
	if !ok {
		return Attempt{}, false
	}
	outcome, ok := m["outcome"].(string)
	if !ok {
		return Attempt{}, false
	}
	if _, valid := validOutcomes[outcome]; !valid {
		return Attempt{}, false
	}
	var message *string
	if v, exists := m["message"]; exists && v != nil {
		s, ok := textField(v, 500)
		if !ok {
			return Attempt{}, false
		}
		message = &s
	}
	httpCount, ok := intField(m["httpCount"], 0, 10000)
	if !ok {
		return Attempt{}, false
	}
	rawLines, ok := m["lines"].([]any)
	if !ok || len(rawLines) > 300 {
		return Attempt{}, false
	}
	lines := make([]string, 0, len(rawLines))
	for _, l := range rawLines {
		s, ok := textField(l, 4000)
		if !ok {
			return Attempt{}, false
		}
		lines = append(lines, s)
	}
	return Attempt{
		ID:        id,
		StartedAt: startedAt,
		EndedAt:   endedAt,
		Account:   account,
		Mode:      mode,
		Outcome:   outcome,
		Message:   message,
		HTTPCount: httpCount,
		Lines:     lines,
	}, true
}

func objectWith(v any, keys []string, optional []string) (map[string]any, bool) {
	m, ok := v.(map[string]any)
	if !ok || m == nil {
		return nil, false
	}
	allowed := make(map[string]bool, len(keys))
	for _, k := range keys {
		allowed[k] = true
	}
	opt := make(map[string]bool, len(optional))
	for _, k := range optional {
		opt[k] = true
	}
	for k := range m {
		if !allowed[k] {
			return nil, false
		}
	}
	for _, k := range keys {
		if !opt[k] {
			if _, exists := m[k]; !exists {
				return nil, false
			}
		}
	}
	return m, true
}

func textField(v any, maxRunes int) (string, bool) {
	s, ok := v.(string)
	if !ok || utf8.RuneCountInString(s) > maxRunes {
		return "", false
	}
	return s, true
}

func intField(v any, minVal, maxVal int) (int, bool) {
	num, ok := v.(json.Number)
	if !ok {
		return 0, false
	}
	if strings.ContainsAny(num.String(), ".eE") {
		return 0, false
	}
	n, err := num.Int64()
	if err != nil || int(n) < minVal || int(n) > maxVal {
		return 0, false
	}
	return int(n), true
}

func isoTime(v any) (string, bool) {
	s, ok := v.(string)
	if !ok || !isoRe.MatchString(s) {
		return "", false
	}
	if _, err := time.Parse(time.RFC3339Nano, s); err != nil {
		if _, err2 := time.Parse("2006-01-02T15:04Z07:00", s); err2 != nil {
			return "", false
		}
	}
	return s, true
}

func newID() (string, error) {
	b := make([]byte, 12)
	if _, err := rand.Read(b); err != nil {
		return "", err
	}
	return hex.EncodeToString(b), nil
}

func Store(ctx context.Context, client *r2.Client, bucket, publicBase string, body []byte, value *DiagnosticV1, now time.Time) (Stored, error) {
	id, err := newID()
	if err != nil {
		return Stored{}, err
	}
	expires := now.UTC().Add(TTL)
	meta := metaInfo{
		ID:         id,
		UploadedAt: now.UTC().Format(time.RFC3339Nano),
		ExpiresAt:  expires.Format("2006-01-02T15:04:05.000Z"),
	}
	htmlBody := []byte(renderDiagHTML(value, meta))
	mdBody := []byte(renderLLMMarkdown(value, meta))

	type uploadJob struct {
		key string
		ct  string
		dat []byte
	}
	jobs := []uploadJob{
		{id + "/diagnostic.json", "application/json; charset=utf-8", body},
		{id + "/diag.html", "text/html; charset=utf-8", htmlBody},
		{id + "/llm.md", "text/markdown; charset=utf-8", mdBody},
	}
	var wg sync.WaitGroup
	errs := make(chan error, len(jobs))
	for _, j := range jobs {
		wg.Add(1)
		go func(job uploadJob) {
			defer wg.Done()
			if err := client.PutObject(ctx, bucket, job.key, job.ct, job.dat); err != nil {
				errs <- err
			}
		}(j)
	}
	wg.Wait()
	close(errs)
	for err := range errs {
		if err != nil {
			return Stored{}, err
		}
	}

	base := strings.TrimRight(publicBase, "/")
	return Stored{
		ID:        id,
		URL:       fmt.Sprintf("%s/%s/diag.html", base, id),
		LLMURL:    fmt.Sprintf("%s/%s/llm.md", base, id),
		ExpiresAt: meta.ExpiresAt,
	}, nil
}

func CleanupExpired(ctx context.Context, client *r2.Client, bucket string, now time.Time) (int, error) {
	if !client.Enabled() {
		return 0, nil
	}
	cutoff := now.Add(-TTL)
	cursor := ""
	scanned := 0
	deleted := 0
	for {
		page, err := client.ListObjects(ctx, bucket, "", cursor, cleanupPageSize)
		if err != nil {
			return deleted, err
		}
		for _, obj := range page.Objects {
			if !obj.LastModified.IsZero() && obj.LastModified.Before(cutoff) {
				if err := client.DeleteObject(ctx, bucket, obj.Key); err == nil {
					deleted++
				}
			}
		}
		scanned += len(page.Objects)
		if !page.Truncated || page.Cursor == "" || scanned >= cleanupMaxScan {
			break
		}
		cursor = page.Cursor
	}
	return deleted, nil
}

func outcomeTone(outcome string) string {
	switch outcome {
	case "success":
		return "ok"
	case "cancelled", "unfinished":
		return "muted"
	default:
		return "fail"
	}
}

const diagCSS = `
:root{color-scheme:light;--shell:#16161a;--paper:#f5f4f1;--card:#fffefa;--ink:#1c1c1e;--muted:#6e6e73;--line:#e7e2dc;--soft:#ece8e1;--orange:#f4511e;--ok:#2e7d4f;--fail:#c62828;--mono:ui-monospace,"SFMono-Regular","JetBrains Mono",Menlo,Consolas,monospace;--sans:ui-sans-serif,-apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif}
*{box-sizing:border-box}
body{margin:0;min-height:100vh;background:radial-gradient(circle at 12% 0%,rgba(244,81,30,.18),transparent 28rem),linear-gradient(135deg,#101014 0%,var(--shell) 48%,#24201d 100%);color:var(--ink);font-family:var(--sans)}
.shell{width:min(1100px,calc(100vw - 32px));margin:24px auto;border:1px solid rgba(255,255,255,.12);background:rgba(22,22,26,.72);box-shadow:0 24px 80px rgba(0,0,0,.28)}
.topbar{padding:16px 20px;display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap;color:#f8f3ed}
.brand-title{font-size:15px;font-weight:760;letter-spacing:.02em}
.brand-subtitle{margin-top:2px;color:rgba(248,243,237,.62);font:12px/1.2 var(--mono);overflow-wrap:anywhere}
.dot{display:inline-block;width:8px;height:8px;margin-right:8px;border-radius:999px;background:var(--orange);box-shadow:0 0 18px rgba(244,81,30,.64)}
.live{color:rgba(248,243,237,.78);font:12px/1 var(--mono)}
.workspace{background:var(--paper);padding:18px}
.grid{display:grid;gap:14px}
.metrics{grid-template-columns:repeat(6,minmax(0,1fr))}
.card{min-width:0;background:var(--card);border:1px solid var(--line);border-radius:8px;box-shadow:0 1px 0 rgba(28,28,30,.04),0 10px 28px rgba(28,28,30,.045)}
.metric{padding:14px 16px;min-height:96px}
.label{color:var(--muted);font-size:12px;font-weight:680;letter-spacing:.08em;text-transform:uppercase}
.value{margin-top:10px;font:700 16px/1.35 var(--mono);overflow-wrap:anywhere}
.attempts{display:grid;gap:14px;margin-top:14px}
.attempt{padding:16px 18px}
.attempt-head{display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:12px}
.badge{display:inline-block;border-radius:999px;padding:6px 11px;font:700 12px/1 var(--mono);color:#fff}
.badge.ok{background:var(--ok)}
.badge.fail{background:var(--fail)}
.badge.muted{background:#8a8a8f}
.stamp{color:var(--muted);font:12px/1.4 var(--mono);overflow-wrap:anywhere}
.kv{display:grid;grid-template-columns:96px minmax(0,1fr);gap:8px 12px;margin:0 0 12px;font-size:14px}
.kv dt{color:var(--muted)}
.kv dd{margin:0;overflow-wrap:anywhere}
details{border-top:1px dashed #ddd6ce;padding-top:10px}
summary{cursor:pointer;color:var(--muted);font:12px/1.4 var(--mono)}
pre{margin:10px 0 0;padding:12px;background:var(--soft);border:1px solid var(--line);border-radius:6px;font:12px/1.5 var(--mono);white-space:pre-wrap;overflow-wrap:anywhere;word-break:break-word}
.privacy{margin-top:16px;padding-top:14px;border-top:1px dashed #ddd6ce;color:var(--muted);font:11px/1.45 var(--mono);overflow-wrap:anywhere}
@media (max-width:900px){.metrics{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media (max-width:560px){.shell{width:min(100vw - 20px,760px);margin:10px auto}.workspace{padding:10px}.metrics{grid-template-columns:1fr}.kv{grid-template-columns:1fr}}
`

func renderMetric(label, value string) string {
	return fmt.Sprintf(`<article class="card metric"><div class="label">%s</div><div class="value">%s</div></article>`,
		html.EscapeString(label), html.EscapeString(value))
}

func renderAttempt(a Attempt, idx int) string {
	tone := outcomeTone(a.Outcome)
	label := validOutcomes[a.Outcome]
	ended := "未结束"
	if a.EndedAt != nil {
		ended = *a.EndedAt
	}
	reason := label
	if a.Message != nil {
		reason = *a.Message
	}
	return fmt.Sprintf(`<article class="card attempt">
<div class="attempt-head"><span class="badge %s">%s</span><span class="stamp">第 %d 次 · %s</span></div>
<dl class="kv">
<dt>结束时间</dt><dd>%s</dd>
<dt>账号</dt><dd>%s</dd>
<dt>模式</dt><dd>%s</dd>
<dt>原因</dt><dd>%s</dd>
<dt>HTTP 请求</dt><dd>%d 次</dd>
</dl>
<details><summary>查看日志（%d 行）</summary><pre>%s</pre></details>
</article>`,
		tone, html.EscapeString(label), idx+1, html.EscapeString(a.StartedAt),
		html.EscapeString(ended), html.EscapeString(a.Account), html.EscapeString(a.Mode),
		html.EscapeString(reason), a.HTTPCount, len(a.Lines), html.EscapeString(strings.Join(a.Lines, "\n")))
}

func renderDiagHTML(v *DiagnosticV1, meta metaInfo) string {
	failures := 0
	attemptHTML := make([]string, 0, len(v.Attempts))
	for i, a := range v.Attempts {
		if outcomeTone(a.Outcome) == "fail" {
			failures++
		}
		attemptHTML = append(attemptHTML, renderAttempt(a, i))
	}
	return fmt.Sprintf(`<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<meta name="robots" content="noindex,nofollow" />
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'" />
<title>LoveACE 登录诊断</title>
<style>%s</style>
</head>
<body>
<main class="shell">
<header class="topbar">
<div><div class="brand-title">LoveACE 登录诊断</div><div class="brand-subtitle">LOGIN_DIAGNOSTIC · %s</div></div>
<div class="live"><span class="dot"></span>%s</div>
</header>
<section class="workspace">
<section class="grid metrics">
%s
%s
%s
%s
%s
%s
</section>
<section class="attempts">
%s
</section>
<footer class="privacy">内容已脱敏：学号仅显示部分，密码、Cookie、令牌等已替换为占位符。链接 3 天后失效。</footer>
</section>
</main>
</body>
</html>
`,
		diagCSS,
		html.EscapeString(meta.ID),
		html.EscapeString("上传于 "+v.CreatedAt),
		renderMetric("应用版本", fmt.Sprintf("%s %s (%s)", v.App.Platform, v.App.Version, v.App.Build)),
		renderMetric("设备", fmt.Sprintf("%s · %s %s", v.Device.Model, v.Device.OS, v.Device.OSVersion)),
		renderMetric("上传时间", v.CreatedAt),
		renderMetric("过期时间", meta.ExpiresAt),
		renderMetric("登录次数", fmt.Sprintf("%d", len(v.Attempts))),
		renderMetric("失败次数", fmt.Sprintf("%d", failures)),
		strings.Join(attemptHTML, "\n"),
	)
}

func mdText(s string) string {
	s = strings.ReplaceAll(s, "\r\n", " ")
	s = strings.ReplaceAll(s, "\n", " ")
	return strings.ReplaceAll(s, "`", "\\`")
}

func renderLLMMarkdown(v *DiagnosticV1, meta metaInfo) string {
	failures := 0
	var attemptsBuf strings.Builder
	for i, a := range v.Attempts {
		if outcomeTone(a.Outcome) == "fail" {
			failures++
		}
		label := validOutcomes[a.Outcome]
		reason := "无"
		if a.Message != nil {
			reason = mdText(*a.Message)
		}
		ended := "未结束"
		if a.EndedAt != nil {
			ended = mdText(*a.EndedAt)
		}
		body := "（无日志）"
		if len(a.Lines) > 0 {
			body = strings.ReplaceAll(strings.Join(a.Lines, "\n"), "```", "\\`\\`\\`")
		}
		fmt.Fprintf(&attemptsBuf, "### 第 %d 次登录 · %s\n\n- 结果：%s（outcome: %s）\n- 原因：%s\n- 账号：%s\n- 模式：%s\n- 开始：%s；结束：%s\n- httpCount：%d\n- 日志（%d 行）：\n\n```text\n%s\n```\n\n",
			i+1, mdText(a.StartedAt), mdText(label), mdText(a.Outcome), reason,
			mdText(a.Account), mdText(a.Mode), mdText(a.StartedAt), ended, a.HTTPCount, len(a.Lines), body)
	}
	return fmt.Sprintf(`# LoveACE 登录诊断 %s

## 用途说明

本文件是用户在 LoveACE 登录失败后主动分享的脱敏诊断日志，用于分析登录失败原因。内容已脱敏，链接 3 天后失效。

## 占位符图例

- `+"`<Password>`"+`、`+"`<SetCookie>`"+`、`+"`<Lt>`"+` 等 `+"`<…>`"+`：该字段已被遮挡（密码、Cookie、令牌、验证码等）。
- `+"`xx****xx`"+`：学号，中间部分已被遮挡。
- `+"`[服务名]/路径`"+`：压缩后的服务地址，例如 `+"`[vpn]/por/login_auth.csp`"+`。

## 设备与应用

- 应用：%s %s (build %s)
- 设备：%s，%s %s
- 时区：%s；语言：%s
- 上传时间：%s；过期时间：%s
- 登录次数：%d；失败次数：%d

## 登录记录

%s## 分析清单

1. 先看 EC/UAAP 存在性标志：对照各次登录的模式字段与日志中的 EC、UAAP 相关记录，判断学校入口是否存在。
2. 再看网络错误与超时：outcome 为 network，或日志中出现超时、连接失败、非 200 状态的记录。
3. 验证码流程：关注 captchaRequired、captchaInvalid 及日志中验证码相关步骤。
4. 学校改密：关注 passwordChangeRequired 及日志中的改密提示。
5. 结论与建议：综合以上信息给出可能原因与处理建议；若信息不足，说明还需要哪些日志。
`,
		mdText(meta.ID),
		mdText(v.App.Platform), mdText(v.App.Version), mdText(v.App.Build),
		mdText(v.Device.Model), mdText(v.Device.OS), mdText(v.Device.OSVersion),
		mdText(v.Device.Timezone), mdText(v.Device.Locale),
		mdText(v.CreatedAt), mdText(meta.ExpiresAt),
		len(v.Attempts), failures,
		attemptsBuf.String(),
	)
}

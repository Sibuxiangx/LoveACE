# LoveACE Release Publisher

`manifest_v2.json` is the canonical release and semester document. The
publisher derives the legacy OTA document required by shipped clients.

## Public Objects

| Object | Purpose |
| --- | --- |
| `loveace/manifest_v2.json` | Canonical v2 manifest |
| `loveace/manifest.json` | Legacy OTA projection |
| `loveace/download.html` | Canonical manifest v2 download page |
| `loveace/download_page_v2.html` | Alias of the manifest v2 download page |
| `loveace/qq_group_v1.json` | Independent QQ group manifest; not referenced by `manifest_v2.json` |
| `loveace/assets/qq-group-<hash>.png` | QQ group QR image, content-addressed |

Native release URLs must use `https://release.loveace.top`. The publisher
rejects any other `CDN_BASE_URL` and stores immutable artifacts under:

```text
loveace/releases/<platform>/<version>/<build>/<filename>
```

Linux artifacts additionally include their SHA-256 as a directory before the
filename. This keeps already-published files unchanged when a Linux build is
retried with different bytes; failed uploads can leave unreferenced objects.
Linux builds must increase: duplicate or older builds are rejected before upload.
Publish a new build to roll back a code change. Manifest v2 and its legacy
projection are separate writes. If only the legacy write failed, verify the v2
record and its files, then use `bootstrap` to regenerate the projection.

Consumers read metadata from
`https://loveace.linota.cn/loveace/manifest_v2.json` first and fall back to
`https://release.loveace.top/loveace/manifest_v2.json`. This EdgeOne-first
policy applies only to metadata; native artifact URLs remain on the canonical
release host.

`semesters.json` in this directory is the authoring source for the nested v2
semester section. The existing Aliyun OSS semester endpoint remains online but
is no longer updated by this repository.

## Migration

The first `bootstrap` or release command reads the existing
`loveace/manifest.json` when `manifest_v2.json` does not exist. It imports the
current platform releases and the checked-in semester data, rewrites native
release origins to `release.loveace.top`, then publishes v2 and the legacy OTA
projection.

```bash
uv run python cli.py bootstrap
```

Do not edit a legacy projection directly. A later v2 publication will replace
it.

## Commands

```bash
# Native release
uv run python cli.py release \
  --platform android \
  --version 1.1.19 \
  --build 10119 \
  --file app-release.apk \
  --changelog "更新内容"

# Linux: one release with three artifacts; the first is the legacy OTA link.
uv run python cli.py release \
  --platform linux --arch x86_64 --version 2.0.0 --build 20000 \
  --file LoveACE-Go-2.0.0-x86_64.AppImage \
  --file loveace-go_2.0.0_amd64.deb \
  --file loveace-go-2.0.0-1.x86_64.rpm

# TestFlight or web destination
uv run python cli.py web-release \
  --platform ios \
  --version 1.1 \
  --build 10 \
  --kind testflight \
  --url https://testflight.apple.com/join/example

# Global app announcement
uv run python cli.py announce \
  --id maintenance-202607 \
  --title "维护公告" \
  --content "维护内容" \
  --platform all \
  --surface app

# Platform download-page announcement
uv run python cli.py announce \
  --id android-install-202607 \
  --title "Android 安装提示" \
  --content "安装说明" \
  --platform android \
  --surface download

# Pre-login notice (mobile login banner; used for school outages, forced
# password change, etc. Desktop clients ignore it)
uv run python cli.py prelogin-notice \
  --title "校园网维护中" \
  --content "登录可能失败，请稍后再试" \
  --level warning

# Disable and remove the pre-login notice
uv run python cli.py clear-prelogin-notice

# Publish the checked-in semester data into manifest v2
uv run python cli.py sync-semesters
```

## Pre-login notice

`manifest_v2.json` 顶层的可选字段 `prelogin_notice`，仅在移动端（Android/iOS）
登录页显示，桌面端客户端会忽略它：

```json
{
  "prelogin_notice": {
    "enabled": true,
    "level": "warning",
    "title": "校园网维护中",
    "content": "登录可能失败，请稍后再试",
    "updated_at": "2026-10-19T12:00:00Z"
  }
}
```

`level` 支持 `info` / `warning` / `critical`。`enabled` 为 `false` 或字段缺失时
客户端不显示。拉取失败时客户端静默隐藏，不阻塞登录。

All GitHub Actions jobs that mutate a manifest use the
`loveace-manifest-publish` concurrency group. Local publication must not run in
parallel with those jobs.

## QQ group manifest

`qq_group/group.json` is the only source and `qq_group/qrcode.png` is the QR image.
The `QQ Group Manifest` workflow publishes both; its `dry_run` input defaults to
true. Locally:

```bash
uv run python cli.py qq-group-publish --dry-run
uv run python cli.py qq-group-publish
```

The publisher skips the write when the content fingerprint is unchanged, so
repeated runs are idempotent. The image is uploaded once per content hash.
This document is independent of `manifest_v2.json`; no field in
`manifest_v2.json` points to it.

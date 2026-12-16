package r2

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

// Client accesses Cloudflare R2 via the Cloudflare REST API using a scoped API Token.
type Client struct {
	accountID string
	apiToken  string
	http      *http.Client
}

type ObjectInfo struct {
	Key          string    `json:"key"`
	Size         int64     `json:"size"`
	LastModified time.Time `json:"last_modified"`
}

type ListResult struct {
	Objects   []ObjectInfo
	Truncated bool
	Cursor    string
}

func New(accountID, apiToken string) *Client {
	return &Client{
		accountID: strings.TrimSpace(accountID),
		apiToken:  strings.TrimSpace(apiToken),
		http:      &http.Client{Timeout: 120 * time.Second},
	}
}

func (c *Client) Enabled() bool {
	return c != nil && c.accountID != "" && c.apiToken != ""
}

func escapeKey(key string) string {
	parts := strings.Split(strings.TrimPrefix(key, "/"), "/")
	for i, p := range parts {
		parts[i] = url.PathEscape(p)
	}
	return strings.Join(parts, "/")
}

func (c *Client) objectURL(bucket, key string) string {
	return fmt.Sprintf("https://api.cloudflare.com/client/v4/accounts/%s/r2/buckets/%s/objects/%s",
		url.PathEscape(c.accountID), url.PathEscape(bucket), escapeKey(key))
}

func (c *Client) PutObject(ctx context.Context, bucket, key, contentType string, body []byte) error {
	if !c.Enabled() {
		return fmt.Errorf("r2 client not configured")
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodPut, c.objectURL(bucket, key), bytes.NewReader(body))
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", "Bearer "+c.apiToken)
	if contentType != "" {
		req.Header.Set("Content-Type", contentType)
	}
	resp, err := c.http.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		msg, _ := io.ReadAll(io.LimitReader(resp.Body, 1024))
		return fmt.Errorf("r2 put %s/%s: HTTP %d: %s", bucket, key, resp.StatusCode, strings.TrimSpace(string(msg)))
	}
	return nil
}

func (c *Client) DeleteObject(ctx context.Context, bucket, key string) error {
	if !c.Enabled() {
		return fmt.Errorf("r2 client not configured")
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodDelete, c.objectURL(bucket, key), nil)
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", "Bearer "+c.apiToken)
	resp, err := c.http.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode == http.StatusNotFound {
		return nil
	}
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		msg, _ := io.ReadAll(io.LimitReader(resp.Body, 1024))
		return fmt.Errorf("r2 delete %s/%s: HTTP %d: %s", bucket, key, resp.StatusCode, strings.TrimSpace(string(msg)))
	}
	return nil
}

func (c *Client) ListObjects(ctx context.Context, bucket, prefix, cursor string, perPage int) (ListResult, error) {
	if !c.Enabled() {
		return ListResult{}, fmt.Errorf("r2 client not configured")
	}
	if perPage <= 0 || perPage > 1000 {
		perPage = 1000
	}
	q := url.Values{}
	q.Set("per_page", fmt.Sprintf("%d", perPage))
	if prefix != "" {
		q.Set("prefix", prefix)
	}
	if cursor != "" {
		q.Set("cursor", cursor)
	}
	endpoint := fmt.Sprintf("https://api.cloudflare.com/client/v4/accounts/%s/r2/buckets/%s/objects?%s",
		url.PathEscape(c.accountID), url.PathEscape(bucket), q.Encode())
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
	if err != nil {
		return ListResult{}, err
	}
	req.Header.Set("Authorization", "Bearer "+c.apiToken)
	resp, err := c.http.Do(req)
	if err != nil {
		return ListResult{}, err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		msg, _ := io.ReadAll(io.LimitReader(resp.Body, 1024))
		return ListResult{}, fmt.Errorf("r2 list %s: HTTP %d: %s", bucket, resp.StatusCode, strings.TrimSpace(string(msg)))
	}
	var payload struct {
		Success    bool         `json:"success"`
		Result     []ObjectInfo `json:"result"`
		ResultInfo struct {
			IsTruncated bool   `json:"is_truncated"`
			Cursor      string `json:"cursor"`
		} `json:"result_info"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&payload); err != nil {
		return ListResult{}, err
	}
	return ListResult{
		Objects:   payload.Result,
		Truncated: payload.ResultInfo.IsTruncated,
		Cursor:    payload.ResultInfo.Cursor,
	}, nil
}

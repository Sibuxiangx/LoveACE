#!/usr/bin/env bash
set -euo pipefail

# Xcode Cloud post-clone hook: generates ios/loveaceios/AnalyticsSecrets.swift
# from Xcode Cloud Environment Secret variables before xcodebuild resolves/archives.

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="${CI_PRIMARY_REPOSITORY_PATH:-$(cd "$script_dir/../.." && pwd)}"
out_file="${ANALYTICS_SECRETS_OUTPUT_PATH:-$repo_root/ios/loveaceios/AnalyticsSecrets.swift}"

endpoint="${ANALYTICS_ENDPOINT:-https://analyst-api.linota.cn/v1/events}"
api_key="${ANALYTICS_API_KEY:-}"
signing_secret="${ANALYTICS_SIGNING_SECRET:-}"
hash_salt="${ANALYTICS_HASH_SALT:-}"

if [ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] || [ "${REQUIRE_ANALYTICS_SECRETS:-0}" = "1" ]; then
  missing=()
  [ -n "$api_key" ] || missing+=("ANALYTICS_API_KEY")
  [ -n "$signing_secret" ] || missing+=("ANALYTICS_SIGNING_SECRET")
  [ -n "$hash_salt" ] || missing+=("ANALYTICS_HASH_SALT")
  if [ "${#missing[@]}" -gt 0 ]; then
    echo "error: missing required Xcode Cloud secret env vars for archive: ${missing[*]}" >&2
    echo "Configure them as Secret Environment Variables on the Xcode Cloud workflow/product." >&2
    exit 1
  fi
elif [ -z "$api_key" ] || [ -z "$signing_secret" ] || [ -z "$hash_salt" ]; then
  echo "warning: analytics secrets not set; generating empty AnalyticsSecrets.swift for non-archive build." >&2
fi

mkdir -p "$(dirname "$out_file")"

python3 - "$out_file" "$endpoint" "$api_key" "$signing_secret" "$hash_salt" <<'PY'
import pathlib, sys

out_path, endpoint, api_key, signing_secret, hash_salt = sys.argv[1:6]

def swift_escape(s: str) -> str:
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n").replace("\r", "")

content = f"""import Foundation

enum AnalyticsSecrets {{
    static let endpoint = "{swift_escape(endpoint)}"
    static let apiKey = "{swift_escape(api_key)}"
    static let signingSecret = "{swift_escape(signing_secret)}"
    static let hashSalt = "{swift_escape(hash_salt)}"
}}
"""
pathlib.Path(out_path).write_text(content, encoding="utf-8")
PY

echo "Generated $out_file (endpoint configured, key_len=${#api_key})"

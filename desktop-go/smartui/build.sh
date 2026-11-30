#!/usr/bin/env bash
# Builds the 智能排课 web app into smartui/dist, or into the directory given
# as $1. The output is what desktop-go embeds: CanvasKit only, without the
# skwasm, wimp and webparagraph files or the symbol maps. CI runs this before
# `go tool mygo build`, and it is the one way dist is produced.
set -euo pipefail
# Git Bash on Windows rewrites a leading "/" in arguments to a path, which breaks --base-href.
export MSYS_NO_PATHCONV=1

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
out="${1:-$here/dist}"

cd "$here/app"
flutter pub get
flutter build web --release --base-href / --pwa-strategy=none --no-web-resources-cdn

rm -rf "$out"
cp -R build/web "$out"
find "$out/canvaskit" \( -name 'skwasm*' -o -name 'wimp*' -o -name 'webparagraph' -o -name '*.symbols' \) -exec rm -rf {} +

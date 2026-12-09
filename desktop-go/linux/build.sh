#!/usr/bin/env bash
# Build all three Linux packages from the same MyGo executable.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
for tool in go flutter python3 curl sha256sum tar rpmbuild desktop-file-validate; do
  command -v "$tool" >/dev/null || { echo "Missing build dependency: $tool" >&2; exit 1; }
done
[[ "$(uname -m)" == x86_64 ]] || { echo 'This build currently supports x86_64 only' >&2; exit 1; }
version=$(python3 -c 'import json; print(json.load(open("mygo.json"))["version"])')
[[ "$version" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]] || { echo 'Invalid version' >&2; exit 1; }
major=$((10#${BASH_REMATCH[1]})); minor=$((10#${BASH_REMATCH[2]})); patch=$((10#${BASH_REMATCH[3]}))
(( minor < 100 && patch < 100 )) || { echo 'Minor and patch must be below 100' >&2; exit 1; }
build=$((major*10000+minor*100+patch))
export CGO_ENABLED=0
export MYGO_LDFLAGS="-X github.com/Sibuxiangx/loveace-desktop/internal/buildinfo.Version=$version -X github.com/Sibuxiangx/loveace-desktop/internal/buildinfo.Build=$build"
# Keep fetched build tools out of the repository, and verify even cached files.
cache="${XDG_CACHE_HOME:-$HOME/.cache}/loveace-linux-tools"
mkdir -p "$cache" "$root/build/linux-packages"
fetch() {
  local url=$1 dest=$2 checksum=$3 tmp
  if [[ -f "$dest" ]] && echo "$checksum  $dest" | sha256sum --check --status; then return; fi
  tmp=$(mktemp "$cache/download.XXXXXXXX")
  if ! curl -fL --retry 3 "$url" -o "$tmp" || ! echo "$checksum  $tmp" | sha256sum --check --status; then
    echo "Download or checksum verification failed: $url" >&2
    rm -f -- "$tmp"
    return 1
  fi
  mv -f -- "$tmp" "$dest"
}
fetch 'https://github.com/AppImage/appimagetool/releases/download/1.9.1/appimagetool-x86_64.AppImage' "$cache/appimagetool-1.9.1.AppImage" 'ed4ce84f0d9caff66f50bcca6ff6f35aae54ce8135408b3fa33abfc3cb384eb0'
fetch 'https://github.com/AppImage/type2-runtime/releases/download/20251108/runtime-x86_64' "$cache/runtime-20251108-x86_64" '2fca8b443c92510f1483a883f60061ad09b46b978b2631c807cd873a47ec260d'
chmod +x "$cache/appimagetool-1.9.1.AppImage"
# build.sh replaces smartui/dist; that tree is tracked. Build the web files to a
# temporary output, then overlay them only for compilation and restore on exit.
work=$(mktemp -d "$root/build/linux-stage.XXXXXXXX")
original="$work/original-dist.tar"
tar -cf "$original" -C "$root/smartui" dist
# Preserve an existing, possibly locally modified lock file across pub get.
cp -p -- "$root/smartui/app/pubspec.lock" "$work/pubspec.lock"
restore() {
  local dest="$root/smartui/dist"
  [[ "$(realpath -m "$dest")" == "$root/smartui/dist" ]] || return 1
  rm -rf -- "$dest" &&
    tar -xf "$original" -C "$root/smartui" &&
    cp -p -- "$work/pubspec.lock" "$root/smartui/app/pubspec.lock" || {
      printf 'Could not restore smartui; backups are in %s\n' "$work" >&2
      return 1
    }
  [[ "$(realpath -m "$work")" == "$root"/build/linux-stage.* ]] || return 1
  rm -rf -- "$work"
}
trap restore EXIT
"$root/smartui/build.sh" "$work/web"
# This operation is limited to the known embedded resource directory; restore on exit.
test "$(realpath -m "$root/smartui/dist")" = "$root/smartui/dist"
rm -rf -- "$root/smartui/dist"
cp -a "$work/web" "$root/smartui/dist"
go tool mygo build -platform linux/amd64
stage="$root/build/linux-amd64"
# Identify MyGo's generated launcher and matching executable without assuming
# how its Chinese application name is transliterated.
mapfile -t entries < <(printf '%s\n' "$stage"/*.desktop)
[[ ${#entries[@]} == 1 && -f ${entries[0]} ]] || { echo 'Expected one MyGo desktop entry' >&2; exit 1; }
slug="$(basename "${entries[0]}" .desktop)"
[[ "$slug" =~ ^[a-z0-9]+(-[a-z0-9]+)*$ && -x "$stage/$slug" ]] || { echo 'Invalid generated executable' >&2; exit 1; }
mapfile -t debs < <(printf '%s\n' "$stage"/*.deb)
[[ ${#debs[@]} == 1 && -f ${debs[0]} ]] || { echo 'Expected one DEB' >&2; exit 1; }
out="$root/build/linux-packages"
cp -- "${debs[0]}" "$out/loveace-go_${version}_amd64.deb"
# RPM uses a rich dependency for either WebKitGTK ABI (Rocky 9 ships 4.0).
python3 - "${entries[0]}" "$work/loveace-go.desktop" "/opt/loveace-go/$slug" "$slug" <<'PY'
import sys
src, dest, exe, slug = sys.argv[1:]
lines = open(src, encoding='utf-8').read().splitlines()
lines = [('Exec=' + exe if l.startswith('Exec=') else 'Icon=loveace-go' if l.startswith('Icon=') else 'StartupWMClass=' + slug if l.startswith('StartupWMClass=') else l) for l in lines]
open(dest, 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
PY
desktop-file-validate "$work/loveace-go.desktop"
mkdir -p "$work/rpmbuild"/{BUILD,RPMS,SOURCES,SPECS,SRPMS}
rpmbuild -bb "$root/linux/loveace-go.spec" \
  --define "_topdir $work/rpmbuild" --define "appversion $version" \
  --define "appslug $slug" --define "appbinary $stage/$slug" \
  --define "desktopfile $work/loveace-go.desktop" --define "appicon $stage/$slug.png"
mapfile -t rpms < <(printf '%s\n' "$work"/rpmbuild/RPMS/x86_64/*.rpm)
[[ ${#rpms[@]} == 1 && -f ${rpms[0]} ]] || { echo 'Expected one RPM' >&2; exit 1; }
cp -- "${rpms[0]}" "$out/loveace-go-${version}-1.x86_64.rpm"
appdir="$work/LoveACE.AppDir"
mkdir -p "$appdir/usr/bin"
cp -- "$stage/$slug" "$appdir/usr/bin/$slug"
cp -- "$stage/$slug.png" "$appdir/loveace-go.png"
python3 - "${entries[0]}" "$appdir/loveace-go.desktop" "$slug" <<'PY'
import sys
src, dest, slug = sys.argv[1:]
lines = open(src, encoding='utf-8').read().splitlines()
lines = [('Exec=' + slug if l.startswith('Exec=') else 'Icon=loveace-go' if l.startswith('Icon=') else l) for l in lines]
open(dest, 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
PY
desktop-file-validate "$appdir/loveace-go.desktop"
printf '#!/bin/sh\nHERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)\nexec "$HERE/usr/bin/%s" "$@"\n' "$slug" > "$appdir/AppRun"
chmod 755 "$appdir/AppRun"
ARCH=x86_64 APPIMAGE_EXTRACT_AND_RUN=1 "$cache/appimagetool-1.9.1.AppImage" --no-appstream --runtime-file "$cache/runtime-20251108-x86_64" "$appdir" "$out/LoveACE-Go-${version}-x86_64.AppImage"
(cd "$out" && sha256sum "loveace-go_${version}_amd64.deb" "loveace-go-${version}-1.x86_64.rpm" "LoveACE-Go-${version}-x86_64.AppImage" > SHA256SUMS)
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
  printf 'version=%s\nbuild=%s\n' "$version" "$build" >> "$GITHUB_OUTPUT"
fi
printf '\nPackages: %s\n' "$out"

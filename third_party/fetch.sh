#!/usr/bin/env bash
# Use a previously verified Maven file when available. Never replace a bad cache silently.
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-}" in
  webrtc)
    path=io/github/webrtc-sdk/android/150.7871.10/android-150.7871.10.aar
    file=third_party/webrtc-150.7871.10.aar
    sha=a7fce0bd117e52e7dcf5f89a8a706ff4b7c03fb54f496fb404a03f87b215e343
    ;;
  json)
    path=org/json/json/20250517/json-20250517.jar
    file=build/json.jar
    sha=3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796
    ;;
  *) echo 'usage: fetch.sh webrtc|json' >&2; exit 2 ;;
esac
check() { printf '%s  %s\n' "$sha" "$1" | sha256sum --check; }
mkdir -p "$(dirname "$file")"
if [[ ! -f "$file" ]]; then
  tmp=$(mktemp "$file.XXXXXX")
  trap 'rm -f "$tmp"' EXIT
  curl -fsSL --proto '=https' --proto-redir '=https' --retry 3 --connect-timeout 25 \
    --max-time 300 "https://repo.maven.apache.org/maven2/$path" -o "$tmp"
  check "$tmp" >/dev/null
  mv "$tmp" "$file"
fi
check "$file"

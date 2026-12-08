#!/usr/bin/env bash
# Convert images to .webp next to the originals, shrinking quality until under the size limit.
# Usage: ./tools/to-webp.sh img1.png img2.jpg ...
# Env:   QUALITY=95  MAX_BYTES=1000000
set -euo pipefail

QUALITY="${QUALITY:-95}"
MAX_BYTES="${MAX_BYTES:-1000000}"
MIN_QUALITY=40

command -v cwebp >/dev/null || { echo "cwebp not found (package: webp / libwebp)" >&2; exit 1; }
[ $# -gt 0 ] || { echo "usage: $0 <image>..." >&2; exit 1; }

for src in "$@"; do
    case "${src,,}" in
        *.webp) echo "skip (already webp): $src"; continue ;;
    esac
    out="${src%.*}.webp"
    q="$QUALITY"
    while true; do
        cwebp -quiet -m 6 -q "$q" "$src" -o "$out"
        size=$(stat -c%s "$out")
        if [ "$size" -le "$MAX_BYTES" ] || [ "$q" -le "$MIN_QUALITY" ]; then
            break
        fi
        q=$((q - 10))
    done
    echo "$out: $((size / 1000)) KB (q=$q)"
    [ "$size" -le "$MAX_BYTES" ] || echo "  warning: still over $((MAX_BYTES / 1000)) KB, resize it manually" >&2
done

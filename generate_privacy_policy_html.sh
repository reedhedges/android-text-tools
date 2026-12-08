#!/usr/bin/env bash
# Convert PRIVACY_POLICY.md to PRIVACY_POLICY.html using pandoc.
set -euo pipefail

root="$(cd "$(dirname "$0")" && pwd)"
src="$root/PRIVACY_POLICY.md"
out="$root/PRIVACY_POLICY.html"

if [[ ! -f "$src" ]]; then
  echo "Missing $src" >&2
  exit 1
fi

if ! command -v pandoc >/dev/null 2>&1; then
  echo "pandoc is required but was not found on PATH" >&2
  exit 1
fi

pandoc "$src" \
  --from=gfm \
  --to=html5 \
  --standalone \
  --metadata title="Privacy And Data Policy" \
  --output="$out"

echo "Wrote $out"

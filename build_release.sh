#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")" && pwd)"
"$root/generate_privacy_policy_html.sh"
"$root/gradlew" -p "$root" :app:bundleRelease

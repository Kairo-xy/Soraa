#!/usr/bin/env bash
set -euo pipefail

EXPECTED="${1:-}"
if [ -z "$EXPECTED" ]; then
  echo "Usage: $0 <expected-version>" >&2
  exit 1
fi

ACTUAL="$(grep -E 'versionName\s*=' app/build.gradle.kts | head -n 1 | sed -E 's/.*"([^"]+)".*/\1/')"
if [ "$ACTUAL" != "$EXPECTED" ]; then
  echo "Version mismatch: tag/input='$EXPECTED', app/build.gradle.kts versionName='$ACTUAL'" >&2
  exit 1
fi

echo "Verified versionName=$ACTUAL matches $EXPECTED"

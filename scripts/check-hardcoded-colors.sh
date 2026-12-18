#!/bin/bash
# Fails when non-player UI code gains hard-coded white/hex colors beyond the recorded baseline.
# Theme-aware code should use NuvioTheme.colors (TextPrimary, TextSecondary, Border, ...).
# Update the baseline only for colors that sit on images, scrims or overlays:
#   scripts/check-hardcoded-colors.sh --update
set -euo pipefail
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/nuvio/tv
BASE=scripts/hardcoded-colors-baseline.txt
current() {
  grep -rcE 'Color\.White|NuvioPrimitives\.white|Color\(0x[0-9A-Fa-f]{8}\)' "$SRC" --include='*.kt' \
    | grep -vE '/(ui/screens/player|ui/theme|data|domain)/' | grep -v ':0$' | sed "s#^$SRC/##" | sort
}
if [ "${1:-}" = "--update" ]; then current > "$BASE"; echo "baseline updated: $(wc -l < "$BASE") files"; exit 0; fi
fail=0
while IFS=: read -r file count; do
  allowed=$(grep -F "$file:" "$BASE" | grep -E "^$(printf '%s' "$file" | sed 's/[.[\*^$/]/\\&/g'):" | cut -d: -f2 || true)
  allowed=${allowed:-0}
  if [ "$count" -gt "$allowed" ]; then echo "FAIL $file: $count hard-coded colors (baseline $allowed)"; fail=1; fi
done < <(current)
[ $fail -eq 0 ] && echo "hard-coded color check OK" || { echo "Use NuvioTheme.colors.* for text/borders on theme surfaces."; exit 1; }

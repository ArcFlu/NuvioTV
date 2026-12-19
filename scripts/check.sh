#!/bin/bash
# Run before assembling: hard-coded color guard, then the regression unit tests.
# Use --all to run the whole unit suite (3 tests fail on the base branch too: HeroMetadataFormatterTest x2, SearchViewModelSuggestionsTest x1).
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/check-hardcoded-colors.sh
export ANDROID_HOME=${ANDROID_HOME:-$HOME/Library/Android/sdk} JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}
if [ "${1:-}" = "--all" ]; then
  ./gradlew :app:testFullDebugUnitTest --no-configuration-cache
else
  ./gradlew :app:testFullDebugUnitTest --no-configuration-cache \
    --tests '*ThemePalettesTest' --tests '*AppFontTest' --tests '*SkipButtonSettingTest' \
    --tests '*PlayerControlSpecsTest' --tests '*ProtectedFeaturesTest' --tests '*SkipIntroVisibilityRulesTest'
fi

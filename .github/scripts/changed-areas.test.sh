#!/usr/bin/env bash
# Tests for changed-areas.sh. Run: .github/scripts/changed-areas.test.sh
set -uo pipefail

here=$(cd "$(dirname "$0")" && pwd)
failures=0

# expect <name> <expected "build ios release"> <changed paths...>
expect() {
  local name=$1 want=$2
  shift 2
  local got
  got=$(printf '%s\n' "$@" | "$here/changed-areas.sh" | sed 's/.*=//' | paste -sd' ' -)
  if [ "$got" = "$want" ]; then
    echo "ok:   $name"
  else
    echo "FAIL: $name: got '$got', want '$want'"
    failures=$((failures + 1))
  fi
}

expect "docs only skips everything" "false false false" README.md docs/adr/0010-quality-gates-and-ci-cd.md
expect "nested markdown skips" "false false false" feature/cart/NOTES.md
expect "repo metadata skips" "false false false" .github/CODEOWNERS .github/ISSUE_TEMPLATE/bug.yml .github/dependabot.yml
expect "release workflow alone: only the release dry run" "false false true" .github/workflows/release.yml
expect "iosApp Swift only runs iOS" "false true false" iosApp/iosApp/ContentView.swift
expect "Kotlin source runs all" "true true false" feature/cart/src/commonMain/kotlin/A.kt
expect "SQLDelight schema runs all" "true true false" core/database/src/commonMain/sqldelight/x/Cart.sq
expect "version catalog runs all" "true true false" gradle/libs.versions.toml
expect "build-logic runs all, release too" "true true true" build-logic/convention/src/main/kotlin/X.kt
expect "lint config runs all" "true true false" config/detekt/detekt.yml .editorconfig
expect "ci.yml runs all" "true true false" .github/workflows/ci.yml
expect "composite action runs all" "true true false" .github/actions/kotlin-native-cache/action.yml
expect "CI scripts run all" "true true false" .github/scripts/ci-gate.sh
expect "unknown path fails open" "true true false" some/new/thing.yaml
expect "docs + Kotlin runs all" "true true false" README.md core/model/src/commonMain/kotlin/M.kt
expect "docs + iOS runs iOS" "false true false" README.md iosApp/iosApp/iOSApp.swift
expect "markdown bundled as a resource runs all" "true true false" feature/catalog/src/commonMain/composeResources/files/terms.md
expect "generated module graph doc runs all" "true true false" docs/architecture/module-graph.md
expect "reusable release build workflow" "false false true" .github/workflows/release-build.yml
expect "android app build file: build + release" "true true true" androidApp/build.gradle.kts
expect "R8 rules: build + release" "true true true" androidApp/proguard-rules.pro
expect "xcodegen spec: ios + release" "false true true" iosApp/project.yml
expect "desktop packaging config: build + release" "true true true" shared/build.gradle.kts
expect "setup action: build + release" "true true true" .github/actions/setup-build/action.yml
expect "gradle wrapper: build + release" "true true true" gradle/wrapper/gradle-wrapper.properties
expect "ordinary Kotlin change does not dry-run the release" "true true false" shared/src/commonMain/kotlin/App.kt
expect "version catalog does not dry-run the release (Dependabot weekly)" "true true false" gradle/libs.versions.toml
expect "empty diff fails open" "true true true"
expect "path with spaces" "true true false" "core/model/src/commonMain/resources/a b.txt"

if [ "$failures" -ne 0 ]; then
  echo "$failures changed-areas test(s) failed"
  exit 1
fi
echo "all changed-areas tests passed"

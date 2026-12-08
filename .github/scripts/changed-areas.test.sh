#!/usr/bin/env bash
# Tests for changed-areas.sh. Run: .github/scripts/changed-areas.test.sh
set -uo pipefail

here=$(cd "$(dirname "$0")" && pwd)
failures=0

# expect <name> <expected "build ios"> <changed paths...>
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

expect "docs only skips everything" "false false" README.md docs/adr/0010-quality-gates-and-ci-cd.md
expect "nested markdown skips" "false false" feature/cart/NOTES.md
expect "repo metadata skips" "false false" .github/CODEOWNERS .github/ISSUE_TEMPLATE/bug.yml .github/dependabot.yml
expect "release workflow alone skips" "false false" .github/workflows/release.yml
expect "iosApp only runs iOS" "false true" iosApp/iosApp/ContentView.swift iosApp/project.yml
expect "Kotlin source runs all" "true true" feature/cart/src/commonMain/kotlin/A.kt
expect "SQLDelight schema runs all" "true true" core/database/src/commonMain/sqldelight/x/Cart.sq
expect "version catalog runs all" "true true" gradle/libs.versions.toml
expect "build-logic runs all" "true true" build-logic/convention/src/main/kotlin/X.kt
expect "lint config runs all" "true true" config/detekt/detekt.yml .editorconfig
expect "ci.yml runs all" "true true" .github/workflows/ci.yml
expect "composite action runs all" "true true" .github/actions/kotlin-native-cache/action.yml
expect "CI scripts run all" "true true" .github/scripts/ci-gate.sh
expect "unknown path fails open" "true true" some/new/thing.yaml
expect "docs + Kotlin runs all" "true true" README.md core/model/src/commonMain/kotlin/M.kt
expect "docs + iOS runs iOS" "false true" README.md iosApp/iosApp/iOSApp.swift
expect "markdown bundled as a resource runs all" "true true" feature/catalog/src/commonMain/composeResources/files/terms.md
expect "generated module graph doc runs all" "true true" docs/architecture/module-graph.md
expect "empty diff fails open" "true true"
expect "path with spaces" "true true" "core/model/src/commonMain/resources/a b.txt"

if [ "$failures" -ne 0 ]; then
  echo "$failures changed-areas test(s) failed"
  exit 1
fi
echo "all changed-areas tests passed"

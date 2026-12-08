#!/usr/bin/env bash
# Tests for ci-gate.sh. Run: .github/scripts/ci-gate.test.sh
set -uo pipefail

here=$(cd "$(dirname "$0")" && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

cat >"$tmp/wf.yml" <<'YML'
jobs:
  lint: { runs-on: ubuntu-latest, steps: [{ run: "true" }] }
  test: { runs-on: ubuntu-latest, steps: [{ run: "true" }] }
  ci-gate: { needs: [lint, test], if: always(), runs-on: ubuntu-latest, steps: [{ run: "true" }] }
YML

failures=0
# expect <name> <expected exit: 0|1> <needs-json> [expected message fragment]
expect() {
  local name=$1 want=$2 needs=$3 fragment=${4:-}
  local out got
  out=$(NEEDS="$needs" GITHUB_STEP_SUMMARY="$tmp/summary.md" "$here/ci-gate.sh" "$tmp/wf.yml" ci-gate 2>&1)
  got=$?
  if [ "$got" -ne "$want" ] || { [ -n "$fragment" ] && [[ "$out" != *"$fragment"* ]]; }; then
    echo "FAIL: $name (exit $got, want $want)"
    printf '    %s\n' "$out"
    failures=$((failures + 1))
  else
    echo "ok:   $name"
  fi
}

ok='{"result":"success","outputs":{}}'
expect "all success passes" 0 "{\"lint\":$ok,\"test\":$ok}"
expect "skipped (path filter) passes" 0 "{\"lint\":$ok,\"test\":{\"result\":\"skipped\"}}"
expect "failure fails" 1 "{\"lint\":$ok,\"test\":{\"result\":\"failure\"}}" "job 'test' finished with result 'failure'"
expect "cancelled fails" 1 "{\"lint\":{\"result\":\"cancelled\"},\"test\":$ok}" "job 'lint' finished with result 'cancelled'"
expect "job missing from needs fails" 1 "{\"lint\":$ok}" "job 'test' is not in ci-gate's needs"
expect "empty needs fails" 1 "{}" "job 'lint' is not in ci-gate's needs"
expect "unknown result fails" 1 "{\"lint\":$ok,\"test\":{\"result\":\"\"}}" "job 'test' finished with result ''"

# The real ci.yml must keep its gate complete: every other job appears in ci-gate's needs.
wf="$here/../workflows/ci.yml"
real_jobs=$(yq '.jobs | keys | .[]' "$wf" | tr -d '"' | grep -vx ci-gate | sort)
gate_needs=$(yq '.jobs["ci-gate"].needs[]' "$wf" | tr -d '"' | sort)
if [ -z "$real_jobs" ] || [ "$real_jobs" != "$gate_needs" ]; then
  echo "FAIL: ci.yml ci-gate needs do not list every job"
  failures=$((failures + 1))
else
  echo "ok:   ci.yml ci-gate needs list every job"
fi

if [ "$failures" -ne 0 ]; then
  echo "$failures ci-gate test(s) failed"
  exit 1
fi
echo "all ci-gate tests passed"

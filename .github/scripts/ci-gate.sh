#!/usr/bin/env bash
# Verdict for the single required status check `ci-gate` (issue #33, ADR-0010).
#
# Usage: NEEDS='${{ toJSON(needs) }}' ci-gate.sh <workflow-file> <gate-job-id>
#
# Fails when:
#   1. any job in the workflow other than the gate is missing from the gate's `needs:`.
#      Otherwise a newly added job would run but never block a merge.
#   2. any needed job finished with a result other than `success` or `skipped`
#      (`failure` or `cancelled`).
# `skipped` passes on purpose: path-aware CI (#40) skips jobs a PR cannot affect. A job skipped
# because one of its own `needs` failed is still caught, because that upstream job is gated too (rule 1).
set -euo pipefail

workflow=${1:?usage: ci-gate.sh <workflow-file> <gate-job-id>}
gate=${2:?usage: ci-gate.sh <workflow-file> <gate-job-id>}
needs=${NEEDS:?NEEDS must hold the JSON of the needs context}
summary=${GITHUB_STEP_SUMMARY:-/dev/stdout}
status=0

# `tr -d '"'` makes this work with both yq flavours: mikefarah/yq (GitHub runners) prints raw
# strings, kislyuk/yq prints JSON strings. Job ids cannot contain quotes.
all_jobs=$(yq '.jobs | keys | .[]' "$workflow" | tr -d '"' | grep -vx -- "$gate" | sort)
gated_jobs=$(jq -r 'keys[]' <<<"$needs" | sort)

if [ -z "$all_jobs" ]; then
  echo "::error::ci-gate: found no jobs in $workflow; refusing to pass an empty gate."
  exit 1
fi

ungated=$(comm -23 <(printf '%s\n' "$all_jobs") <(printf '%s\n' "$gated_jobs"))
if [ -n "$ungated" ]; then
  for job in $ungated; do
    echo "::error::ci-gate: job '$job' is not in ci-gate's needs: it would never block a merge. Add it to needs."
  done
  status=1
fi

{
  echo "### ci-gate"
  echo
  echo "| Job | Result |"
  echo "|---|---|"
} >>"$summary"

while IFS=$'\t' read -r job result; do
  case "$result" in
    success) icon="✅" ;;
    skipped) icon="⏭️" ;;
    *)
      icon="❌"
      echo "::error::ci-gate: job '$job' finished with result '$result'."
      status=1
      ;;
  esac
  echo "| \`$job\` | $icon $result |" >>"$summary"
done < <(jq -r 'to_entries[] | "\(.key)\t\(.value.result)"' <<<"$needs")

if [ "$status" -eq 0 ]; then
  echo "ci-gate: all $(jq length <<<"$needs") jobs passed or were skipped."
fi
exit "$status"

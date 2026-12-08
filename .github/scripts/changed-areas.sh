#!/usr/bin/env bash
# Decides which CI jobs a change can affect (issue #40). It reads changed paths, one per line, on stdin
# and prints `build=true|false` and `ios=true|false` (for $GITHUB_OUTPUT).
#
#   build: static analysis, JVM/Android tests, Android build and iOS. Anything Gradle could see.
#   ios:   the iOS job. Set by `build` or by changes under iosApp/.
#
# Fail-open by design: a path is "safe to skip" only if it matches an explicit allowlist of files that
# no CI job reads. Any other path, including ones nobody anticipated, runs everything. An empty input
# (no diff available) also runs everything. Forgetting a pattern costs CI minutes, never correctness.
set -euo pipefail

build=false
ios=false
seen=false

while IFS= read -r path || [ -n "$path" ]; do
  [ -z "$path" ] && continue
  seen=true
  case "$path" in
    # Source sets can bundle any file type as a resource, so anything under src/ is a build input,
    # even *.md.
    */src/* | src/*) build=true ;;
    # Generated from the build and checked by verifyModuleGraph (#43): a hand edit must be caught.
    docs/architecture/module-graph.md) build=true ;;
    # Read by no CI job: docs, repository metadata and the release workflow (checked by #49, not ci.yml).
    *.md | docs/* | LICENSE* | .gitignore | .gitattributes | \
      .github/ISSUE_TEMPLATE/* | .github/CODEOWNERS | .github/dependabot.yml | \
      .github/workflows/release.yml) ;;
    # Only the Xcode project and Swift sources: the iOS job alone.
    iosApp/*) ios=true ;;
    # Everything else: Kotlin, Gradle, build-logic, lint config, ci.yml, actions, scripts, unknown.
    *) build=true ;;
  esac
done

if [ "$seen" = false ]; then
  build=true
fi
if [ "$build" = true ]; then
  ios=true
fi

echo "build=$build"
echo "ios=$ios"

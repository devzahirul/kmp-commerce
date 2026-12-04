## What & why
<!-- Link the issue: Closes #123. Explain the problem, not just the change. -->

## How it was tested
<!-- New/changed tests first (TDD). Which layers: unit / ViewModel / UI / E2E? -->

## Checklist
- [ ] Tests written first and failing before the fix/feature
- [ ] `./gradlew ktlintCheck detekt desktopTest testAndroidHostTest koverVerify` passes locally
- [ ] Architecture boundaries respected (feature -> domain only; no feature -> feature except declared)
- [ ] Accessibility: content descriptions / semantics for new UI
- [ ] ADR added or updated if a significant decision was made

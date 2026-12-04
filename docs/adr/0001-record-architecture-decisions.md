# ADR-0001: Record architecture decisions

- Status: Accepted
- Date: 2026-12-04

## Context
A codebase outlives the memory of the people who made its decisions. Without the *why*, later
engineers either cargo-cult choices that no longer apply or "fix" choices whose reasons they
cannot see and re-introduce the bugs they prevented.

## Decision
Every significant, hard-to-reverse decision gets a short ADR in `docs/adr/` (Michael Nygard format,
plus an explicit **"what if we don't"** and **evidence** section). ADRs are immutable once
accepted; a change of mind is a new ADR that supersedes the old one. A PR that makes such a
decision must include its ADR (enforced by the PR template checklist).

## Alternatives considered
- **Wiki / Confluence** — drifts from the code, not reviewed with the change, not versioned with it.
- **Code comments only** — good for local "why", bad for cross-cutting decisions (no single home).

## Consequences
+ Onboarding reads the ADRs in order and understands the system's shape in an hour.
+ Decisions are reviewed like code.
− Small writing overhead per decision. If skipped: tribal knowledge, repeated debates, regressions.

# ADR-0012: Idempotent order placement

- Status: Accepted
- Date: 2026-12-04

## Context
Mobile networks drop responses. If the order request reached the server but the response was
lost, a naive retry creates a **second order and charge**.

## Decision
The client generates an **Idempotency-Key** (UUID) per checkout attempt and sends it with
`POST /orders`. The server returns the original order for a repeated key. The key is **kept on
retryable failures** (network, 5xx) and **rotated after definitive ones** (validation, stock
conflict), because the user will change the request. Double-submits are also blocked in the
ViewModel. Covered by tests in the ViewModel, the use case and the mock server.

## Alternatives considered
- **Disable the button only** — does not help with lost responses.
- **Server de-duplication by cart contents** — wrong when someone legitimately orders twice.

## Consequences
+ "Place order" is safe to retry. If not done: duplicate orders, refunds and support tickets.

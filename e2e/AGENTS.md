# Pardur browser tests

- Read the [root rules](../AGENTS.md) and [local testing guide](../docs/development/testing.md). Use the existing Playwright setup, fixtures and isolated local data.
- Prefer the resumable starter for long runs. For focused tests with a running local dev instance on localhost port 8080, run npm.cmd run test:e2e -- e2e/example.spec.js from the root, substituting the actual test path.
- Verify affected user journeys, including authorization and ownership where relevant. Check desktop and mobile layouts, browser console and failed requests. Record failures and skipped checks.
- Keep generated reports and traces out of Git. Automated tests cannot replace the manual pre-push confirmation.

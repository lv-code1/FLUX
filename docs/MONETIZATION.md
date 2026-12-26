# FLUX optional monetization plan

## Product rule

The FLUX editor, project format, existing core tools and ordinary export remain free. Monetization applies only to optional AI services and additional effect content. A purchase must never make a user's existing project inaccessible.

## What can be paid

### AI
- **Cloud AI:** use a credit balance for operations with variable server cost (for example generation or cloud enhancement). Show the credit cost before the user confirms an operation.
- **Local AI models:** where processing runs entirely on-device, offer an optional one-time model/tool unlock or a clearly described pack. Do not charge cloud credits for a local operation.
- A later subscription can include a monthly credit allowance, but credits and subscription access should remain separate entitlements.

### Additional effects
- Sell FLUX-made effect packs as one-time purchases. A buyer keeps access to a purchased pack.
- Keep the existing free Community catalog available.
- A third-party creator's Community pack must not become paid without that creator's explicit permission and an agreed revenue split. Keep paid FLUX storefront packs separate from the free Community feed unless a creator has opted in.

## Technical architecture

1. **Catalog metadata:** each paid pack has a stable product ID, version, price display supplied by the store, content hash, required FLUX version and licence/creator attribution.
2. **Purchase adapter:** isolate Google Play Billing or a direct-distribution provider behind a small platform interface. UI and effect-loading code must not depend on a particular payment SDK.
3. **Server verification:** send store purchase tokens to a backend for verification. The backend is the source of truth for ownership and returns signed, expiring entitlement data. Never put a private payment or AI API key in the APK.
4. **Entitlements:** use independent identifiers, such as `effect_pack:<pack-id>`, `ai_model:<model-id>` and an AI credit balance. Do not use a client-only `isPro` boolean as an authorization decision.
5. **Restore and offline use:** support restoring purchases after reinstall. Cache verified entitlements for reasonable offline use. Paid packs already downloaded and used in a project should not disappear from the project when a temporary network check fails.
6. **AI metering:** reserve/debit credits on the backend, use idempotent operation IDs, and show a clear failure/refund path so retries cannot charge twice.

## Rollout order

1. Choose distribution and payment provider.
2. Add a backend purchase-verification and entitlement API.
3. Ship a small FLUX-owned paid effect pack as an end-to-end purchase test.
4. Add AI credits for one clearly defined AI operation; measure its actual operating cost before setting prices.
5. Add restore-purchase, refund, support and analytics flows before expanding the catalogue.

## Not included yet

No billing SDK, payment flow, paid lock, price or server credential is added by this plan. Provider selection is a prerequisite; implementing a pretend client-side paywall would be insecure and could lock users out unfairly.

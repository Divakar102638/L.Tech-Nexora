# L.Tech Nexora — Two-Edition Architecture

Status: architecture baseline; implementation not yet split into installable variants.

## Goals

Maintain two clearly separated product tracks without changing the existing working app on `main`:

1. **Nexora Play** — a Google Play-oriented assistant built around Android-supported, purpose-specific integrations and user-approved actions. It must not use Accessibility as a general autonomous agent.
2. **Nexora Full** — a separately distributed edition for the broader screen-understanding and cross-app automation concept. Its use of Accessibility, screen capture, microphone and remote AI processing requires independent security, privacy, distribution-channel and legal/policy review. Sideloading does not guarantee Play Protect will permit installation.

## Non-negotiable boundaries

- Do not add `android:isAccessibilityTool="true"` as a workaround. Only use this declaration if the product's primary purpose genuinely meets Google's disability-assistance criteria.
- Do not instruct users to turn off Play Protect, bypass a block, or install an APK that Play Protect has blocked.
- Do not claim that code signing, a privacy dialog, a different package name, or a separate APK guarantees Play Protect approval.
- Do not silently remove the existing Full edition capabilities from the current branch.
- Keep release signing material outside Git. Use protected CI secrets and verify signatures.
- Treat screen text, screenshots, voice and model-generated actions as sensitive data. Send only what is necessary, explain the destination, obtain informed consent and provide an obvious stop control.
- Passwords, OTPs, payment credentials, banking and checkout operations remain outside autonomous execution.

## Capability matrix

| Capability | Nexora Play direction | Nexora Full direction |
|---|---|---|
| Voice input/output | Keep using Android speech APIs and microphone permission | Keep, with foreground notification and clear session controls |
| General conversation / Q&A | Keep | Keep |
| Open an app | Use explicit launch intents after user request | Existing launch support, with user-visible session |
| Search / share content | Prefer intents, app links and Android Sharesheet | May use current integrations after risk review |
| Calendar / email / messaging | Prefer documented provider APIs, app intents and confirmation | Integrations only where authorized; confirm before sending |
| Read arbitrary screen content | Do not implement as a general agent via Accessibility | Existing Accessibility path requires independent review; disclose exactly what is read and transmitted |
| Tap/type/scroll across arbitrary apps | Do not use autonomous Accessibility execution | Existing functionality remains experimental and may be blocked by Android/Play Protect |
| Consequential actions | User confirmation and app-specific supported APIs | Explicit confirmation enforced in code, not solely by model prompt |
| Payments / credentials | Never automate | Never automate |

## Proposed code structure

- Keep shared voice, conversation, settings, secure key storage and provider client in common source.
- Move platform actions behind a small `PhoneActions` interface.
- Implement a Play-safe action adapter using explicit Android intents, Sharesheet and documented app/provider APIs. It must not request Accessibility permission.
- Keep any Full-only Accessibility implementation in a separate source set or separate Android application module. Do not package its Accessibility service, metadata or related permission requirements into the Play artifact.
- Give each artifact a distinct application ID, app label and signing identity. Do not change the existing production application ID without a migration plan.
- Add build variants only after each manifest/source-set boundary is tested. Avoid creating a Play artifact that accidentally packages the Full service.

## Phased implementation

### Phase 0 — Completed on this branch
- Record policy and Play Protect findings in `docs/PLAY_PROTECT_AND_POLICY_AUDIT.md`.
- Remove README directions that told users to choose “Install anyway” after a Play Protect warning.

### Phase 1 — Next
- Inventory every action type emitted by the planner and every Android API used to perform it.
- Define `PhoneActions` and classify actions as supported, require confirmation, or unavailable in Play edition.
- Add unit tests for the action policy and confirmation gate.
- Keep `main` unchanged until the new architecture builds and passes tests.

### Phase 2
- Create Play edition source set/module with no Accessibility service declaration, metadata or Accessibility-specific implementation in its merged manifest.
- Implement explicit intent-based app launching, search/share flows and user-confirmed supported actions.
- Add build verification that inspects the merged Play manifest and fails if Accessibility permission/service metadata is present.

### Phase 3
- Isolate Full edition behind a separate build target and application ID.
- Perform threat modelling, data-flow review, permission review and distribution-channel review.
- Make no promise that Play Protect will allow a sideloaded Full APK.

### Phase 4
- Configure protected release signing secrets, verify APK signatures, run device tests and publish only the artifact for the intended channel.
- Complete Google Play declarations and review for the Play edition before claiming availability.

## Current branch changes

- README installation guidance now tells users to stop if Play Protect blocks the app and not to bypass the security block.
- The existing app code, manifest, Accessibility implementation, application ID and signing configuration are intentionally unchanged at this stage.

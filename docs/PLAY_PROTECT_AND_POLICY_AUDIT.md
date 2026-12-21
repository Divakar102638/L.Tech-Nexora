# L.Tech Nexora — Play Protect and Google Play Policy Audit

Audit date: 2026-12-22  
Audited branch: `main`  
Audit branch: `security/play-protect-policy-audit`

## Executive finding

The Play Protect dialog reported for L.Tech Nexora matches Google's documented **“App blocked to protect your device”** warning. Google says this protection can block internet-sideloaded applications that declare sensitive permissions including `ACCESSIBILITY`. Nexora declares an Android Accessibility Service in its manifest and the user installed the APK from a messaging app.

This warning is not, by itself, proof that the APK contains malware. It is also not safe to tell users to disable Play Protect or bypass the block.

Official references:
- https://developers.google.com/android/play-protect/warning-dev-guidance
- https://support.google.com/googleplay/android-developer/answer/10964491
- https://support.google.com/googleplay/android-developer/answer/18977446

## Relevant implementation found on main

### Permissions and service
- `app/src/main/AndroidManifest.xml` declares microphone, internet, network-state, foreground microphone service and notification permissions.
- It declares `.service.SpaceJumpService` with `BIND_ACCESSIBILITY_SERVICE`.
- `app/src/main/res/xml/accessibility_service_config.xml` enables window/content events, view IDs, retrieval of window content, gestures and screenshots.

### Data sent to the AI provider
- `app/src/main/java/com/spacejump/app/phone/AccessibilityPhone.kt` reads visible accessibility nodes and can capture screenshots.
- `app/src/main/java/com/spacejump/app/model/Planner.kt` sends screen text and, when available, a JPEG screenshot to the configured OpenRouter model.
- `app/src/main/java/com/spacejump/app/ui/MainActivity.kt` now displays an affirmative privacy disclosure before a voice session. This is useful, but disclosure alone does not make a prohibited API use permissible.

### Autonomous action path
- `SpaceJumpService.kt` starts the listening/agent session.
- The planner returns model-generated moves; `AccessibilityPhone.kt` can launch apps, tap, type, scroll and perform global navigation actions.
- This is general-purpose, AI-planned cross-app automation, not merely a fixed user-authored script.

## Policy implications

Google Play's current Accessibility API policy says:
- Ordinary apps using Accessibility for automation must keep actions to a narrow, clearly understood purpose.
- An ordinary app must not use Accessibility to autonomously initiate, plan and execute actions or decisions.
- The `isAccessibilityTool=true` exemption is only for apps whose primary purpose is to assist people with disabilities. A general-purpose voice assistant does not qualify just because it may help some users with disabilities.
- Non-accessibility-tool apps using Accessibility must provide the required prominent in-app disclosure, affirmative consent and Play Console declaration; these requirements do not override the prohibition on autonomous agents.
- Narrower Android APIs should be used instead of Accessibility where possible.

Do not add `isAccessibilityTool=true` unless the product is genuinely redesigned around disability support as its primary purpose and that claim is accurate.

## Release engineering finding

- `app/build.gradle.kts` currently falls back to the debug signing config when no CI release keystore is configured.
- `.github/workflows/build-apk.yml` uploads a debug APK for testing and only prepares a release APK when signing secrets exist.
- A properly signed release is necessary for stable distribution and updates, but signing does not remove the Accessibility policy issue or guarantee Play Protect approval.
- Never commit a keystore, passwords or signing secrets to Git.

## Product options requiring an explicit product decision

### Option A — Google Play-oriented product
Redesign the app so the Play-distributed version does not use Accessibility as a general autonomous agent. Prefer explicit Android intents, app links, sharesheet, documented app APIs, and user-confirmed operations. Retain voice conversation and permitted app integrations. Any remaining Accessibility use must be narrow, accurately disclosed, declared and policy-compliant. This will change or limit arbitrary cross-app tap/type/scroll functionality.

### Option B — Full general-purpose automation outside Google Play
Keep the current broad Accessibility-based capability only after a full security/privacy review and policy review for the chosen distribution channel. Distribution outside Play does not guarantee installation: Play Protect may still block an internet-sideloaded APK that declares Accessibility. Do not instruct users to turn off Play Protect. Submit an appeal only if the app's classification is believed to be mistaken and after validating policy compliance.

### Option C — Two product editions
Maintain a Play-oriented edition with narrower integrations and a separately distributed full-automation edition, with clear branding, permission disclosures, release signing, security review and channel-specific compliance. The full edition may still trigger Play Protect when sideloaded.

## Required next work after product decision

1. Build a feature-by-feature matrix of current capabilities, required Android APIs and permitted distribution channels.
2. Threat-model screen text, screenshots, microphone data, API-key storage and model-generated actions.
3. Enforce user confirmation for consequential actions in application code, not only in the model prompt.
4. Verify current OpenRouter model IDs and provider behavior before release.
5. Remove outdated README instructions that tell users to bypass Play Protect; publish safe installation guidance only after the distribution path is chosen.
6. Configure release signing through GitHub Actions secrets and verify APK signatures.
7. Test on physical devices and complete applicable Play Console declarations/review before claiming Play availability.

## Status

No production code or permissions were changed in this audit. This branch records findings only. The main branch remains unchanged.

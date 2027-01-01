# Encodal SwiftKey — Feature Gap Audit

Audit basis: source code on `main` at commit `3172fe1c51cd8102fc31b68a65c3acf22b26fbd8`. This is a source-level review; it is not a claim that every Android device/runtime path has been exercised.

## Confirmed gaps and limitations

### P0 — Language catalog overstates functional coverage
- The catalog combines featured keyboard presets, Android/JVM locale entries, and a manually maintained list of language names.
- Most catalog entries map to one of a small set of keyboard scripts; listing a locale does not provide a dedicated native layout, dictionary, prediction model, or autocorrect rules for that language.
- The previous catalog code manufactured regional-dialect entries when the count was below 710. That synthetic padding has been removed.
- Translation code mapping is a separate, manually maintained map. Unmapped names can fall back to English, which is unsafe for user expectations. Follow-up work should expose the translation provider's actual supported target-language list and disable unsupported targets instead of silently falling back.

### P1 — Grammar coverage is narrow
- `InlineGrammarEngine` is local/offline and currently English-scoped. Rules cover common spacing, punctuation, capitalization, contractions, repeated words, and a limited set of agreement/context corrections.
- It is not a full grammar engine and does not provide equivalent grammar correction across every catalog language.
- Follow-up: add locale-specific rule sets only with regression tests, and preserve URLs, code, usernames, and mixed-script text.

### P1 — Prediction and swipe coverage varies by language
- The prediction engine has curated core vocabulary for only a subset of languages. Other language choices do not automatically gain a complete dictionary, next-word model, or equivalent swipe decoding.
- Follow-up: label prediction coverage accurately; add locale-specific fixtures and measure top-3 prediction accuracy before claiming parity.

### P1 — OCR has two different operating modes
- Latin OCR uses bundled on-device ML Kit.
- Urdu/Arabic and auto/mixed-script OCR route to Firebase AI Logic only after the user selects that mode. These modes depend on network, Firebase/App Check configuration, and valid project configuration; they are not offline OCR.
- Follow-up: verify cancellation, permission-denied, offline, oversized-image, and malformed-response behavior on-device.

### P1 — Release/update safety needs end-to-end verification
- The app checks GitHub Releases and offers APK downloads, but source review alone does not establish that every downloaded APK is cryptographically verified before install.
- Follow-up: verify URL allowlisting, version comparison, download recovery, package-installer permission flow, and integrity verification using a release-published SHA-256 checked before installation.

### P2 — Test coverage is mostly unit/Robolectric
- The existing release workflow runs JVM unit tests and builds/publishes the APK.
- A successful JVM/Robolectric run does not replace physical-device testing of IME lifecycle, keyboard switching, voice permissions, clipboard privacy, cloud sync conflicts, camera/photo-picker behavior, and APK update installation.
- Follow-up: add focused regression tests for language/translation resolution, grammar protected spans, clipboard expiry/pinning, backup import/export validation, and update version parsing; add a documented manual device QA checklist.

## Changes in this batch
- Removed synthetic regional-dialect padding that existed only to force a 700+ count.
- Corrected the release workflow step label to match its actual Java 21 configuration.

## Verification boundary
Workflow run #35 on the previous `main` commit succeeded, including JVM unit tests, APK build, and GitHub Release publication. These staged changes have not yet been built or tested by CI. The previous successful run must not be treated as validation of this batch.


## Consolidated follow-up batch (January 2027)

- Added bounded editor-context undo/redo history with stale-state checks, redo invalidation after a new edit, selection/sensitive-field safeguards, and visible Undo/Redo controls. The first integration tracks ordinary character input, backspace, emoji insertion, and full-editor replacement; not every possible editor action is yet tracked.
- Language cycling now de-duplicates active language codes case-insensitively, trims whitespace, and persists the normalized list.
- Added regression tests for undo/redo history and 120,000-character clipboard preservation plus expiry.
- Voice rotation/retry/error handling, HTTPS GitHub-host allowlisting, release SHA-256/signature verification, RTL OCR detection, protected-span grammar behavior, and Urdu/Arabic grammar/voice tests already existed in the source and were retained. These are not newly implemented by this batch.
- Manual device validation remains necessary for app-specific editor integrations, speech recognizer behavior, OCR service availability, and clipboard cloud sync.


## Translation and writing reliability batch (January 2027)

- Added Google ML Kit on-device translation as a final fallback after the existing AI and free online translation providers fail.
- Offline translation requires a specific source language; Auto-Detect remains an online capability. ML Kit downloads the selected language pair's model on first use, so first-time setup requires internet. Cached models can be used offline afterwards.
- Long offline input is split into ordered chunks below the per-request size threshold. Online provider quotas and rate limits remain outside the app's control; unlimited free online AI is not guaranteed.
- CI build and unit-test status must be checked for the commit that contains these changes. No physical-device tests are implied by CI success.


## January 2027 consolidated follow-up batch

- Clipboard candidate behavior: keep learned-word prediction slots visible while the user is actively typing and show a compact one-tap paste control for the latest copied text/link in the same candidate row. The full clipboard strip remains available while idle. This control respects the existing clipboard-strip setting and sensitive/incognito suppression.
- Cloud vocabulary: the IME now listens for the signed-in user's cloud learned-word collection and merges words into Room's local learned-word table, preserving language code, slang/nickname status, and the stronger local frequency. Newly committed words are pushed to the cloud after local persistence. Local prediction remains available offline after words have synced/downloaded.
- Regression coverage: added a local merge test for cloud vocabulary language/frequency metadata. CI must verify compilation and tests; real-device clipboard row layout and signed-in Firestore sync still require device/account QA.

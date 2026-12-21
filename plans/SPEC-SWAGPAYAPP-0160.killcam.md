---
spec: SPEC-SWAGPAYAPP-0160
spec_blob: 3d468914a234b7f0eb518a32dc7328376b9ced74
spec_repo_commit: cfdfd01f918f648533314e6138e533ed8b8b75bd
site: {repo: killcam, path: killcam/}
branch: spec/SPEC-SWAGPAYAPP-0160
status: draft
approved_by:
pipeline_version: core@cfdfd01+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0160](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/specs/SPEC-SWAGPAYAPP-0160.md) · Intent: [INT-SWAGPAYAPP-0154](https://github.com/swag-app-krafton/kinvrs-canon/blob/cfdfd01f918f648533314e6138e533ed8b8b75bd/swagpayapp/intents/INT-SWAGPAYAPP-0154.md)

**Pinned to the spec's pull request branch**; re-pin once it merges.

**Choices.** The Android library keeps its public API; `KillcamConfig` lives in `killcam/src/shared/`, which
`killcam-no-op` compiles too, so the no-op changes with it and `scripts/check-noop-api.sh` stays green.
`TEST` is `./gradlew -q :killcam:testDebugUnitTest`.

### T1 — Follow the core's file and compression seams
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/internal/AndroidPlatform.kt`,
  `killcam/src/main/kotlin/com/krafton/killcam/internal/AndroidStorage.kt`,
  `killcam/src/main/kotlin/com/krafton/killcam/internal/KillcamRuntime.kt`
- **Change:** The Android platform hands the core `kotlinx-io` paths and reports `platform = android`.
  Landed with killcam-core/T2–T8: the paths, the thread name on a fatal crash, the blocking `pause` import and the
  bundle's `Sink`; `platform = android` follows killcam-core/T10.
- **Blocked by:** killcam-core/T8, killcam-core/T10
- **Covers:** AC-1
- **Verify:** `TEST && ./gradlew -q :sample:assembleDebug`
- **Status:** done
- **Commit:**

### T2 — Make shake the default and the bubble opt-in
- **Files:** `killcam/src/shared/kotlin/com/krafton/killcam/KillcamConfig.kt`,
  `killcam/src/main/kotlin/com/krafton/killcam/internal/KillcamRuntime.kt`,
  `killcam/src/test/kotlin/com/krafton/killcam/TriggerDefaultTest.kt`
- **Change:** `showBubble` defaults to false and `shakeToOpen` stays true (the policy sits in `TriggerPolicy`, a pure object, so it is unit-tested without a device); the stored trigger choice, when present,
  wins over the app's config.
- **Blocked by:** killcam-core/T12
- **Covers:** AC-10
- **Verify:** `TEST --tests '*TriggerDefaultTest*' && scripts/check-noop-api.sh`
- **Status:** done
- **Commit:** see git log

### T3 — Apply a trigger change live
- **Files:** `killcam/src/main/kotlin/com/krafton/killcam/internal/KillcamRuntime.kt`,
  `killcam/src/main/kotlin/com/krafton/killcam/internal/Bubble.kt`,
  `killcam/src/test/kotlin/com/krafton/killcam/TriggerDefaultTest.kt`
- **Change:** Choosing the bubble in the menu shows it and stops shake; choosing shake hides it and starts shake.
- **Blocked by:** T2
- **Covers:** AC-10
- **Verify:** `TEST --tests '*TriggerDefaultTest*'`
- **Status:** done
- **Commit:** see git log

### T4 — Check that the branch changed nothing outside its sites
- **Files:** none
- **Change:** As killcam-core/T15.
- **Blocked by:** T1–T3
- **Covers:** none
- **Verify:** the same command as killcam-core/T15
- **Status:** done (branch diff against origin/main lies inside the sites' paths and the files the plans name)
- **Commit:**

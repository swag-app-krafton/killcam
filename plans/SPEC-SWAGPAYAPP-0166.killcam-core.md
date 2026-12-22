---
spec: SPEC-SWAGPAYAPP-0166
spec_blob: dfa70660fff754ec32fb9fd457bac53d7c9b2c91
spec_repo_commit: 1303419fd23549240218e8bb35cc6bb7877d19fe
site: {repo: killcam, path: killcam-core/}
branch: spec/SPEC-SWAGPAYAPP-0166
status: draft
approved_by:
pipeline_version: core@bda34c7+sp@unavailable+pt@unavailable
---

Spec: [SPEC-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/specs/SPEC-SWAGPAYAPP-0166.md) · Intent: [INT-SWAGPAYAPP-0166](https://github.com/swag-app-krafton/kinvrs-canon/blob/1303419fd23549240218e8bb35cc6bb7877d19fe/swagpayapp/intents/INT-SWAGPAYAPP-0166.md)

Pinned to the spec's pull request branch, not to the spec repository's `main`: the spec is under review. Re-pin `spec_blob` and `spec_repo_commit` once it merges.

**Seam.** The HTTP API on the JVM: `GET /api/viewtree` against a fake provider, and the tree builder.

### T1 — Add the view-tree model and the provider interface
- **Files:** `killcam-core/src/commonMain/kotlin/com/krafton/killcam/core/model/ViewTree.kt`, `killcam-core/src/commonMain/kotlin/com/krafton/killcam/core/platform/Platform.kt`
- **Change:** `ViewNode` (runtime, class, text, id, clickable, bounds, children), `ViewTree` (secure flag, size, root), `ViewTreeProvider`, and `viewTree` on the platform (null when absent).
- **Blocked by:** none
- **Covers:** AC-1
- **Verify:** `./gradlew :killcam-core:jvmTest`
- **Status:** done
- **Commit:** 5fd5ffe

### T2 — Build the tree from neutral nodes
- **Files:** `killcam-core/src/commonMain/kotlin/com/krafton/killcam/core/viewtree/ViewTreeBuilder.kt`, `killcam-core/src/commonTest/kotlin/com/krafton/killcam/core/ViewTreeBuilderTest.kt`
- **Change:** Classify each node `compose`, `react-native` or `native` from its description, keep a Compose view's semantics nodes as its children, report a secure window as `secure` with no nodes, and drop a password or secure field's text. Tests name SPEC-SWAGPAYAPP-0166/AC-2 and AC-3.
- **Blocked by:** T1
- **Covers:** AC-2, AC-3
- **Verify:** `./gradlew :killcam-core:jvmTest --tests '*ViewTreeBuilderTest*'`
- **Status:** done
- **Commit:** 5fd5ffe

### T3 — Serve the tree, GET only
- **Files:** `killcam-core/src/commonMain/kotlin/com/krafton/killcam/core/server/KillcamServer.kt`, `killcam-core/src/jvmTest/kotlin/com/krafton/killcam/core/ViewTreeEndpointTest.kt`
- **Change:** `GET /api/viewtree` answers the provider's tree, the `not integrated` result with no provider, and refuses any other method. Tests name SPEC-SWAGPAYAPP-0166/AC-1 and AC-4.
- **Blocked by:** T1, T2
- **Covers:** AC-1, AC-4
- **Verify:** `./gradlew :killcam-core:jvmTest --tests '*ViewTreeEndpointTest*'`
- **Status:** done
- **Commit:** 5fd5ffe

### T4 — Check the branch stays inside the site
- **Files:** the branch's changed files
- **Change:** Compare the changed files with the site's path `killcam-core/`
- **Blocked by:** all
- **Covers:** none
- **Verify:** `git diff --name-only origin/main...HEAD` lists only files under this site's path
- **Status:** todo
- **Commit:**

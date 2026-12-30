# Test results

## 0.3.1-beta verification

30 December 2026. Java 21, Minecraft 1.21.1, and NeoForge 21.1.259.

| Area | Result |
| --- | --- |
| Dedicated server | All three GameTests passed independently with Scholar 1.2.9, 1.2.10, and 1.2.11. Saving page 100 and transferring 16 HQ layers succeeded. Page 101 and a 17-layer header were rejected. |
| Singleplayer | The Scholar 1.2.11 GUI checks covered drawing, HQ and LQ imports, multiple images, text layering, signing, and cold loading both visible pages after a world restart. A separate Minecraft process reopened the saved book and disk cache. |
| Stress fixture | 100 pages held 1,600 HQ layers in 45.1 MiB of encoded assets. Opening the book and jumping to the last spread each loaded two pages. All 32 images on each tested spread rendered. |
| Local timing | Both cold spreads rendered in about 1.45 seconds each. The first spread reopened from disk in 40 ms with its two server files unavailable and the in-memory cache cleared. |

The stress run used Scholar 1.2.11 with the singleplayer test transport in an isolated world. The figures come from one local run and do not measure remote latency or a 300-mod pack. To run the fixture in a configured development workspace, use `gradlew runClient -PsmokeTest -PsmokeStress`.

## 0.3.0-beta release verification

23 December 2026. Java 21, Minecraft 1.21.1, and NeoForge 21.1.259.

| Area | Result |
| --- | --- |
| Dedicated server | All three GameTests passed independently with Scholar 1.2.9, 1.2.10, and 1.2.11. Coverage included multi-image transfers, persistence, invalid requests, and lectern editing. |
| Singleplayer | The Scholar 1.2.11 GUI checks passed for drawing, switching PNG modes, importing multiple HQ images, editing and undoing placement, text layering, signing, and reopening artwork after a world restart. |
| Existing artwork | A beta.6 asset decoded and re-encoded byte for byte. Two 2048 × 2048 HQ layers round-tripped without pixel loss, and the decoder rejected an invalid layer count. |

The GUI checks use a PNG fixture with an in-memory singleplayer connection. Native file-picker interaction, independent TCP clients, and the full roleplay modpack were outside their scope. The standalone Gradle JUnit task requires dependencies that were unavailable in the offline build cache.

## 0.2.2-beta compatibility

Date: 1 December 2026 (Europe/Berlin). Java 21, Minecraft 1.21.1, and NeoForge 21.1.259.

- Compiled the beta against Scholar 1.2.11. Compared the packaged production classes and mixin configuration with 0.2.1-dev and confirmed they match byte for byte.
- All three dedicated-server GameTests passed independently with Scholar 1.2.9, 1.2.10, and 1.2.11. They cover normal and HQ artwork, lectern edits, serialization, and asset reload after a store reset.
- The Scholar 1.2.11 client passed all 20 in-game checks, including visible brush strokes and transparent PNGs, above/below-text rendering, signing, and recovering the book and its artwork after restarting the world. A second Minecraft client process reopened the world and rendered the same saved book.
- The GUI run used an in-memory event loop for the singleplayer test connection. All 44 production class files and the mod and mixin configuration matched the release JAR byte for byte. The GUI exercise uses a PNG fixture in place of the native file picker. Live multiplayer and the full modpack were outside this test.

## 0.2.1-dev verification history

Date: 22 October 2026 (Europe/Berlin). Runtime: Java 21, Minecraft 1.21.1, NeoForge 21.1.259, official Scholar 1.2.10. Only the addon and Scholar were loaded in isolated development worlds. No existing modpack or production server files were changed.

## Text ordering verified in 0.2.1-dev

The runtime harness draws an opaque red band across the existing Journal heading. Actual framebuffer pixel assertions verify that letters remain visible with Below text and are covered with Above text in the writable editor and reader. It exercises the button, Undo/Redo, Save, reopening, switching back below, signing, chest storage, world restart and a fresh client process. The image content hash stays unchanged during order-only saves. Existing formatted writing is retained.

Server GameTests reject order-only writes with forged sessions and stale revisions, then transfer the serialized book to a distinct player and recreate the asset store while retaining above-text metadata. Unit tests cover default ordering for older manifests, per-page independence, copying/signing serialization, deletion cleanup, network roundtrips and order-aware undo/redo.

## Preserved-resolution PNG checks in 0.2.0-dev

The GUI harness imports a real 1024 × 512 RGBA PNG whose processed asset exceeds the single-packet limit. Its source file is deleted before saving. It checks that a saved drawing and the image appear on the actual writable page, then reopens illustration mode, moves and scales the saved HQ layer, exercises undo/redo, saves and reopens again. Both original dimensions and an exact RGBA8888 sample (0x7F123456) survive, while the new placement rectangle persists. The drawing remains separate. Removal, pending-import discard and the HQ-off flattening option are also exercised by the GUI harness.

The dedicated server test transfers a random 512 × 256 RGBA source in 24 KiB chunks, rejects oversized and out-of-order assembly, and rejects HQ data submitted through the synchronous legacy path. It serializes the book to a second server player fixture, removes the creator, recreates the asset store, and downloads identical bytes in chunks. This uses captured payload replies rather than a pair of independent networked clients.

The 32-test JUnit suite includes a worst-case random 2048 × 2048 source, exact full-color/alpha retention across resize/save/reopen, old SIA1 byte compatibility, malformed SIA2 rejection, extra inflated-pixel rejection, bounded chunk assembly and source-sharing undo/redo.

## Rendering regression fixed in 0.1.1-dev

The earlier GUI test verified stored data and the signed reader but did not check pixels on the writable page after Save. The new screenshot-based assertion reproduced the reported failure on the old renderer: the artwork reference was saved, but the editor displayed paper instead of the stroke. Scholar's SpreadBookEditScreen overrides renderBook without calling SpreadBookScreen, bypassing the original mixin.

A separate, required hook on the editor fixes that path. The updated GUI exercise checks actual framebuffer pixels for both a saved brush stroke and a transparent imported PNG on the writable page before signing. It also checks that the pencil toggle shows/hides compact controls without replacing the Scholar screen.

The recovery check also opens a world saved by the old renderer, then verifies the original stroke on the writable page without reimporting or resaving the illustration.

## Verified

| Area | Verification and result |
| --- | --- |
| Build | Normal Gradle development/distribution build produces an installable addon JAR and sources JAR. |
| Scholar integration | Real Minecraft GUI opens Scholar's existing editor; the small pencil toggle shows/hides Draw L and Draw R controls, hidden by default. Required mixins load successfully. |
| Drawing | Real NeoForge mouse events draw a stroke in the panel; brush, eraser, undo and redo are exercised. |
| Saving and reopening | The client sends artwork to the running server, receives its acknowledgement, closes the panel, and reopens the stored drawing. |
| PNG pipeline | A generated 1024 × 512 transparent PNG goes through the real PNG reader, HQ placement/drag/scale, multi-packet upload/download and save/reopen. Repeated saved resizing keeps source pixels and full alpha. HQ-off import, image removal/Undo and pending Drop layer are separately exercised. |
| Text and signing | Existing bold-formatted text remains; Scholar's normal signing path produces a written book retaining the illustration reference. |
| Reader rendering | The signed book opens in Scholar's ordinary reader. Screenshot visually inspected: text, brush line, imported image and transparency are rendered together. |
| Chest and restart | A signed illustrated book is placed in a real chest, the world is saved, the integrated server shuts down, and that world is reopened. The serialized book is recovered and artwork is fetched again after deleting the client cache entry. |
| Client restart | A second Minecraft client process opens the previously saved world and book and loads the persistent image cache. |
| Dedicated environment | Headless GameTestServer starts with the addon and Scholar, without loading client-only drawing classes. Three GameTests pass. |
| Server validation | Server player fixtures exercise valid legacy/HQ saves, wrong session, stale revision, malformed raster, unrelated asset request, unheld slot, oversized/out-of-order chunks and HQ rejection from the legacy path. |
| Transfer / creator absent | A book is serialized, parsed, and transferred to a distinct server player fixture. Creator session is removed, the asset store is recreated, and the reader obtains matching image bytes. |
| Lectern server path | Scholar's editing menu can save and delete art on a lectern book; Scholar's read-only menu is denied editing. |
| Existing books | A vanilla writable book without addon data remains unchanged on read. Copying and item transmutation retain artwork plus unrelated custom data. |
| Data robustness | Automated tests cover random/worst-case raster size, canonical encoding, transparency, corrupt/truncated/oversized/trailing payloads, decompression bombs, path-safe hashes, bounded history, invalid PNGs, dimension/file limits, asset reload/deduplication/corruption, book manifests and packet codec limits. |

The 0.2.1 development distribution build ran 32 JUnit tests. The complete development bundle records the exact count and runtime pass markers in `evidence/test-execution.txt`.

## Not verified — do not treat as passed

- Native operating-system file-picker interaction. Its real callback is wired into the tested import path, but the automated GUI harness supplies a selected PNG fixture rather than interacting with the dialog.
- Two independently running multiplayer clients connected over TCP. The actual GUI exercises a local integrated-server connection; dedicated GameTests use distinct server player fixtures with captured payload replies. These are useful but do not equal a two-client network test.
- A production server deployment, its filesystem/backup policy, Linux client file dialogs, or a full modpack. No server credentials or live server test environment were provided, and the installed modpack was not modified.
- Full client-side lectern GUI workflows under simultaneous readers/editors. Only the server menu authorization/save/delete path was separately tested.
- Every Scholar formatting action, text import/export case, GUI scale, modded book item, other permission mod, or other NeoForge/Scholar release.
- Quota-exhaustion load testing, prolonged multi-user stress, simulated disk failure, and power-loss crash recovery. Quotas and atomic write paths are implemented, not all failure conditions were physically simulated.

## First server trial

Use a backed-up test copy of the world with the real modpack. Install the same addon JAR on the server and two clients. Confirm an old book's formatting first; then draw, import an HQ PNG via the native picker, save/reopen and resize it, sign/copy/trade the book, read it from the second client, save it in a chest, restart the dedicated server and reconnect. Test a writable book on a lectern as well. Verify the world's `data/scholar_illustrations/` folder is included in server backups.

The addon is **a compiled development release, not a claim of full modpack certification**. See README.md for resolution/storage limits and the fixed-page-index limitation.

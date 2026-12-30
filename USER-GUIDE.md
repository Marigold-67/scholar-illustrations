# Scholar Illustrations - 0.3.1-beta

Scholar Illustrations adds drawing and PNG illustration tools to Scholar's book editor. See TEST-RESULTS.md for beta verification.

## Installation

1. Stop Minecraft / the server. When upgrading, remove the previous Scholar Illustrations addon JAR from mods first; keep Scholar itself installed.
2. Keep or install **Scholar 1.2.9, 1.2.10, or 1.2.11 for NeoForge / Minecraft 1.21.1** on the server and each client. Use the same Scholar version on all sides.
3. Put **scholar-illustrations-1.21.1-0.3.1-beta.jar** into `mods` on the server and every player's client.
4. Start the server and clients. All sides need the same addon version.

Requires Java 21, Minecraft 1.21.1, and NeoForge 21.1.250 or later in the 21.1 branch. Built and runtime-tested against **21.1.259**. Other 21.1 versions in the declared range were not independently tested. Unsupported Scholar versions are rejected by NeoForge's dependency screen.

**Do not install the `-sources.jar` as a mod.** No other mod JAR, assets, source, or configuration needs editing. Scholar is a runtime dependency, not bundled or rebuilt. Sketchy Books and ImagineBook are not dependencies.

## Upgrading existing books

Books and world artwork saved by 0.2.1-dev and later carry over directly.

This release uses network protocol 5. Update the server and every client together before using books with more than 16 illustrated pages or more than eight HQ layers on a page. Existing SIA1, SIA2, and SIA3 artwork loads directly. Old pages default to Below text. Changing text order stores only book metadata and uses no extra artwork quota. Keep the world artwork folder. Images flattened by an older release must be reimported from the original PNG to recover detail.

## Using illustrations

Open an ordinary writable book in Scholar. Click the small **pencil button** beside the book to show **Draw L** and **Draw R**. These compact buttons open illustration mode for the left or right page. Click the pencil again to hide them. They start hidden; your choice is remembered for the current client session, independently of Scholar's own extra tools.

- The **Brush** and **Eraser** each remember their slider size. Both affect only the freehand drawing layer.
- Choose **Import PNG**, then compare **HQ Original** and **LQ Pixelated** in the preview. HQ keeps the source detail and saves the PNG as a movable layer. LQ flattens it into the drawing layer. Drag the image to move it and drag any corner to resize it proportionally. **Place** adds it to the draft. **Back** discards the preview.
- Each HQ import adds another layer. **PNG n of m** cycles through the images on a page. **Edit PNG** reopens the selected image's handles. Use **Done** to keep the new placement or **Back** to discard it. Resizing preserves the original pixels.
- **Options** contains artwork placement relative to the text, **Remove PNG**, and **Clear artwork**.
- **Undo** and **Redo** cover strokes, placed imports, image placement, layer order, and cleanup. Ctrl+Z and Ctrl+Y also work from the drawing toolbar. Up to 40 snapshots are retained within a 64 MiB budget.
- **Save** commits the draft and returns to the Scholar editor. **Cancel** asks for confirmation if the draft has unsaved changes.

Illustrations render below or above Scholar's normal text according to each page's saved choice. Text does not automatically wrap around drawings: leave blank lines or position the artwork away from writing. The existing formatting toolbar, signing screen, and reader stay in use. Written/signed books remain read-only.

## Limits and rendering

| Limit | Value |
| --- | --- |
| Freehand drawing | 114 × 128 pixels, RGBA4444 (16 levels/channel including alpha) |
| Preserved HQ PNG | Up to 16 per page, each up to 2048 × 2048, with a combined 32 MiB decoded limit |
| Input PNG file | At most 8 MiB; dimension limits checked before decoding |
| Display placement | Fits within the 114 × 128 page area; original pixels remain separate |
| Encoded page asset | At most 33 MiB |
| Network chunks | 24 KiB each, up to five chunks per client tick including at most four upload chunks, up to 16 download chunks in flight |
| Illustrated pages per book | All 100 Scholar page slots |
| Server world assets | 512 MiB |
| New unique uploads per player | 64 MiB cumulative |
| Server request limits | 12 control requests/s; 256 transfer operations/s and 4 MiB/s per player |
| Server in-flight buffers | 66 MiB total, one upload and two downloads per player, 120-second expiry |
| Client texture cache | Up to 32 page assets or two maximum-size decoded pages, plus corresponding GPU memory |
| Client disk cache | Approximately 64 MiB; large writes trigger trimming immediately |

HQ preserves the decoded source pixels even when placed small. Visible detail is still limited by the on-screen page size, display resolution and Minecraft GUI scale. Enlarging it later can use the original detail; resizing repeatedly does not degrade it. Drawing and HQ-off imports remain pixel-art resolution. HQ transparency is preserved; imported image metadata is discarded. Only processed artwork pixels and placement are sent, never filenames, local paths or unrelated files. The source PNG may be deleted after import. Animated PNGs are not supported as animations.

The reader loads artwork for the visible spread. Previously viewed page assets can reopen from the client disk cache, including after a client restart.

## Backups, moving worlds, and removal

**Back up the entire world, including `data/scholar_illustrations/`.** This folder contains immutable `.sia` artwork files and per-player quota ledgers. A book carries its page-to-image references in vanilla `minecraft:custom_data`; trading, copying, chests, and signing retain those references.

Art is fetched from the server when needed. The creator does not need to be online. Clients cache only processed page assets under `cache/scholar_illustrations/`; deleting that cache is safe while the server assets remain intact.

Moving only an item to a different world does not carry the separate artwork files. Copy the associated `.sia` files (or the complete artwork folder) into the destination world's artwork folder while its server is stopped. Keep the quota ledgers when restoring or migrating a full world. Missing assets show an unavailable-art message; text remains readable. A cached image on one client is not proof the server backup contains that image.

Deleting or replacing a drawing removes the book's reference but **does not delete the immutable asset**: another book, copy, offline inventory, or unloaded chest might still reference it. Orphans count against the bounded quotas; there is no automatic garbage collector or quota refund. Do not manually delete hash files unless you have audited all books and backups. AssetStore.java defines the quotas.

Removing the addon leaves vanilla book text and the unknown custom-data field usable by Scholar. Artwork is hidden until the addon and its world assets are restored. Editing book structure while the addon is absent can change which text shares an illustrated page.

## Known limitations

- **Illustrations belong to numbered pages. Scholar's text-page insertion/deletion and text import do not shift illustration references.** Review artwork placement after restructuring a book. This release deliberately avoids rewriting Scholar's text/history behavior.
- HQ PNG layers are displayed in import order, with a separate pixel drawing layer above them. Use the layer selector to edit or remove an HQ image as a whole.
- No automatic text flow, vector art, image export, or external hosting. Large/high-detail imports consume more server quota and take longer to transfer. Each saved pixel/size/position change produces a new immutable asset, so repeated HQ edits consume quota too. Changing only Above/Below text updates book metadata without consuming asset quota.
- Small GUI scales / unusually small windows may need adjusting Minecraft's GUI scale. The normal 320 × 240 minimum logical window is supported by the panel layout.
- Native picker interaction, simultaneous independent clients, and the full roleplay modpack need hands-on validation. A headless server test with distinct player fixtures is not an independent-client multiplayer test.
- Other mods that replace Scholar's screens, book data, permissions, or copying behavior may conflict. Narrow required mixins fail during loading if their exact targets are missing.

## Building and updating

Install a **JDK 21** (not only Java 8), set `JAVA_HOME` to it, then run:

```powershell
.\gradlew.bat clean build
```

On Linux/macOS: `bash ./gradlew clean build`. The Gradle 8.10.2 wrapper is included. First build downloads NeoForge, Minecraft development artifacts/assets, Scholar, and test libraries and can require over 1 GiB of downloads. Nothing is installed into your existing Minecraft profiles.

The installable JAR is `build/libs/scholar-illustrations-1.21.1-0.3.1-beta.jar`.

Development checks, each in its own isolated run directory:

```powershell
.\gradlew.bat test
.\gradlew.bat -PsmokeTest runGameTestServer
.\gradlew.bat -PsmokeTest runClient
.\gradlew.bat -PsmokeTest -PsmokeReload runClient
```

The GUI harness creates its own flat test world, exercises Scholar, saves and reloads it, then exits. Run the normal GUI test before the reload test. The file picker is bypassed with a generated PNG fixture. Smoke source/resources are only compiled with `-PsmokeTest`; never distribute a build made with that flag. Run `clean build` without it for distribution.

To support a newer Scholar release: inspect its actual editor/menu/save methods against the pinned upstream source, update the dependency in build.gradle and META-INF/neoforge.mods.toml, review only `integration/`, then rerun tests and both runtime checks. Do not simply broaden the version range without testing. Preserve old schema handling; unsupported future artwork manifests are rejected for editing.

License: GPL-3.0-only. Scholar remains the separate work of mortuusars. No Scholar binaries or assets are redistributed in this source bundle.

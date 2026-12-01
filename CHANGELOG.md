# Changes

## 0.2.2-beta

- Support Scholar 1.2.9 through 1.2.11 on NeoForge for Minecraft 1.21.1.
- Existing book artwork and placement data carry over without conversion.

## 0.2.1-dev

- Add a per-page Above text / Below text button beside Delete art. It affects both drawing and image; old artwork defaults below. Save/reopen/signing/trading retain the choice.
- Show a read-only text preview in the canvas and include order in Undo/Redo.
- Add a narrow reader foreground hook and editor foreground pass, keeping normal Scholar text and tooltips. Switching order never changes or deletes writing.
- Save order-only edits as book metadata using the current asset hash, without reuploading or charging image quota. SIA1/SIA2 files stay unchanged.
- Require network protocol 3; update server and all clients together.

## 0.2.0-dev

- Add HQ PNG import, enabled by default: keep original pixels up to 2048 × 2048 separately from its page rectangle. Scaling and positioning no longer flatten or resample an HQ image.
- Reopen saved images with Move PNG; retain full RGBA8888 color/transparency. Keep pixel drawing above the image, with image-aware undo/redo, removal and replacement. HQ off preserves the older flattened import option.
- Read old SIA1 assets unchanged; add bounded SIA2 assets and required protocol 2 with 24 KiB chunked upload/download. Validate large assets on a bounded background worker and revalidate permissions before commit.
- Bound transfer buffers/rates and decoded texture memory; increase per-player cumulative asset quota to 64 MiB. World quota remains 512 MiB.
- No Scholar or other mod files change. All clients and server must update together.

## 0.1.1-dev

- Fix artwork invisible in the writable Scholar editor: target its overridden renderBook method as well as the base renderer used by readers.
- Keep the same artwork format, hashes and book data; no migration or reimport is needed for already saved artwork.
- Replace the large always-visible controls with a small pencil toggle and compact Draw L / Draw R buttons, initially hidden. Toggling does not reset the text buffer or Scholar's own tools setting.
- Add framebuffer assertions immediately after Save for drawings and imported PNGs. The drawing assertion fails against the old renderer and passes with this fix.
- GUI smoke failures now fail the Gradle run rather than merely writing a failure report.

## 0.1.0-dev

Initial development build. The signed-book reader rendered art, but the writable editor's independent background override bypassed the illustration hook.

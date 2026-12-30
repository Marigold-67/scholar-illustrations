# Changes

## 0.3.1-beta

- Illustrate all 100 pages in a book and keep up to 16 HQ PNGs on each page within the 32 MiB decoded budget.
- Prepare saved artwork textures and check the local artwork cache off the render thread.
- Serve artwork from the server worker and skip a redundant full decode during downloads. A wider download window keeps both visible pages moving while keeping the existing rate and memory caps.
- Reuse the parsed artwork manifest while the book data is unchanged and omit it from image chunks and upload progress replies.
- Read artwork from earlier releases. Update the server and every client together to network protocol 5.

## 0.3.0-beta

- Keep up to eight HQ PNGs on each page within a combined 32 MiB decoded image budget. Use the PNG selector to edit or remove individual layers.
- Choose HQ Original or LQ Pixelated in the placement preview. Drag the image to move it and pull a corner to resize it proportionally.
- Draw on a centered page with a dimmed live-world backdrop, brush and eraser size sliders, and a cursor preview.
- Keep saved artwork from earlier releases. Multi-image pages use SIA3, and artwork transfers use network protocol 4. Update the server and every client together.
- Supports Scholar 1.2.9 through 1.2.11 on NeoForge for Minecraft 1.21.1. Requires Java 21.

## 0.2.3-beta.7

- Keep multiple HQ PNGs on the same book page. New imports add a layer, and the PNG selector targets individual images for editing or removal.
- Read older artwork directly and use a new format for multi-image pages. Update the server and all clients to network protocol 4.

## 0.2.3-beta.6

- Choose HQ Original or LQ Pixelated in the PNG import preview. Switch between them before placing the image.

## 0.2.3-beta.5

- Drag a PNG to move it and pull any corner to resize it proportionally inside the page. Confirm or discard placement with the contextual controls.
- Group import quality, text layering, and cleanup in Options. Show Edit PNG when the page contains a movable PNG and dim unavailable history buttons.
- Make clearing artwork an undoable draft edit that applies when saved.

## 0.2.3-beta.4

- Darken the full-screen drawing backdrop to 80% opacity.
- Center the drawing page itself and keep the tools beside it on the left.

## 0.2.3-beta.3

- Add a translucent tint across the whole drawing screen and center the tools and page over it.

## 0.2.3-beta.2

- Use the full screen for drawing with a live world backdrop. The page scales automatically to fit beside the tools.
- Use the slider to set brush and eraser size. Remove the size presets, Tab peek, and manual page zoom.

## 0.2.3-beta.1

- Dock the editor with controls on the left and the drawing page beside them, leaving the world visible around the panel. Hold Tab to hide the editor and release it to return to the same draft.
- Use a 1–16 pixel slider, six size presets, separate brush and eraser sizes, and a cursor preview of the pixels each tool affects. Zoom to 2x when the window has room.
- Redraw the illustration toggle as a pixel-art pencil.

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

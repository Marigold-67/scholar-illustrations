# Scholar Illustrations 0.3.0 Beta

For Minecraft 1.21.1 on NeoForge, with Java 21 and Scholar 1.2.9 through 1.2.11.

## What's new

- **Multiple HQ PNGs per page.** Import up to eight images within the page's 32 MiB decoded image budget. Use the PNG selector to move, resize, or remove each image individually.
- **Live PNG preview.** Switch between **HQ Original** and **LQ Pixelated** before placing the image. Drag to move it and pull a corner to resize it proportionally.
- **Updated illustration editor.** The page sits in the center beside the drawing tools, over a dimmed live-world backdrop. Brush and eraser sizes use sliders, and the cursor previews the current stroke size.
- **Simpler artwork options.** Change whether artwork sits above or below text, remove a PNG, or clear the draft from **Options**. Undo restores changes before saving.

## Upgrading from 0.2.x

Replace the previous Scholar Illustrations JAR with `scholar-illustrations-1.21.1-0.3.0-beta.jar` on the server and every client. Update them together because this release uses network protocol 4.

Existing illustrated books load directly. Keep the world's `data/scholar_illustrations/` folder with your world backup. Pages saved with multiple HQ images use the new SIA3 format.

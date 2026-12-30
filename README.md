# Scholar Illustrations

Scholar Illustrations is an addon for [Scholar](https://www.curseforge.com/minecraft/mc-mods/scholar) that lets players draw and place PNG images directly onto book pages. It was originally made for a Minecraft roleplay server, but works just as well for illustrated journals, stories, research notes, and other books.

## Features

- Draw on either page with a brush, eraser, multiple colors, adjustable tool sizes, and undo/redo.
- Use the updated illustration editor with a centered page, dimmed world backdrop, and brush/eraser sliders.
- Import PNGs with a live preview and choose **HQ Original** or **LQ Pixelated** before placement.
- Illustrate all 100 pages of a book, with up to 16 HQ PNGs per page and individual controls to move, resize, or remove them.
- Load artwork for the visible spread in the background, and reuse locally cached artwork when revisiting pages.
- Preserve original image detail (up to 2048 × 2048 pixels per HQ image), subject to a combined 32 MiB decoded image budget per page.
- Choose whether artwork appears above or below the book's text.
- Share illustrations with other players on the same server, including in signed books.

## Compatibility and installation

**Current addon version:** `0.3.1-beta`

- **Minecraft:** Java Edition 1.21.1
- **Mod loader:** NeoForge 21.1.250 or newer in the 21.1 series
- **Scholar:** NeoForge 1.2.9, 1.2.10, or 1.2.11
- **Java:** 21

Install Scholar and Scholar Illustrations in the `mods` folder on **both the server and participating clients**. Use matching versions across all sides. Scholar is required and is not included in the addon's JAR.

When upgrading, replace the previous addon JAR with `scholar-illustrations-1.21.1-0.3.1-beta.jar` on the server and every client at the same time (network protocol 5). Existing artwork from 0.2.1-dev and later loads directly. Existing SIA1, SIA2 and SIA3 artwork formats remain supported. Back up your world before upgrading.

This addon currently targets NeoForge on Minecraft 1.21.1 only. Other Scholar versions have not been verified.

## Using the addon

1. Open a writable book in Scholar.
2. Click the **pencil** button to show **Draw L** and **Draw R**.
3. Choose a page and draw, or select **Import PNG**.
4. Preview the image in HQ or LQ mode, drag to move it, and drag a corner to resize it proportionally. Select **Place** to add it.
5. Cycle through HQ images with the **PNG** selector and adjust the selected image with **Edit PNG**.
6. Open **Options** to change artwork placement relative to the text, remove a PNG, or clear artwork.
7. Save the draft to return to the book.

## Notes and limitations

- Illustrations are attached to page numbers; inserting or deleting text pages does not automatically move the artwork.
- Text does not automatically wrap around illustrations.
- Each page supports up to 16 HQ PNGs and a separate pixel drawing layer. Input PNGs are limited to 8 MiB each.
- The server stores artwork separately from book items. **Back up the whole world, including `data/scholar_illustrations/`.** Moving a book to another world does not automatically move the artwork files.
- Other mods that change Scholar's screens or behavior may conflict.

See the [user guide](USER-GUIDE.md) for detailed instructions, storage limits, backups, and troubleshooting.

## Development and testing

The repository includes its Java source, Gradle wrapper, unit tests, and opt-in runtime checks. Build with JDK 21:

```bash
./gradlew clean build
```

On Windows, run `gradlew.bat clean build`. The production JAR is written to `build/libs/scholar-illustrations-1.21.1-0.3.1-beta.jar`.

For 0.3.1 beta, dedicated-server GameTests passed against Scholar 1.2.9, 1.2.10 and 1.2.11. Singleplayer GUI checks passed on Scholar 1.2.11 with NeoForge 21.1.259. A stress fixture containing 1,600 HQ images across 100 pages successfully rendered the first and last spreads, loading only the two visible pages. In one local run, cold spreads rendered in about 1.45 seconds and the first spread reopened from disk in 40 ms. These timings do not represent remote-server latency or large modpack performance. Native file-picker interaction, independent TCP clients, and full modpack testing remain outside the automated test scope. The standalone JUnit task was blocked by missing offline dependencies.

- [Changelog](CHANGELOG.md)
- [0.3.1 beta release notes](RELEASE-NOTES.md)
- [Test results](TEST-RESULTS.md)
- [Implementation and maintenance notes](IMPLEMENTATION.md)

## Credits and license

Scholar Illustrations is an independent addon for [Scholar](https://github.com/mortuusars/Scholar), created by **mortuusars**. It is not affiliated with or endorsed by Scholar's original developer.

Scholar Illustrations is licensed under **GNU GPLv3 (GPL-3.0-only)**. See [LICENSE](LICENSE) for the full terms. Scholar itself is a separate required dependency and is not redistributed with this addon.


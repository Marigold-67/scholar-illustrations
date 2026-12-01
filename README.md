# Scholar Illustrations

Scholar Illustrations is an addon for [Scholar](https://www.curseforge.com/minecraft/mc-mods/scholar) that lets players draw and place PNG images directly onto book pages. It was originally made for a Minecraft roleplay server, but works just as well for illustrated journals, stories, research notes, and other books.

## Features

- Draw on either page with a brush, eraser, multiple colors, and adjustable brush sizes.
- Undo and redo drawing, image placement, and text-layer changes.
- Import PNG images and move or resize them on the page.
- Preserve higher-resolution PNGs (up to 2048 × 2048 pixels) without repeatedly resampling them when resized.
- Choose whether a page's artwork appears **above or below the book's text**, including drawings over writing.
- Hide or show the illustration controls using a small pencil button in Scholar's editor.
- Save illustrations with books so they remain visible to other players on the same server, including in signed books.

## Compatibility and installation

**Current addon version:** `0.2.2-beta`

- **Minecraft:** Java Edition 1.21.1
- **Mod loader:** NeoForge 21.1.250 or newer in the 21.1 series
- **Scholar:** NeoForge versions **1.2.9, 1.2.10, and 1.2.11**
- **Java:** 21

Install Scholar and Scholar Illustrations in the `mods` folder on **both the server and participating clients**. Use compatible, matching mod versions across the server and clients. Scholar is a required dependency; it is not included in this repository or the addon JAR.

When updating, replace the previous Scholar Illustrations JAR instead of keeping both versions. Existing illustrated books from `0.2.1-dev` can be used with `0.2.2-beta` without migrating artwork. Keep your world's artwork data when updating.

Compatibility with Scholar versions outside **1.2.9–1.2.11** has not been established. This addon currently targets Minecraft **1.21.1** only.

## Using the addon

1. Open a writable book in Scholar.
2. Click the **pencil** button to show **Draw L** and **Draw R**.
3. Choose a page and draw, or select **Import PNG** to place an image.
4. Use **Above text / Below text** to choose how the artwork overlaps the writing.
5. Save the illustration and continue editing your book normally.

HQ image importing is enabled by default. It preserves the image's original pixels separately from its position and size on the page. The **Move PNG** tool lets you adjust an existing HQ image after reopening the page. Turning HQ off flattens the next imported image into the lower-resolution drawing canvas.

## Notes and limitations

- Illustrations are attached to **page numbers**. Inserting or removing book pages does not automatically move their artwork with the text.
- Each page supports one preserved HQ PNG layer and a separate drawing layer; there is no general multilayer editor.
- Text does not automatically wrap around images or drawings.
- The input PNG limit is 8 MiB, with up to 2048 × 2048 pixels for preserved HQ imports.
- The server stores artwork separately from the book item. **Back up the entire world, including `data/scholar_illustrations/`.** Moving a book to another world does not automatically move its artwork files.
- Some other mods that replace Scholar's book screens or behavior may conflict with the addon.

## Development and testing

The project includes its Java source, Gradle wrapper, unit tests, and development-only runtime checks. Build with **JDK 21**:

```bash
./gradlew clean build
```

On Windows, use `gradlew.bat clean build` instead. The production JAR is written to `build/libs/scholar-illustrations-1.21.1-0.2.2-beta.jar`.

For this beta, dedicated-server GameTests passed against Scholar **1.2.9, 1.2.10, and 1.2.11**. An isolated Scholar 1.2.11 client passed 20 in-game checks covering drawing, PNG rendering, text layering, signing, saving, and reopening artwork. Independent live multiplayer clients and the native PNG file picker were not part of those automated checks. See `TEST-RESULTS.md` for details.

## Credits and license

Scholar Illustrations is an independent addon for [Scholar](https://github.com/mortuusars/Scholar), created by **mortuusars**. It is not affiliated with or endorsed by Scholar's original developer.

Scholar Illustrations is licensed under **GNU GPLv3**. See `LICENSE` for the full terms. Scholar itself is a separate required dependency and is not redistributed with this addon.

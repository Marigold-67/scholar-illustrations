# Scholar Illustrations 0.3.1 Beta

For Minecraft 1.21.1 on NeoForge, with Java 21 and Scholar 1.2.9 through 1.2.11.

## What's new

- **Illustrate all 100 pages** of a book, up from 16.
- **Up to 16 HQ PNGs per page**, up from eight. HQ images still share a 32 MiB decoded budget per page; each image can be up to 2048 × 2048 pixels and each input PNG up to 8 MiB.
- **Smoother artwork loading.** Only artwork for the visible spread is loaded, with image decoding and disk-cache lookups off the render thread. Previously viewed artwork can be reopened from the persistent local cache.
- Improved image transfer scheduling and reduced redundant book-manifest processing.

## Testing

Dedicated-server GameTests passed with Scholar 1.2.9, 1.2.10 and 1.2.11. An isolated singleplayer stress fixture contained 1,600 HQ images across 100 pages; the first and last spreads rendered all 32 images while loading just the two visible pages. In one local run, cold spreads rendered in about 1.45 seconds and a cached spread reopened from disk in 40 ms. Actual performance varies with artwork size, hardware, network latency and other mods. See [TEST-RESULTS.md](TEST-RESULTS.md) for the test scope.

## Upgrading

Replace the previous addon JAR with `scholar-illustrations-1.21.1-0.3.1-beta.jar` on the server and every client together. This update uses network protocol 5. Existing books and artwork carry over; keep the world's `data/scholar_illustrations/` folder in your world backup. Older builds do not support the expanded page and HQ-layer limits.


# Implementation and maintenance notes

## Inspected upstream

- Scholar 1.2.10, Minecraft 1.21.1 NeoForge: https://modrinth.com/mod/scholar/version/ZIsoNOTJ
- Source branch: https://github.com/mortuusars/Scholar/tree/1.21.1
- Source revision inspected: `7a75d647e1204060585dc2b5aeb8cc50b4f60c4d`
- Official dependency JAR SHA-1: `526a89718c72f90fbfa4ea00861cfa0cf2fa931c`
- NeoForge ModDevGradle: https://github.com/neoforged/ModDevGradle

The inspected book screen is `SpreadBookScreen`, with writable subclasses under `screen.edit` and readers under `screen.view`. Scholar uses vanilla `WRITABLE_BOOK_CONTENT` and `WRITTEN_BOOK_CONTENT` data components. Hand edits use `ServerboundEditBookPacket`; lectern edits use Scholar's `LecternEditBookC2SP`. Signing uses `ItemStack.transmuteCopy`, and Scholar's book-copy recipe uses `copyWithCount`, retaining unrelated item components.

No stable illustration API was found in those sources. This addon uses NeoForge ScreenEvent hooks to add controls, route modal input, and draw the panel; narrow runtime mixins supply page/book/slot access and artwork rendering. Scholar's files are never changed.

## Integration boundary

`integration/` contains the only mixins:

- SpreadAccess / EditAccess / HandAccess / ViewHandAccess: selected spread, GUI origin, book stack, normal save call, and actual hand slot.
- BookRenderMixin: render after the base page background, used by Scholar's readers.
- EditBookRenderMixin: below-text pass after the writable editor's own page background, plus above-text pass after its text widgets render. Scholar overrides the background method without calling its base.
- ViewBookRenderMixin: above-text pass immediately after the reader renders both pages' text and before link hover effects; required targeted runtime injection.
- EditPagesMixin: retain empty trailing pages that contain artwork through normal saves/signing.
- ViewPagesMixin / LecternPagesMixin: include art-only pages in page counts.

All target Scholar classes use `remap=false`; the inspected methods are named the same in the released NeoForge JAR. Required injection counts avoid silent partial integration. The mod dependency declares Scholar 1.2.9 through 1.2.11. The development build uses Scholar 1.2.11. Normal text insert/delete/history is intentionally untouched; art stays at absolute page indices.

The small IllustrationToolsButton toggles the page controls in place; it never rebuilds the editor or edits Scholar configuration.

ClientIntegration and IllustrationPanel are client-only. The common entrypoint and payload registry do not reference client classes. The dedicated GameTest runtime exercises this separation. The native picker uses Scholar's existing FileDialogs utility; PNG parsing and the raster editor are this addon's own implementation.

## Storage and transfer

`minecraft:custom_data.scholar_illustrations` contains `{format:1, revision:int, pages:[{page:int, hash:string, above_text?:boolean}]}`. The server merges this one namespace into existing custom data. Missing above_text defaults to false. This is a per-page choice shared by the drawing and HQ images; it is not a global client setting and does not change image hashes. Signing/copying/transfer retain it with the book. Page hashes are lowercase SHA-256, not paths or URLs. Unsupported future schemas and malformed existing manifests are rejected for editing.

Pixel-only assets remain byte-compatible with SIA1: four bytes `S I A 01`, followed by a bounded zlib stream of 114 × 128 RGBA4444 pixels. SIA2 adds one immutable HQ source and a placement rectangle. Its 16-byte header is `S I A 02` followed by six unsigned big-endian shorts: source width/height and display x/y/width/height. A zlib stream then contains a two-byte length, that many bytes of SIA1 drawing data, then exactly width × height RGBA8888 source pixels in A,R,G,B byte order. All original color/alpha bits are preserved. Placement changes share the immutable source in editor history and never resample it. Header dimensions/rectangle, encoded size, exact inflated length, trailing input and nested drawing bounds are validated. The server canonicalizes and hashes the result itself and never runs a PNG decoder.

SIA3 starts with `S I A 03` and one unsigned byte for the HQ layer count, followed by one 12-byte SIA2 layer header per image. The zlib payload contains the length-prefixed SIA1 drawing and each image source in back-to-front order. Up to 16 images share a 32 MiB decoded image budget per page. The decoder still reads SIA1 and SIA2, and the encoder emits those formats for drawings and single-image pages respectively. The existing book manifest schema supports all 100 Scholar page slots.

The required network protocol is `5`. Session and save replies carry the full manifest with the order flag for each referenced page. Image replies and upload progress acknowledgements omit it. ORDER performs a metadata-only save after checking the session and revision, using the existing server-side hash. Normal PUT and chunked saves commit the chosen flag with the illustration. Each packet byte array remains capped at 30,000 bytes before allocation. HQ assets use BEGIN(size), sequential PART(offset + at most 24 KiB), and COMMIT with server acknowledgements. GET replies use total size/offset and up to 24 KiB of data. The client shares a 16-chunk window across downloads and sends up to five chunks per tick, including up to four upload chunks. Small SIA1 assets retain the single-packet path. HQ uploads always use the validated chunked path. Exact declared length, ordered nonoverlapping chunks, maximum 33 MiB, one upload/two downloads per player and a global 66 MiB buffer budget bound assembly. Partial uploads and outgoing buffers expire lazily after 120 seconds. Control requests and transfer bytes/operations have separate per-player rate limits.

Client requests include only operation, actual hand/menu target, ephemeral session token, page or download offset, expected revision, content hash when reading, and processed artwork data. They contain no original PNG container, filename, filesystem path or metadata.

Writes require an editable vanilla book in the currently selected hand/offhand, or the player's active, valid Scholar lectern **editing** menu. Spectator writes are denied. The server binds a random session token to the actual server-side ItemStack object, slot/menu, and player; stale revision numbers and changed books are rejected. Sessions last until close, replacement, logout, or server shutdown so lengthy drawing sessions remain usable. Reads require a hash referenced by the book the player currently holds/views. A reader cannot request arbitrary server files.

Assets and quota ledgers use temporary files plus atomic replace where supported. The asset is durable before its book reference is committed. A crash can leave an unreferenced asset or conservative quota charge, but cannot intentionally commit a reference to an unfinished upload. Item/world durability then follows normal Minecraft saving. Lectern edits mark the block entity changed and notify viewers; held items use normal inventory synchronization plus an explicit acknowledgement to the editor.

Large/HQ upload validation, canonicalization, and artwork downloads run on one background worker with a three-task queue. Download reads verify the asset checksum and reuse the stored canonical bytes. The server rechecks the referenced hash if the book data changes during a download, and rechecks the target, session, and expected revision before committing a completed upload. Generation counters discard callbacks from a stopped server. Small raster saves remain synchronous and bounded to 30 KB. Asset writes and quota updates share a lock. The store counts existing artwork bytes on the first new write.

The reader requests artwork for the visible spread and reuses the parsed manifest while the book component is unchanged. Disk-cache reads, image decoding, and saved artwork pixel preparation run off the render thread. Texture uploads occur on the render thread, and moving or resizing an HQ layer reuses its original texture. Native HQ textures use linear filtering and the drawing texture uses nearest-neighbor filtering. Retained-resolution layers render back to front beneath drawing pixels. Each page chooses whether that combined artwork renders below or above Scholar text, in both editor and reader. The foreground pass flushes text and draws at a small positive depth. The canvas presents a read-only snapshot of the page text with the selected order, and undo history includes the order flag.

Immutable assets are conservatively retained, including unreferenced revisions, within 512 MiB/world and 64 MiB/player cumulative quotas. This avoids deleting assets referenced by unloaded books. Saving pixel/placement changes creates a new content-addressed asset containing the original source, so such revisions consume quota. Order-only changes keep the hash and asset unchanged and consume no additional asset quota. There is no garbage collection or refund. Book copies reuse existing hashes.

Client texture resources are explicitly released with an LRU bounded by 32 entries or two maximum-size decoded pages (plus corresponding GPU allocations). Draft textures and bounded undo history are separate. Large cache writes trim the disk cache immediately toward 64 MiB; small writes do so every 32 writes. Content hashes and format bounds are checked before cache use. Missing/corrupt assets show unavailable artwork without rewriting book references or text.

## Test boundary

See TEST-RESULTS.md. Development GUI/server harnesses are under `src/smoke/`, opt-in only. They are not present in the distributed normal JAR. Unit tests are under `src/test/`. No test launches or writes to an existing player modpack or production server.

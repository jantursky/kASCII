# Gallery pieces, set T

Six original animated pieces in `src/commonMain/kotlin/com/jantursky/kascii/gallery/t/`, three effects and three
shaders, all 192 by 48 cells on a dark ground. Each file has a `xxxPiece(seed)` factory returning an `AsciiPiece` and
an `AsciiXxx(...)` composable that plays it with `AsciiPieceView`. `galleryPiecesT` in `CatalogT.kt` lists them for
the catalog, and `TKit.kt` holds the shared canvas, noise and palette helpers (a copy of set O's kit with `T`
prefixes). The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Plasma ball | effects | 16 s | original | done | JVM text grid |
| Window rain | effects | 16 s | original | done | JVM text grid |
| Smoke rings | effects | 16 s | original | done | JVM text grid |
| Kaleidoscope | shaders | 18 s | original | done | JVM text grid |
| Julia morph | shaders | 20 s | original | done | JVM text grid |
| Warp tunnel plasma | shaders | 14 s | original | done | JVM text grid |

## Notes

- Plasma ball: the filaments' wiggle and swing use whole cycles per loop; one filament follows a fingertip that
  circles the glass once per loop.
- Window rain: each drop falls a whole number of laps per loop, slipping and sticking by a periodic term kept small
  enough that it never runs backwards; a drop's trail is cut by the window's edges so the wrap is out of sight.
- Smoke rings: four rings are born a quarter loop apart and each lives a full loop, fading in and out at the wrap.
- Julia morph: the constant walks once around a circle of radius 0.7885 per loop and the colour bands flow two whole
  cycles.
- Kaleidoscope and warp tunnel plasma: every angle and wave repeats a whole number of times per loop.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesTTest`) and golden frames
  (`GoldenPiecesTTest`, files in `src/jvmTest/resources/golden/t`).

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`; WasmJs and iOS builds not run.
- Colors on real light pages, and frame times on any device.

# Gallery pieces, set W

Three original animated objects in `src/commonMain/kotlin/com/jantursky/kascii/gallery/w/`, each a handcrafted scene
around one lit brass object, all 192 by 48 cells. Each file has a `xxxPiece(seed)` factory returning an `AsciiPiece`
and an `AsciiXxx(...)` composable that plays it with `AsciiPieceView`. `galleryPiecesW` in `CatalogW.kt` lists them for
the catalog, and `WKit.kt` holds the shared canvas, noise and palette helpers (a copy of set O's kit with `W`
prefixes, plus a segment-distance helper and cell-centre helpers). The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Pocket watch | objects | 12 s | original | done | JVM text grid |
| Music box | objects | 16 s | original | done | JVM text grid |
| Brass telescope | objects | 16 s | original | done | JVM text grid |

## Notes

- Pocket watch: the minute hand makes one turn per loop and the small seconds hand steps through two turns of 30
  steps. The hour hand stays at the seed's hour, because a true hour hand would not close the loop. A reflection
  crosses the crystal and leaves it at both ends, a glint runs along the chain twice and the crown flashes once.
- Music box: the pinned cylinder turns twice per loop with 16 steps per turn, so the tune ends where it began. Each
  tooth rings from the moment its pin passes the comb, and the note that rises from it depends on that time alone.
  The ballerina turns three times per loop.
- Brass telescope: every moving thing is periodic in the loop (twinkle rates are whole numbers per loop, clouds are
  sampled on a circle of noise, the bird crosses once, the shooting star streaks once at 5.5 s).

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesWTest`) and golden frames
  (`GoldenPiecesWTest`, files in `src/jvmTest/resources/golden/w`).
- Frames rendered to images and inspected at several times for each piece.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`.
- WasmJs and iOS compilation of this set, colors on real light pages, and frame times on any device.

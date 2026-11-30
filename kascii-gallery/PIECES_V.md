# Gallery pieces, set V

Six original animated pieces in `src/commonMain/kotlin/com/jantursky/kascii/gallery/v/`, three shapes and three
space scenes, all 192 by 48 cells on a dark ground. Each file has a `xxxPiece(seed)` factory returning an `AsciiPiece`
and an `AsciiXxx(...)` composable that plays it with `AsciiPieceView`. `galleryPiecesV` in `CatalogV.kt` lists them
for the catalog. `VKit.kt` holds the shared canvas, noise and palette helpers (a copy of set O's kit with `V`
prefixes) and `VDraw.kt` adds looping flow noise, glow, line-glyph segments, convex polygon fill and a star scatter.
The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Dodecahedron | shapes | 15 s | original | done | JVM text grid |
| Wireframe globe | shapes | 18 s | original | done | JVM text grid |
| Helix staircase | shapes | 16 s | original | done | JVM text grid |
| Black hole | space | 20 s | original | done | JVM text grid |
| Comet pass | space | 20 s | original | done | JVM text grid |
| Binary stars | space | 18 s | original | done | JVM text grid |

## Notes

- Dodecahedron: one full turn per loop about a pitching, rolling axis; the twelve faces come from the icosahedron
  corners and are sorted back to front, each shaded by a lamp with an engraved inner pentagon.
- Wireframe globe: shaded per cell by inverting the rotation, so land (three crossed noise samples), graticule and far
  side lines all come from one spin angle; one turn per loop, route heads and satellite make whole laps.
- Helix staircase: the steps move along the helix (a screw motion), which returns to the same picture after every two
  steps, so two steps per loop close the loop; the lamp, embers and column pulses all make whole cycles.
- Black hole: the disk is an analytic edge-on ring with a lensed arc over and under the shadow; each ring of gas turns a
  whole number of times per loop, and the star field drifts exactly one period (half the width, tiled twice) per loop.
- Comet pass: the comet enters off the right edge and leaves off the left once per loop with both tails fully off
  screen at the loop point; tail streaks use cross-faded flow noise so they stream and repeat exactly.
- Binary stars: one orbit per loop, the nearer star is drawn last so the two eclipse twice; surface convection uses the
  same cross-faded flow noise; the background galaxy has two arms and turns half a revolution per loop.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesVTest`) and golden frames
  (`GoldenPiecesVTest`, files in `src/jvmTest/resources/golden/v`).
- Frames at several times were read as text for every piece.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`.
- WasmJs and iOS builds of the new common code were not run.
- Colors on real light pages, and frame times on any device.

# Gallery pieces, set S

Six original animated scenes in `src/commonMain/kotlin/com/jantursky/kascii/gallery/s/`: three creatures and three
nature pieces, all 192 by 48 cells. Each file has a `xxxPiece(seed)` factory returning an `AsciiPiece` and an
`AsciiXxx(...)` composable that plays it with `AsciiPieceView`. `galleryPiecesS` in `CatalogS.kt` lists them for the
catalog, and `SKit.kt` holds the shared canvas, noise and palette helpers (a copy of set O's kit with `S` prefixes,
plus `ellipsoid` for lit shaded shapes, `stroke` for glyph lines and `flow` for looping flowing noise). The art and
code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Hummingbird | creatures | 12 s | original | done | JVM text grid |
| Bat cave | creatures | 16 s | original | done | JVM text grid |
| Octopus | creatures | 16 s | original | done | JVM text grid |
| Waterfall mist | nature | 16 s | original | done | JVM text grid |
| Prairie thunderstorm | nature | 18 s | original | done | JVM text grid |
| Autumn leaves | nature | 20 s | original | done | JVM text grid |

## Notes

- Hummingbird: the wings beat 60 times per loop, the body rocks and twice per loop the bird leans in so the bill
  slips into the bloom.
- Bat cave: bats are drawn as holes in the lit sky and as dim glyphs against dark rock; each flight repeats once or
  twice per loop, and the wing beat is three per second, so the loop closes.
- Octopus: the skin cycle, the breathing (eight beats) and every arm wave are whole numbers of cycles per loop.
- Waterfall mist: the streaks and the mist use `flow`, two lattice layers crossfaded half a cycle apart, so nothing
  jumps at the seam.
- Prairie thunderstorm: the lightning is on a fixed timetable (strikes near 4.0 s and 11.2 s, sheet lightning near
  15.4 s) and has decayed to nothing before the loop ends.
- Autumn leaves: each leaf falls once or twice per loop, and far leaves fade into the litter at the end of their
  fall, so a leaf never pops.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesSTest`) and golden frames
  (`GoldenPiecesSTest`, files in `src/jvmTest/resources/golden/s`).
- Rendered frames of every piece at several times were inspected as colour images made from the text grid.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`.
- Common code was not compiled for WasmJs or the iOS simulator.
- Colors on real light pages, and frame times on any device.

# Gallery pieces, set Q

Six original animated scenes in `src/commonMain/kotlin/com/jantursky/kascii/gallery/q/`, each a handcrafted setting
with a foreground subject, a lit middle ground and a hazy background, all 192 by 48 cells. Each file has a
`xxxPiece(seed)` factory returning an `AsciiPiece` and an `AsciiXxx(...)` composable that plays it with
`AsciiPieceView`. `galleryPiecesQ` in `CatalogQ.kt` lists them for the catalog, and `QKit.kt` holds the shared canvas,
noise and palette helpers (a copy of set N's kit with `Q` prefixes, plus `vgrad`, `polygon`, `reflect` and a
cross-fading `drift` noise that lets clouds and mist travel and still close the loop). The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Cyberpunk alley | scenes | 12 s | original | done | JVM text grid and PNG preview |
| Spaceport arrival | scenes | 16 s | original | done | JVM text grid and PNG preview |
| Haunted house storm | scenes | 14 s | original | done | JVM text grid and PNG preview |
| Barn at sunrise | scenes | 12 s | original | done | JVM text grid and PNG preview |
| Mountain cable car | scenes | 18 s | original | done | JVM text grid and PNG preview |
| Pagoda moon garden | scenes | 16 s | original | done | JVM text grid and PNG preview |

## Notes

- Cyberpunk alley: the street mirrors everything above it (`reflect`); rain streaks fall a whole number of times per
  loop, the hologram turns twice, the drone and the walker cross once.
- Spaceport arrival: the ship descends over the first 40 % of the loop, sits on the pad with a ramp and two crew, and
  lifts away over the last 38 %, so it is off screen at both ends of the loop.
- Haunted house storm: two lightning strikes per loop, each a flicker with an afterglow; clouds and fog drift with
  `drift`, which cross-fades two offsets of the same noise so the loop closes.
- Barn at sunrise: the rooster crows once per loop and the cry is typed out letter by letter; the sun rays turn by one
  ray spacing per loop.
- Mountain cable car: three cabins climb and three descend, spaced a third of the loop apart, so the pattern repeats
  after one loop.
- Pagoda moon garden: koi make one lap per loop, petals fall once per loop, the lake shows the pagoda and bridge by
  mirroring the rows above the waterline and the moon by a separate glitter path.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesQTest`) and golden frames
  (`GoldenPiecesQTest`, files in `src/jvmTest/resources/golden/q`).
- Frames at four times per piece rendered to a coloured PNG and checked by eye.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`; no WasmJs or iOS compile of this set.
- Colors on real light pages, and frame times on any device.

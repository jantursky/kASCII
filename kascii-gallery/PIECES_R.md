# Gallery pieces, set R

Six original animated scenes in `src/commonMain/kotlin/com/jantursky/kascii/gallery/r/`, all night or weather scenes,
192 by 48 cells with a dark ground. Each file has a `xxxPiece(seed)` factory returning an `AsciiPiece` and an
`AsciiXxx(...)` composable that plays it with `AsciiPieceView`. `galleryPiecesR` in `CatalogR.kt` lists them for the
catalog, and `RKit.kt` holds the shared canvas, noise, palette, glow and star helpers (a copy of set N's kit with an
`R` prefix, plus a `tone` helper that turns a light value into halftone dots or shaded blocks, an `RHeat` field that
paints flames and a `turn` helper for whole-turn sines). The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Beach bonfire | scenes | 12 s | original | done | JVM text grid only |
| Ice fishing at night | scenes | 16 s | original | done | JVM text grid only |
| Blacksmith forge | scenes | 12 s | original | done | JVM text grid only |
| Greenhouse in rain | scenes | 12 s | original | done | JVM text grid only |
| Dock in a thunderstorm | scenes | 14 s | original | done | JVM text grid only |
| Camping under the Milky Way | scenes | 16 s | original | done | JVM text grid only |

## Notes

- Every moving thing runs a whole number of cycles per loop (flame particles, rain, sparks, sines, drifting cloud and
  dust textures that scroll by whole periods of a tiling noise table), so the last frame flows into the first.
- Beach bonfire: the flames are a heat field filled by about 170 rising particles and painted with a fire ramp; the
  firelight flickers over the sand, the figures, the boat and the palms, and the foam line runs up the sand and back.
- Ice fishing at night: a bite (three per loop) bends the rod, shivers the line and sends ripples out of the hole; the
  tip-up flag drops once a loop.
- Blacksmith forge: the hammer swings eight times per loop; each blow throws a seeded fan of ballistic sparks and a
  flash that lights the shop.
- Greenhouse in rain: the interior is drawn once and seen through the glass; rain, runnels, eave drips, ripples and
  the reflection are drawn over it each frame.
- Dock in a thunderstorm: two lightning strokes per loop (the second a double flicker) light the sky, sea and dock;
  the bolt paths come from the seed.
- Camping under the Milky Way: the dust lanes drift along the band by one texture period per loop; a satellite crosses
  the whole frame once per loop and three shooting stars streak by at fixed times.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesRTest`) and golden frames
  (`GoldenPiecesRTest`, files in `src/jvmTest/resources/golden/r`).
- Frames rendered to images and inspected by eye on the JVM.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`; WasmJs and iOS builds not run.
- Colors on real light pages, and frame times on any device.

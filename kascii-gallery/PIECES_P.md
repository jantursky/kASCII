# Gallery pieces, set P

Six original animated scenes in `src/commonMain/kotlin/com/jantursky/kascii/gallery/p/`, each a handcrafted landscape
or townscape with depth, a light source and moving parts, all 192 by 48 cells. Each file has a `xxxPiece(seed)`
factory returning an `AsciiPiece` and an `AsciiXxx(...)` composable that plays it with `AsciiPieceView`.
`galleryPiecesP` in `CatalogP.kt` lists them for the catalog, and `PKit.kt` holds the shared canvas, noise and palette
helpers (a copy of set N's kit with `P` prefixes, plus a tiling noise helper for layers that slide a whole span per
loop). The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| Hot air balloon festival | scenes | 20 s | original | done | JVM text grid and preview render |
| Monorail city at night | scenes | 16 s | original | done | JVM text grid and preview render |
| Japanese shrine in snow | scenes | 20 s | original | done | JVM text grid and preview render |
| Fishing village at dusk | scenes | 16 s | original | done | JVM text grid and preview render |
| Desert oasis at night | scenes | 18 s | original | done | JVM text grid and preview render |
| Castle with fireworks | scenes | 20 s | original | done | JVM text grid and preview render |

## Notes

- Layers that slide (clouds, mist, smog, wind-blown sand) sample a noise lattice that tiles every span, and move
  exactly one span per loop, so the loop closes.
- Anything that cycles (snowflakes, sparks, smoke puffs, fireworks, burners, blinking lights) uses a whole number of
  cycles per loop; the monorail trains, traffic and birds cross the grid once or twice per loop.
- Monorail city: the near train runs left to right on the wide beam, the far one right to left on a thin beam.
- Castle with fireworks: eight shells (peony, willow, ring, two-color globe, heart) fire once or twice per loop; the
  lake is a mirror of the rows above the shore, shifted by a moving ripple.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesPTest`) and golden frames
  (`GoldenPiecesPTest`, files in `src/jvmTest/resources/golden/p`).
- Two or more rendered frames of every piece were looked at as colored previews and fixed where they looked broken.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`.
- WasmJs and iOS builds of the new files, colors on real light pages, and frame times on any device.

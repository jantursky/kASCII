# Gallery pieces, set U

Six original animated pieces in `src/commonMain/kotlin/com/jantursky/kascii/gallery/u/`, three generative and three
physics, all 192 by 48 cells. Each file has a `xxxPiece(seed)` factory returning an `AsciiPiece` and an `AsciiXxx(...)`
composable that plays it with `AsciiPieceView`. `galleryPiecesU` in `CatalogU.kt` lists them for the catalog, and
`UKit.kt` holds the shared canvas, noise and palette helpers (a copy of set O's kit with `U` prefixes, plus `capsule`,
`sphere` and `glow` painters for lines, shaded balls and soft light). The art and code are original.

| Piece | Category | Loop | Ported from | Status | Platforms checked |
| --- | --- | --- | --- | --- | --- |
| L-system fern | generative | 18 s | original | done | JVM text grid |
| Lissajous weave | generative | 16 s | original | done | JVM text grid |
| Flow field particles | generative | 16 s | original | done | JVM text grid |
| Newton's cradle | physics | 12 s | original | done | JVM text grid |
| Pendulum wave | physics | 20 s | original | done | JVM text grid |
| Billiards break | physics | 16 s | original | done | JVM text grid |

## Notes

- L-system fern: a turtle reads the string of X -> F+[[X]-X]-F[-FX]+X, F -> FF after five rewrites; each step is born
  when its distance from the root is reached, so the plant grows outward and retracts again at the end of the loop.
- Lissajous weave: the relative phase of the strands is `pi/2 + 0.95 sin(2 pi t / loop)`, which never collapses the
  figure to a line and closes the loop exactly.
- Flow field particles: a particle's position is found by integrating from its own start through the field as it was
  during its life, so frames are independent of call order; the field blends two noise fields with `cos` and `sin` of
  the loop phase.
- Newton's cradle: the end balls swing as quarter periods of a pendulum, four full cycles per 12 s loop.
- Pendulum wave: pendulum `k` swings 9 + k times per 20 s loop and its length goes with the inverse square of that
  count, so all fifteen are back in line when the loop closes.
- Billiards break: the break is simulated once at construction (elastic collisions, cushion bounces, rolling friction,
  six pockets) and recorded 240 times a second; ball spin is integrated so spots and stripes roll with the ball.
  Balls fade in at the start of the loop and shrink away at the end, so the loop closes on an empty table.

## Verified

- `Grid.toText()` output of every piece on the JVM: determinism, size, seeds, call-order independence, loop
  closure, motion across the loop and the allowed glyph set (`PiecesUTest`) and golden frames
  (`GoldenPiecesUTest`, files in `src/jvmTest/resources/golden/u`).
- At least two frames of every piece were rendered to images and looked at while building.

## Not verified

- Not yet wired into the demo gallery or `GalleryComposeTest`.
- Not compiled for WasmJs or iOS in this set; colors on real light pages and frame times on any device.
- The fern and flow field render busily at 192 by 48; the flow field is the least polished piece.

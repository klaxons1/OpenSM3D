# OpenSM3D: Symbian performance overhead

> Baseline analysis, before the performance patch. See [the performance build](symbian-build.md) for implemented fixes and installable artifacts. Historical counts and code excerpts below describe the baseline revision, not the patched loader.

## Verdict

**Software GLES rasterization is the leading steady-frame bottleneck hypothesis.** Textured overdraw and widespread alpha testing deserve the first device test.

**The clearest calculated geometry waste is vertex expansion plus one-triangle strips.** Fixing this can reduce vertex work without changing visuals.

No Symbian device, installed binaries, frame capture, or timing trace was supplied. Therefore, this report cannot establish actual milliseconds, FPS, or bottleneck percentages. Source proves extra work, not which work dominates a specific phone.

The conclusion assumes the phone uses the supplied software GLES stack. Hardware GLES, another M3G build, or a slow Java VM can change the ranking.

## Scope and sources

Analysis date: 2026-11-30. Game revision: `82d9a2d0b9e68511180624b2fbd8c41ab982a57d`.

External revisions are pinned for repeatable inspection:

- [M3G source](https://github.com/shinovon/m3gcore/tree/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de), an experimental Symbian^3-to-9.3 port.
- [GLES source, SOMETHINKWORKS](https://github.com/klaxons1/GegberaGLES1RE/tree/4b31ebc4ff52576207409c592884542b6e247503), a reconstructed driver, not verified here against an installed phone binary.
- [Requested writing skill](https://github.com/JuliusBrussee/caveman/blob/41d4d9afb04a62a4ced3285326998b44895493b1/skills/caveman/SKILL.md): answer first, remove filler, preserve technical facts.

Relative game links are navigation aids into this checkout; changed line numbers may have shifted. Consult the stated baseline revision for original code. External links identify exact source lines. Asset counts cover `SM3D/res`, not the separate `SM3D/ogres` directory.

## 1. Where each frame spends work

[`GameScreen.paint`](../SM3D/src/code/GameScreen.java#L41) runs these stages:

1. `Scripts.checkPlayerAndSaveGame()` handles input and other game work.
2. `GameScene.updateGameTime()` updates animation and game state.
3. `GameScene.renderWorld()` binds the target, sets projection, renders, and releases the target.
4. `PlayerHUD.updatePlayerHUDState()` handles HUD work.
5. `repaint()` requests another paint.

[`MasterCanvas.paint`](../SM3D/src/code/MasterCanvas.java#L48) also calls `Thread.yield()`. Normal gameplay has no explicit fixed-rate sleep. Repaint delivery and platform presentation still add time.

[`renderWorld`](../SM3D/src/code/GameScene.java#L2396) issues **one Java `render(gameWorld)` call per rendered frame**, not one Java call per triangle.

That single call still contains substantial native work:

- [M3G world rendering](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_rendercontext.c#L1664) validates nodes, traverses the graph, builds a queue, then commits it.
- [Queue commit](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_renderqueue.c#L282) renders individual queued submeshes.
- [Mesh drawing](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_rendercontext.c#L942) applies lights, matrices, appearance, and vertex arrays.
- [Index submission](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_indexbuffer.c#L64) calls `glDrawElements` once per submitted index buffer.
- [Gerbera primitive processing](https://github.com/klaxons1/GegberaGLES1RE/blob/4b31ebc4ff52576207409c592884542b6e247503/src/gerbera/grApiFast.c#L355) fetches attributes, runs vertex processing, clips, and dispatches rasterization.

**Do not blame a Java/native crossing for every triangle. That path does not exist here.** Animation and node setters still cross the API boundary.

## 2. Calculated waste in packaged Z1 meshes

Run from the repository root:

```sh
python3 docs/analyze_symbian_assets.py
```

When outside the repository, pass the script's absolute path instead. The script locates assets relative to itself.

The companion script reads all 63 Z1 files. It checks complete consumption, valid submesh references, nonempty submeshes, and three-index strips.

### Vertex expansion

[`ResourceLoader.loadZ1Model`](../SM3D/src/code/ResourceLoader.java#L47) creates separate vertices for every triangle corner. Every corner receives position, normal, and UV attributes.

Calculated totals, each packaged mesh counted once:

- Real triangles: **2,180**.
- Source position entries: **1,558**.
- Runtime vertex entries: **6,540**.
- Distinct complete attribute tuples: **3,074**.
- Submeshes: **78**.

Deduplication must use position **and** normal **and** UV. Position-only merging breaks hard edges and texture seams.

```text
Vertex expansion = 6,540 / 3,074 = 2.128 times
Avoidable vertex entries = 6,540 - 3,074 = 3,466
Attribute bytes per vertex = 3*2 + 3*2 + 2*2 = 16
Current attribute payload = 6,540 * 16 = 104,640 bytes
Deduplicated payload = 3,074 * 16 = 49,184 bytes
Payload saving = 55,456 bytes = 53.00%
```

These are attribute payloads only. They exclude indices, native caches, Java temporary arrays, object headers, and M3G files.

Indexed reuse can also reduce transforms and lighting. **A 53% payload reduction does not imply a 53% frame-time reduction.** Cache capacity, index order, and pixel cost matter.

Examples:

- `Storage1_00.z1`: 206 triangles; 618 expanded vertices; 208 distinct attribute vertices.
- `Room1_00.z1`: 160 triangles; 480 expanded vertices; 121 distinct attribute vertices.
- `IndustryBuild3_00.z1`: 132 triangles; 396 expanded vertices; 208 distinct attribute vertices.

### One triangle per strip

The loader constructs one length-three strip for each triangle. It passes all those strips into one `TriangleStripArray` per submesh.

[M3G joins strips](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_indexbuffer.c#L324) using degenerate connectors. For `n` length-three strips in one submesh:

```text
Joined indices = 3 + (n - 1) * (3 + 3) = 6n - 3
Triangle candidates = joined indices - 2 = 6n - 5
Real triangles = n
Degenerate candidates = 5(n - 1)
```

Across the packaged Z1 corpus:

```text
Original corner indices = 3 * 2,180 = 6,540
Joined indices = 6 * 2,180 - 3 * 78 = 12,846
Triangle candidates = 12,846 - 2 * 78 = 12,690
Degenerate candidates = 12,690 - 2,180 = 10,510
```

These connectors do not shade pixels. They add index traversal and primitive-processing opportunities. The driver can reject degenerates cheaply.

**12,690 candidates do not mean 12,690 rasterized triangles or draw calls.** Ordinary submission remains one draw per visible submesh, subject to M3G workarounds.

Real stripification can reduce connectors. Vertex deduplication alone does not remove them.

### Alpha testing is nearly universal

Material bytes in the same assets contain:

- **74 / 78 submeshes:** alpha threshold `100`, loaded as `1.0f`.
- **1 / 78:** alpha threshold `50`, loaded as `0.5f`.
- **3 / 78:** threshold zero; these reference sky textures.
- **1 / 78:** explicit nonzero blending mode.
- **3 / 63 meshes:** first-submesh flag disables backface culling for the whole mesh.

Thus, **75 / 78 submeshes, or 96.15%, request alpha testing before runtime overrides**.

[M3G maps nonzero thresholds](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_compositingmode.c#L85) to `GL_ALPHA_TEST` with `GL_GEQUAL`. Threshold `1.0f` accepts fully opaque alpha, not partially transparent alpha.

This does not prove every test is unnecessary. Atlas regions, sprites, and foliage can require cutouts. Texture alpha must be inspected per material region.

A useful first experiment: disable alpha testing **only on proven opaque surfaces**, keeping all other material fields unchanged.

Do not set the asset threshold byte to zero blindly. The loader also changes emissive material behavior when that byte is zero.

**Corpus totals are not a frame workload.** Rooms instantiate meshes repeatedly; view culling removes some instances. Bots, sprites, and M3G geometry are outside this census.

## 3. Why pixel work leads the investigation

The software stack spends CPU time on texture lookup, interpolation, tests, fog, blending, and color writes.

Small triangle counts do not guarantee cheap rendering. Large overlapping quads can cover the screen several times.

[`ModChanges`](../SM3D/src/code/ModChanges.java#L304) already sets an explicit order:

- Ordinary geometry generally keeps the default layer.
- Forest and selected cutouts use layer `1`.
- Selected terrain uses layer `2`.
- Sky uses layer `3`, with depth writes disabled.
- Ordinary sprites use layer `63`; selected tree sprites get a cutout override in [`getSprite`](../SM3D/src/code/ResourceLoader.java#L307).

Forest before terrain may shade fragments that terrain later hides. Actual cost depends on depth, coverage, and the selected native pipeline.

[M3G appearance sorting](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_appearance.c#L96) prioritizes layer, blending, texture hashes, and state hashes. It is not a guaranteed opaque front-to-back sort.

Some forest alpha blending has already been replaced with alpha testing. Do not propose that existing change as a new fix.

### Workload model, not measured timing

Let:

- `P = viewport width * viewport height`.
- `D = average covered fragments per viewport pixel`, including covered fragments later rejected.
- `Cpixel = effective average CPU cycles per covered fragment` for the actual mix of paths.
- `Fcpu = CPU cycles per second available during rendering`.

```text
Tpixel_seconds = P * D * Cpixel / Fcpu
Tframe = Tlogic + Tanimation + TM3G_setup + Tgeometry + Tpixel
       + Ttarget_copy + THUD + Tscheduling
```

Use exclusive times when adding stages. Native geometry and pixels are nested inside the Java `render()` interval.

For illustration only, assume `Fcpu = 332,000,000`, target `20 FPS`, and `D = 3`:

```text
Total frame budget = 50 ms = 16,600,000 cycles

240 * 320 viewport:
  P = 76,800; covered fragments = 230,400
  Maximum pixel budget, ignoring everything else = 72.05 cycles/fragment

360 * 640 viewport:
  P = 230,400; covered fragments = 691,200
  Maximum pixel budget, ignoring everything else = 24.02 cycles/fragment
```

These clock, FPS, and overdraw values are assumptions, not phone specifications or measurements. Other work reduces those pixel budgets further.

Halving both viewport dimensions cuts pixel area by 75%, while leaving much setup and vertex work intact.

For a controlled two-resolution test, fit an approximate model:

```text
Tfull = A + B*P
Thalf = A + B*P/4
Full-resolution area-scaled cost = (Tfull - Thalf) / 0.75
Area-scaled share = (Tfull - Thalf) / (0.75*Tfull)
```

Example only: `Tfull = 100 ms`, `Thalf = 40 ms` gives an estimated 80% area-scaled share.

That share includes clears and area-dependent copies, not only rasterization. Separate copy timings before calling it pixel shading. Negative estimates or shares above 100% indicate noise or broken assumptions.

## 4. Target copying: conditional, potentially large

The game already binds with `Graphics3D.OVERWRITE`. Do not recommend adding it.

[M3G buffer validation](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_rendercontext.c#L495) selects direct or buffered rendering. `OVERWRITE` avoids restoring old target contents when buffering applies.

It does **not** guarantee direct rendering or eliminate copying the completed frame.

[Direct-render eligibility](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_rendercontext.inl#L712) depends on target format and EGL configuration.

[Buffered bitmap output](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_rendercontext.inl#L967) tries `eglCopyBuffers`. Its fallback calls `glReadPixels` and converts pixels once per clipped row.

A full-height fallback means 320 row reads at 240×320, or 640 at 360×640. This is conditional, not established for this phone.

Illustrative logical copy traffic:

```text
RGB565 source to RGB565 target: 2 bytes read + 2 written = 4P bytes/frame
RGBA8888 source to RGB565 target: 4 bytes read + 2 written = 6P bytes/frame

At 240*320, one RGB565 copy = 307,200 bytes/frame
At 20 FPS = 6,144,000 bytes/second
```

Caches, conversion, temporary buffers, allocation, bitmap locks, and platform presentation can add costs. Logical traffic does not equal external RAM traffic.

[`releaseTarget`](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_rendercontext.c#L1286) calls `glFinish`, then conditionally updates the target.

However, [this GLES reconstruction's `glFinish`](https://github.com/klaxons1/GegberaGLES1RE/blob/4b31ebc4ff52576207409c592884542b6e247503/src/gerbera/api_opengl/oglApi.c#L3435) flushes pending clears. Its name does not prove an expensive GPU stall. Most software draw work runs during submission.

## 5. ARM device path is not the desktop fallback

[Gerbera's pixel pipeline dispatch](https://github.com/klaxons1/GegberaGLES1RE/blob/4b31ebc4ff52576207409c592884542b6e247503/src/gerbera/grPixelPipeline.c#L912) executes compiled pipeline code on Symbian and supported 32-bit targets.

The same file contains `grExecutePixelPipeline64`, a nonnative host fallback. Its `earlyDepth` rule is **not evidence of the ARM pipeline's exact test ordering**.

Do not benchmark that fallback on x86-64 and report Symbian FPS. Do not claim alpha testing disables early rejection on ARM from that helper alone.

[Pipeline validation](https://github.com/klaxons1/GegberaGLES1RE/blob/4b31ebc4ff52576207409c592884542b6e247503/src/gerbera/grPixelPipeline.c#L1681) looks up a state signature. Cache misses generate and compile a pixel program.

- Cache hits still run pixel code.
- Compilation can cause cold-frame spikes.
- Stable state does not require recompiling every triangle.
- Cache churn could matter; count misses before blaming JIT compilation.

[M3G's supplied build](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/group/m3g.mmp#L30) enables ARMv6 and VFPv2 options. Do not assume this build represents every ARMv5 or non-VFP Symbian phone.

## 6. Other costs: keep them separate

### Animation and lighting

[`updateGameTime`](../SM3D/src/code/GameScene.java#L2152) animates lights and sprites, then updates game state. Bot paths call `animate()` repeatedly during gameplay.

M3G supports [CPU skinning during validation](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/src/m3g_skinnedmesh.c#L1652). Loaded mesh type and dirty state determine whether that work runs.

Crowded scenes can shift the bottleneck toward animation, skinning, transforms, or lighting. Count animated vertices and active lights per frame.

### Loading and garbage collection

The Z1 loader allocates temporary arrays, `Vector` objects, and boxed `Short` values. It also requests `System.gc()` after texture attachment.

These calls explain possible room-transition pauses. They are not proof of a full collection every steady gameplay frame.

Likewise, loading a new room can decode images and compile new pixel pipelines. Measure cold entry separately from warm gameplay.

### Filtering and materials

[`getTexture`](../SM3D/src/code/ResourceLoader.java#L268) already requests base-level nearest filtering. Do not assume bilinear sampling causes ordinary Z1 texture cost.

Material objects, normals, and default lighting can still add vertex work. Test unlit materials only where visuals permit it.

Replacing atlases with separate textures is not automatically faster. It can increase submeshes, draws, state changes, and texture-cache pressure.

### FPS counter is wrong

[`MathUtils.calcFps`](../SM3D/src/code/MathUtils.java#L54) calculates:

```java
framesCount * measureTime / 1000
```

The rate formula should divide by elapsed time:

```java
framesCount * 1000L / measureTime
```

The current code also skips incrementing the frame counter on the reporting call. Accurate instrumentation must count every completed frame.

Ignoring that skipped frame, the displayed-to-true rate ratio is `(elapsed_ms / 1000)^2`. A 1,200 ms window overstates rate by about 44%.

**Do not use the current FPS display to validate optimizations.** No game code was changed for this report.

## 7. Smallest useful on-device measurement

Record phone model, CPU, screen dimensions, OS, VM, installed M3G/GLES binary versions, and build flags first. Verify that software Gerbera handles this game.

Use identical save, room, camera, bot state, and animation time for comparisons. Freeze simulation or replay fixed ticks. Otherwise faster rendering changes the workload.

For each variant:

1. Exclude loading. Warm at least 100 frames; confirm pipeline misses settle.
2. Capture at least 600 steady frames. Repeat five times.
3. Store counters in preallocated arrays. Export after capture, not during drawing.
4. Report mean, median, p95, and p99 frame time. Compute throughput as total completed frames divided by total elapsed seconds.
5. Alternate baseline and variant runs to expose drift. Keep power and background activity comparable.

### Java timing brackets

Time these separately in the current paint path:

```text
scripts
updateGameTime
bindTarget
setViewport + setPerspective
render
releaseTarget
HUD
paint-end to next paint-start
```

`System.currentTimeMillis()` may be coarse. Aggregate intervals over many frames and measure timer overhead. Repeated zero values do not mean zero cost.

The final bracket includes scheduling and platform work outside the measured paint body. Do not label it pure display-copy time.

### Native timing and counters

Use `User::FastCounter()` with the device-reported counter frequency, for example through `HALData::EFastCounterFrequency`. Handle wraparound and calibrate overhead.

M3G already defines [profiling categories](https://github.com/shinovon/m3gcore/blob/a1c0fad7ae6051852b45f4d7e7a39e007e96f3de/inc/m3g/m3g_core.h#L302), including:

- `M3G_PROFILE_VALIDATE`, `M3G_PROFILE_SETUP`, `M3G_PROFILE_COMMIT`.
- `M3G_PROFILE_NGL_DRAW`, `M3G_PROFILE_SKIN`, `M3G_PROFILE_ANIM`.
- `M3G_STAT_RENDER_NODES`, `M3G_STAT_RENDER_NODES_CULLED`, `M3G_STAT_RENDER_NODES_DRAWN`.

Check whether those hooks collect data in the selected build. Enum definitions alone do not enable profiling.

Instrument Gerbera for submitted indices, vertex-cache misses, real/degenerate primitive counts, pipeline hits/misses, compile time, and raster time.

Record `ctx->target.buffered`, bitmap format, clip, copy path, copied pixels, and copy time. Keep setup, drawing, and copying exclusive when calculating shares.

Pixel counters inside hot loops perturb performance. Use a separate diagnostic build or sampled counters, then confirm timings without them.

### Controlled tests and their meaning

1. **Quarter-area viewport, unchanged geometry and projection aspect.** A large gain implicates pixels, clears, or area-dependent copies.
2. **Empty world, same target and viewport.** Estimates the target/clear floor; it does not reproduce all state and traversal costs.
3. **Disable forest and large sprites.** A large gain implicates those objects, but removes geometry and pixels together.
4. **Disable alpha testing only on verified opaque surfaces.** Isolates avoidable alpha-test state more closely.
5. **Deduplicate Z1 vertices, keep triangles and materials unchanged.** Tests vertex reuse and cache benefits.
6. **Stripify separately, keep vertex payload unchanged.** Tests connector and primitive-assembly overhead.
7. **Freeze bot animation while still drawing bots.** Tests animation and dirty skinning work without removing bot coverage.
8. **Disable HUD only.** Isolates HUD work and its allocations.

Keep the target bitmap unchanged during the viewport test. Otherwise copy cost changes too. Keep clipping controlled and record actual copied pixels.

Do not replace a filled viewport with a scaled offscreen image unless scaling is timed separately. That creates a different render path.

## 8. Fix order

1. **Repair measurement first.** Correct FPS accounting; collect stage timings on the actual phone.
2. **Test opaque alpha removal and overdraw reduction.** Keep alpha testing on genuine cutouts. Test opaque terrain before foliage where visibility stays correct.
3. **Deduplicate full Z1 attribute tuples.** Keep hard edges, UV seams, material assignment, winding, and visuals unchanged.
4. **Build useful strips.** Remove per-triangle strip connectors where topology permits. Do not confuse strips with separate draw calls.
5. **Fix target copying if measured large.** Preserve direct-compatible formats and verify the actual EGL path.
6. **Then reduce animation, lighting, and state churn where counters point.** Cache projection changes instead of resetting identical perspective each frame, but expect a smaller gain unless measured otherwise.
7. **Treat load-time allocation and forced GC separately.** Optimize room-entry pauses without presenting them as steady FPS gains.

**Bottom line:** software pixel work is the first hypothesis to test. Vertex duplication, degenerate strip connectors, and widespread alpha testing are proven work amplifiers. Device timings must choose the winner.

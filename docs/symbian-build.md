# Symbian performance build

## Download and install

- [OpenSM3D-symbian-perf.jar](../artifacts/OpenSM3D-symbian-perf.jar)
- [OpenSM3D-symbian-perf.jad](../artifacts/OpenSM3D-symbian-perf.jad)
- [Checksums](../artifacts/SHA256SUMS)
- [Build provenance](../artifacts/build-info.json)

Version: **1.2.5**. Requirements: **CLDC 1.1, MIDP 2.0, M3G/JSR-184, and MMAPI/JSR-135**.

Copy JAR and JAD together. Install through the JAD if the phone requires a descriptor. Back up existing saves before upgrading.

The MIDlet name, vendor, entry point, and record-store names remain unchanged. Actual upgrade and save compatibility still need a phone test.

**This build is compiled and CLDC-preverified. It has not been launched on a Symbian phone or emulator.** No measured FPS gain is claimed.

## Implemented fixes

### Geometry

`Z1Geometry` replaces boxed `Short`/`Vector` construction with primitive arrays and a hash table.

- Deduplicate complete position/normal/UV tuples, not positions alone.
- Preserve normal discontinuities and UV seams.
- Join consecutive triangles into longer strips when their directed edges match.
- Preserve each submesh's triangle order and winding. No global triangle sorting.
- Keep triangle count and submesh/material assignment unchanged.
- Apply culling and two-sided lighting per submesh instead of using the first submesh's flag for everything.
- Reject invalid indices and unsupported strip records; close resource streams on failure.

Results across all 63 packaged Z1 files, each counted once:

| Work or payload | Before | After |
| --- | ---: | ---: |
| Real triangles | 2,180 | 2,180 |
| Attribute vertices | 6,540 | 3,074 |
| Attribute bytes, excluding caches and indices | 104,640 | 49,184 |
| Strips | 2,180 | 1,137 |
| Indices before native strip joining | 6,540 | 4,454 |
| Indices after supplied M3G's joining algorithm | 12,846 | 6,772 |
| Degenerate strip candidates after native joining | 10,510 | 4,436 |

Attribute payload falls **53.00%**. Native joined-index count falls **47.28%**. Neither number is a frame-time speedup.

The JAR keeps original Z1 assets. The loader performs these changes when loading meshes. Counts exclude M3G meshes and per-room instance multiplicity.

### Textures and alpha tests

- Detect fully opaque PNG textures once at load time, using a temporary scanline buffer.
- Store opaque textures as `Image2D.RGB`; retain RGBA for any transparent or partially transparent pixel.
- Decode indexed texture data with `readFully`, avoiding the old truncated-input loop.
- Preserve the format's transparent-green palette key when used.
- Keep indexed textures indexed, using three-component palettes when fully opaque.
- Disable Z1 alpha tests only when the attached image is RGB. Keep original material colors and emissive behavior.

Both packaged indexed atlases are fully opaque under the game's palette-key rules. PNG alpha inspection confirms other affected Z1 textures are opaque.

The build also checks shared-texture consumers in all three M3G files. All 45 nodes, 27 vertex buffers, and three materials have opaque alpha. None of the 37 animation tracks animates alpha. This matters because RGB and RGBA textures can differ under `FUNC_REPLACE` when incoming alpha is not opaque.

**74 of the original 75 alpha-tested Z1 submeshes no longer need alpha testing.** The forest cutout remains alpha-tested. Existing runtime forest overrides remain intact.

This is not a blanket alpha-test disable. Sprites retain their alpha settings. No M3G material alpha tests were removed.

### Frame handling and loading

- Compute FPS as completed frames divided by elapsed time. Count the reporting frame too.
- Update FPS even with its display hidden; game logic reads this value.
- Reset FPS after screen activation, resume, and camera/room setup. Handle clock rollback.
- Cache camera projection by camera identity, dimensions, and optical-sight state.
- Keep setting the viewport after each target bind. Keep full resolution, FOV values, depth range, and perspective correction.
- Release the M3G target in `finally` when rendering throws.
- Compact retained texture-cache entries before appending new textures. Room transitions no longer overwrite retained entries.
- Search only occupied texture slots. If the fixed cache fills, return uncached textures rather than overflowing arrays.
- Remove per-submesh and per-sprite forced GC. Consolidate repeated world-teardown collections into one final request.

Room-boundary collection requests remain. The VM can still collect memory whenever needed.

## Deliberately unchanged

The original [overhead report](symbian-performance-overhead.md) separates source facts from device hypotheses.

The following cannot be honestly marked fixed by a game JAR alone:

- Native M3G/GLES rasterizer performance, ARM JIT behavior, or pipeline-cache churn.
- Direct versus buffered target selection and Symbian display-copy paths.
- Actual CPU, memory bandwidth, Java VM, and presentation scheduling costs.
- Whether pixels, skinning, geometry, or copying dominates a particular phone.

No native DLLs are bundled. No device driver is replaced. The game still uses the phone's M3G/GLES implementation.

Global layer reordering, reduced resolution, disabled genuine cutouts, and unlit replacements were not enabled without visual/device tests.

## Rebuild

Host: Linux x86-64, Python 3.9+, Git, outbound GitHub access. No system Java installation is required.

From repository root:

```sh
python3 tools/build.py
python3 tools/verify_midlet.py artifacts/OpenSM3D-symbian-perf.jar
(cd artifacts && sha256sum -c SHA256SUMS)
```

The build fetches pinned copies into ignored `.cache/` directories:

- `klaxons1/LLM-J2ME-SUITE` at `f56429fa2df6e84b364317e124b27bba02461f44`.
- `klaxons1/tools_linux_jdk8` at `7be76e541810614e3627d42c68759fab16055b7b`.

It compiles against the suite's CLDC/MIDP/M3G/MMAPI APIs with Java source/target 1.3. It then runs the suite's ProGuard 6.2.2 with `-microedition` to generate CLDC `StackMap` attributes.

Shrinking, optimization, and obfuscation are disabled. API stubs, tests, toolchains, and desktop libraries are not bundled.

ZIP timestamps, ordering, and permissions are fixed. Build provenance records a hash of source and resource content. A second build can use a separate output directory:

```sh
python3 tools/build.py --output-dir .cache/reproduction
cmp artifacts/OpenSM3D-symbian-perf.jar .cache/reproduction/OpenSM3D-symbian-perf.jar
```

## Validation completed

- Baseline sources compile with the supplied suite before changes.
- All 63 packaged Z1 meshes pass ordered triangle, winding, material, normal, and UV comparisons.
- 200 generated meshes exercise deduplication, degenerates, and attribute seams.
- 99 connected-strip fixtures exercise alternating winding and strip lengths.
- Invalid geometry, truncated indexed data, transparent keys, partial alpha, FPS windows, clock rollback, and texture-cache retention have regression checks.
- **29,814 assertions pass**, both before packaging and against the final preverified JAR.
- Static packaging checks find **37 version-47.0 classes**, **481 code methods**, and **289 methods with CLDC `StackMap` attributes**.
- Every control-flow/exception-handling method has a CLDC frame attribute.
- All **141 original resources** are present byte-for-byte. No API stubs or test classes are included.
- JAD size and manifest fields match the JAR.

The desktop tests use suite API stubs only for texture-cache reference identity. Stubs do not validate drawing, camera behavior, M3G allocation, or handset installation.

## Phone smoke test still required

1. Install the JAD/JAR pair; check for verification or missing-API errors.
2. Start a new game and load an existing save.
3. Inspect foliage edges, atlas seams, building faces, sky, and translucent effects.
4. Test optical sight, reload, weapon switching, menus, suspend, and resume.
5. Visit several rooms repeatedly; watch missing textures and memory growth.
6. Compare a fixed warm scene with the baseline using the original report's timing plan.

Do not infer a device speedup from desktop logic-test execution time.

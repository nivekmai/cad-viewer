# Changelog

## 1.11.4

- Restored consistent rotation speed at every zoom level, removing the excessive zoom-based slowdown introduced in 1.11.3.
- Rotation now pivots around the model surface where a drag begins, keeping that detail anchored on screen. Finds the pivot once per drag, including instanced SketchUp geometry, and ignores faces hidden by section cuts.
- Empty-space drags use the viewport center at the previous focus depth. Unlimited pinch zoom and pinch anchoring are preserved.

## 1.11.3

- Removed the 30× zoom cap. Pinch zoom now keeps the model point between your fingers anchored, including when panning at the same time.
- Reduced rotation sensitivity as you zoom in and moved the orbit center to the center of the view at model-center depth, keeping close-up navigation controlled after panning. Gesture sensitivity scales with the viewport size across screen densities.
- All file types share the same camera math for rendering and section picking. Added regression coverage for deep zoom, pinch anchoring, rotation displacement, saved cameras, and finger transitions.

## 1.11.2

- Restyled section editing with a slim 64 dp landscape slider, a separate compact floating action bar, and quieter translucent surfaces. The plane selector shows the active plane; Flip and a clearly labelled close action remain accessible.
- Preserved large touch targets, portrait layout, rotation state, and fullscreen clipping.

## 1.11.1

- Move the section editor to the left in landscape, with a vertical slider that increases upward. Portrait retains the horizontal slider. Rotation preserves the cut, side, and slider position; fullscreen still hides the editor.

## 1.11.0

- Removed the permanent bottom toolbar and information panel. Open/recent/browse, view controls, section analysis, model details, and gesture help are in the three-dot menu.
- Added centered XY, XZ, and YZ section planes alongside face picking; enlarged the section slider to a full-width 64 dp touch target with a 28 dp thumb.
- Added immersive fullscreen with a small accessible exit button and Back support. The current section cut and slider position are preserved when entering and leaving fullscreen.

## 1.10.2

- Fixed USDZ files failing to open on the phone with "Unsupported CAD format": the 1.10.0 USDZ import was wired into the JavaScript reader and the file router but the local engine guard still rejected the type before the reader started. The kitchen scan now opens.
- Added a regression test that the engine accepts every type the router sends it.

## 1.10.1

- Fixed USDZ vertex colors: per-vertex primvars:displayColor is now kept through the import and shown as a palette of up to 256 flat colors, one batch per color. LiDAR scans previously rendered as a single flat color.
- Bumped the conversion cache version so earlier flat-color USDZ conversions are rebuilt on next open.

## 1.10.0

- Added offline USDZ import for packages containing ASCII USD or binary USDC, including mesh transforms, units, material colors, and embedded textures.
- USDZ uses the shared retained renderer, section analysis, Recent models, and per-model conversion cache.
- Added binary/textured package, default-unit, malformed-input, and native/rendering integration tests. Static previews may omit animation and advanced USD features; viewing notes describe limitations.

## 1.9.0

- Added Recent models: reopen app-owned model snapshots without finding the original file. Each model keeps its own cached conversion; Manage shows storage use and removes saved copies.
- All importers now use retained GPU geometry by default, selected by geometry features rather than file type. Preserves textures, colors, lines, points, instances, and section clipping. Falls back to bounded streaming if a non-instanced retained allocation is unavailable.
- Identical source imports share a library entry; changed content is saved separately. Missing or invalid conversions are rebuilt from the saved source.

## 1.8.1

- Upload PLY geometry once and retain it on the GPU. Rotation, pan, zoom, and section changes no longer rebuild or transfer the mesh each frame.
- Pack GPU vertex colors into four bytes; disable blending for opaque PLY scans. Release buffers when changing models and rebuild them after graphics context loss.

## 1.8.0

- Added ASCII and binary PLY meshes and point clouds, preserving vertex colors with disk-backed geometry buffers.
- Cache converted CAD models on disk using source content fingerprints so reopening an unchanged file skips conversion.
- Pipeline four converter bridge chunks and allow five minutes for large CAD conversions.

## 1.7.1

- Added Flip beside the section slider to switch the visible half of the model without moving the cut plane or reloading geometry.
- The slider keeps its position and direction after flipping; new sections start on the original side.


## 1.7.0

- Cross-section analysis: tap Section in the footer, then tap a face to place the cut plane. A slider moves the plane through the model and hides everything on the far side; Done (or Section again) dismisses it without reloading the model. Tapping another face while the panel is open re-places the plane. The plane lives in model space, so it stays attached to the model when you rotate it, and it works for both the streaming and instanced render paths.
- Fixed a crash when starting a section on an instanced (CVM2) model: face picking read the baked triangle count from the static buffer, which only holds the static vertices, and ran past the end of it. Picking now sizes the static scan from the buffer itself, and a pick failure can no longer take the render thread down.

## 1.6.5

- SketchUp models now keep repeated components instanced instead of baking every placement into one triangle soup (new CVM2 mesh format; CVM1 kept as fallback). For the 3.0M-triangle test house: 898,982 unique triangles instead of 3,011,515, 326 instanced placements plus 292 static surfaces instead of 16,662 draw batches, and 152.7 MB of converted output instead of 227.3 MB.
- Geometry is uploaded to persistent GPU buffers once per model instead of re-streamed through a 1 MiB buffer on every frame, so rotating a large model no longer re-uploads hundreds of megabytes per frame.
- Textures are capped at 1024 px on the longest side before power-of-two rounding (504 MB of GPU texture memory for the test house becomes about 280 MB) and uploaded with mipmaps, so distant surfaces sample the matching mip level instead of the full-resolution texture.
- The converter-to-app bridge now sends 64 KiB chunks instead of 24 KiB, cutting JS-to-Java bridge calls for the test house from about 9,500 to about 3,500. Normals use a per-instance inverse-transpose matrix, so mirrored and non-uniformly scaled placements shade correctly.

## 1.6.4

- Stream geometry through one reusable GPU buffer in bounded batches, completing each upload batch before reusing it. Avoid model-sized client-array submissions and unbounded queued geometry copies.
- Terminate CAD workers before completion callbacks and wait for converter WebView disposal before preparing native geometry.
- Preserve all surfaces, materials, UVs and lines; no model size or triangle limits added. Diagnostic stages now distinguish texture upload, GPU streaming and completed frames.

## 1.6.3

- Reduced SketchUp import memory by replacing the reader's dense edge-ID flag table with storage for actual edges only. Geometry and textures are unchanged; no file or triangle limits added.
- Added local Crash diagnostics with Copy/Share in the overflow menu, including Android process-exit reasons, sampled memory, load stage, and caught/uncaught error details. Reports are never uploaded automatically.

## 1.6.2

- Fixed a crash when resizing transparent SketchUp textures by using Android-compatible premultiplied bitmaps and compensating in the texture shader.
- Report texture upload/render exceptions and memory failures in the app instead of leaving them unhandled on the render thread.
- Added native Android bitmap regression tests and a translucent shader blending check. No file or triangle limits were added.

## 1.6.1

- Fixed high peak memory use for large textured SketchUp models by memory-mapping geometry/UVs/encoded images and generating render buffers on disk.
- Decode textures from mapped streams and send CAD output in acknowledged chunks, avoiding model-sized transfer copies.
- Preserved all geometry and texture content; no file-size or triangle cutoff was reintroduced.

## 1.6.0

- Preserved SketchUp material colors, embedded PNG/JPEG textures, UV coordinates, and front/back materials through import and OpenGL rendering.
- Added texture tiling, alpha cutouts, and basic transparency; textures reload after GL context recreation and old model textures are released.
- Projected mapping and overlapping transparency may be approximate; other formats still use the existing single-color renderer.

## 1.5.3

- Removed the 500,000-triangle/segment cutoff from STL, shared geometry, 3MF, STEP, and SketchUp importing.
- Geometry arrays grow as needed; integer-overflow checks retain runtime array/buffer capacity validation.

## 1.5.2

- Removed fixed file-size limits from file copying, model parsers, CAD workers, expanded 3MF XML, and converted-output transfer. Large files are attempted regardless of their byte size.
- Fixed STL header reading for files larger than 2 GiB. Geometry-count and conversion-time limits remain.

## 1.5.1

- Fixed SketchUp files being disabled in Android’s file picker and CAD Viewer missing from Open with/Share by accepting Android’s historical `application/vnd.koan` and `application/x-koan` MIME labels for `.skp`.

## 1.5.0

- Added offline SketchUp (.skp) surface previews with nested component placements and millimeter dimensions.
- Added SKP picker filters, folder browsing, and open/share handling.
- Materials, textures, standalone edges, annotations, dimensions, and scene styles are not displayed; some SketchUp versions/features may be unsupported.
- Added browser regression tests for legacy/modern SKP files, component scale/placement, empty models, and invalid/truncated files.

## 1.4.0

- Migrated the Android UI, OpenGL renderer, CAD bridge, and all model/text parsers from Java to Kotlin.
- Preserved file formats, gestures, drawing annotations, and update compatibility.
- Version bumps now automatically prepare release APKs, source archives, checksums, and draft release notes after Android and CAD-engine tests pass.
- When GitHub signing is not enabled, the workflow explicitly labels the APK as unsigned; signing with the existing certificate is required before installation.

## 1.3.1

- First GitHub release of CAD Viewer, with automated Android builds, parser and CAD-engine tests, and lint checks.
- Signed, non-debuggable release APKs update the existing CAD Viewer / STL Viewer installation.
- Version bumps prepare draft releases with APKs, source, checksums, and release notes.

## 1.3

- Renamed STL Viewer to CAD Viewer.
- Added DXF/DWG text, multiline notes, visible block attributes, and saved dimension labels, arrows, and extension lines.
- Added Top view for reading plans and improved precision for lettering at large survey coordinates.

## 1.2.1

- Fixed a DWG import failure caused by malformed, unused material metadata.

## 1.2

- Added offline STEP/STP and DWG geometry previews.

## 1.1

- Added OBJ, 3MF, DXF, and offline SCAD support.
- Improved supported-file filters and added a folder-browser fallback.

## 1.0

- Initial offline STL viewer with rotation, pan, and zoom.

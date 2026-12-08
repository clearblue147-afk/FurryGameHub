# Third-party notices

## Kyant0/AndroidLiquidGlass

The AGSL lens shader in `app/src/main/java/com/clearblue/furrygamehub/GlassGpuLens.java`
is derived from the `backdrop` module of
https://github.com/Kyant0/AndroidLiquidGlass (Copyright 2025 Kyant),
licensed under the Apache License, Version 2.0:

    http://www.apache.org/licenses/LICENSE-2.0

Only the rounded-rect SDF, `circleMap` edge displacement and optional RGB
dispersion shader code were adapted. The upstream library's Compose layer
capture, blur and vibrancy effects are not copied; lower API levels and
software canvases use this project's own CPU optical implementation instead.

The adapted source is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR
CONDITIONS OF ANY KIND, either express or implied.

## Page-layer reflection

`GlassPageCapture.java` is this project's own framework-View implementation of
the idea behind the upstream `LayerBackdrop`: draw the real page content into an
offscreen bitmap and let the glass sample it. No Kotlin, Compose or upstream
`LayerBackdrop` source is copied; the implementation and dual base/overlay
snapshots are original.

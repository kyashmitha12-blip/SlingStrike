# SlingStrike browser game

This isolated Java 17 module contains the browser game's aiming, projectile
physics, collision, target destruction, score, ammunition, and round state. It
compiles with TeaVM; it does not modify or build the Android app. The website's
JavaScript handles browser input, WebGL drawing, WebXR session/tracking APIs,
and transferring state to and from the Java engine.

## Build and preview

From the repository root on Windows:

```powershell
.\gradlew.bat -p web-game build
```

The build runs the Java engine tests and writes
`website/generated/js/slingstrike.js`. Generated files are ignored by Git and
are recreated by the GitHub Pages workflow.

Serve `website/` over HTTP to preview the site:

```powershell
python -m http.server 8765 --directory website
```

Then open `http://localhost:8765/`. Choose **3D Game** for mouse or touchscreen
play. Aim and release repeatedly; clear all three targets within six shots.
Restart begins a new round.

Choose **AR Game** only on a device/browser that supports WebXR
`immersive-ar`, hit testing, and DOM overlay. GitHub Pages is served over HTTPS;
for local AR testing, use a secure local development origin and a compatible
mobile browser. Camera access is requested only after the user selects **Start
AR**. The browser's AR session supplies camera passthrough; this is not a
camera-preview substitute. Unsupported browsers can still play the 3D mode.

The WebGL renderer is shared between modes; WebXR supplies per-view projection
and tracked poses. The AR hit-test pose (or an XR anchor when available) keeps
the game placed in the real environment. Both modes use the same Java game
engine and round rules.

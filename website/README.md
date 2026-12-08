# SlingStrike showcase website

The static website is separate from the Android application. It offers two
browser game modes backed by the isolated Java/TeaVM engine:

- **3D Game:** mouse and touchscreen aiming in the custom WebGL renderer.
- **AR Game:** genuine WebXR `immersive-ar` camera passthrough with horizontal
  surface hit testing and a placement reticle. This requires a compatible
  browser/device, secure context, WebXR hit-test, and DOM overlay support.
  Camera permission is requested only after the user selects **Start AR**.

The Java engine owns aiming, projectile physics, collision, target state, score,
ammunition, and round outcomes. JavaScript handles WebGL rendering, browser
input, and WebXR lifecycle/tracking/placement. Both modes use the same Java
rules.

## Build and preview locally

Use JDK 17 and, from the repository root, build the browser game:

```powershell
.\gradlew.bat -p web-game build
```

This runs the Java engine tests and writes the generated bundle to the ignored
`website/generated/` directory. Serve `website/` with a static HTTP server and
open it in a browser:

```powershell
python -m http.server 8765 --directory website
```

Then open `http://localhost:8765/`. WebXR requires a supported mobile browser
and a secure context; `localhost` is permitted for local development, while
GitHub Pages is served over HTTPS. Desktop browsers without immersive AR show
an unsupported message and can still play the 3D mode.

## Add the released APK

When an APK is published, open `script.js` and set `APK_DOWNLOAD_URL` to the
direct download URL for that release asset. Until then, the buttons remain
marked "APK coming soon" and disabled.

## Add gameplay screenshots

Create `website/assets/`, add actual gameplay captures there, then replace the
three marked placeholder panels in `index.html` with image elements. Suggested
portrait capture ratio: 9:16.

## Deploy with GitHub Pages

The repository-root [`.github/workflows/deploy-pages.yml`](../.github/workflows/deploy-pages.yml)
builds the TeaVM Java game, then publishes this folder when website, browser
game, or workflow files change on `main`.

1. In repository **Settings → Pages**, choose **GitHub Actions** as the source.
2. Push the reviewed changes to `main`, or run **Actions → Deploy website to
   GitHub Pages** manually.
3. Wait for the workflow to succeed, then visit
   <https://kyashmitha12-blip.github.io/SlingStrike/>.

The static site needs no package installation or environment variables. The
Android/Gradle app and its dependencies remain separate.

# SlingStrike showcase website

This directory is a standalone, dependency-free static website. It does not modify or build the Android app.

## Preview locally

Open `index.html` in a browser, or serve this directory with any static file server. There is no package installation or build step.

## Add the released APK

When an APK is published, open `script.js` and set `APK_DOWNLOAD_URL` to the direct download URL for that release asset, for example:

```js
const APK_DOWNLOAD_URL = "https://github.com/kyashmitha12-blip/SlingStrike/releases/latest/download/SlingStrike.apk";
```

Both APK buttons will then point to the download. Until then they remain marked "APK coming soon" and disabled.

## Add gameplay screenshots

Create `website/assets/`, add actual gameplay captures there, then replace the three marked placeholder panels in `index.html` with image elements. Suggested portrait capture ratio: 9:16.

## Deploy with GitHub Pages

The repository-root [`.github/workflows/deploy-pages.yml`](../.github/workflows/deploy-pages.yml) publishes this folder to GitHub Pages whenever website files change on `main`.

1. Push the repository to GitHub.
2. In the repository, open **Settings → Pages** and set **Build and deployment → Source** to **GitHub Actions**.
3. Open the **Actions** tab and wait for `Deploy website to GitHub Pages` to finish successfully.
4. Visit <https://kyashmitha12-blip.github.io/SlingStrike/>.

No build tool, package installation, environment variables, or Android/Gradle build is needed for the static website.

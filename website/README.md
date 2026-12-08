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
2. In repository **Settings → Pages**, choose **GitHub Actions** as the deployment source.
3. Open **Actions → Deploy website to GitHub Pages → Run workflow**, select `main`, and start it.
4. Wait for the workflow to succeed, then visit <https://kyashmitha12-blip.github.io/SlingStrike/>.
5. After the first successful deployment, future pushes to `main` that change website files deploy automatically.

No build tool, package installation, environment variables, or Android/Gradle build is needed for the static website.

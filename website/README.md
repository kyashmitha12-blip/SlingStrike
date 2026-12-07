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

## Deploy to Render

The repository-root `render.yaml` is a Render Blueprint configuration for this static site. To deploy:

1. Push the repository to GitHub.
2. In Render, choose **New +** → **Blueprint** and connect `kyashmitha12-blip/SlingStrike`.
3. Review the `slingstrike-showcase` static site and select **Apply**.
4. Render reads `render.yaml`; the required settings are:
   - **Service type:** Static Site
   - **Root Directory:** `website`
   - **Build Command:** `echo "Static site: no build step"`
   - **Publish Directory:** `.`
5. After the deploy completes, open the `onrender.com` URL shown in the service dashboard.

For manual setup instead, choose **New +** → **Static Site**, connect the same repository, and enter those same root, build, and publish settings. No environment variables or Android/Gradle build settings are needed.

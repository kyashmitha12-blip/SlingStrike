# SlingStrike – Interactive AR Target Game

**Live Demo:** [Open SlingStrike Website](https://kyashmitha12-blip.github.io/SlingStrike/)

**GitHub Repository:** [https://github.com/kyashmitha12-blip/SlingStrike](https://github.com/kyashmitha12-blip/SlingStrike)

**Download Android APK:** Not yet published. Check [GitHub Releases](https://github.com/kyashmitha12-blip/SlingStrike/releases) for an APK when one is available.

SlingStrike is an Android augmented-reality target game. Scan for a horizontal surface, place a virtual slingshot, then aim and shoot at targets in the camera view. The project combines AR interaction with arcade-style score, time, ammunition, and level progression.

## Features

The Android source includes:

- ARCore horizontal surface detection and virtual game placement
- Virtual slingshot with drag-to-aim controls and a dotted trajectory preview
- Projectile movement and target collision checks
- Targets with health, score tracking, and impact effects
- Three configurable levels with changing target count, health, ammo, and time
- Timer and ammunition tracking, with victory and game-over result screens
- A top-five leaderboard stored locally on the device

The leaderboard is local; it is not an online or shared service.

## Technology stack

- Java
- Android Studio
- ARCore
- Sceneform
- XML layouts and Android resources
- Gradle

## Installation

1. Clone the repository:
   ```sh
   git clone https://github.com/kyashmitha12-blip/SlingStrike.git
   ```
2. Open the cloned project in Android Studio and allow Gradle sync to finish.
3. Connect an ARCore-supported Android device (minimum SDK 24) and grant camera permission.
4. Run the `app` configuration from Android Studio.
5. Slowly scan a horizontal surface, tap to place the game, and start playing.

The repository does not currently have a published APK. When a release is published, download its APK from the GitHub Releases page above.

## Screenshots

Actual gameplay screenshots have not been added yet. The showcase website contains clearly marked placeholders for:

- AR surface placement
- Aiming and trajectory
- In-game score and targets

Replace the placeholders with real captures when available; no gameplay images are fabricated.

## Live website and deployment

**Live Demo:** [https://kyashmitha12-blip.github.io/SlingStrike/](https://kyashmitha12-blip.github.io/SlingStrike/)

The website is a separate static site in [`website/`](website/). GitHub Pages hosts it directly from this repository; the Android application is not deployed as a website. Every push to `main` that changes the website or its Pages workflow triggers a deployment.

GitHub Pages deployment is defined in [`.github/workflows/deploy-pages.yml`](.github/workflows/deploy-pages.yml). To enable it in the repository:

1. Open **Settings → Pages** in the GitHub repository.
2. Under **Build and deployment**, choose **GitHub Actions** as the source.
3. Check the **Actions** tab for the `Deploy website to GitHub Pages` workflow. Once it succeeds, the Live Demo link above opens the published site.

For website-specific instructions, APK-link setup, and screenshot replacement guidance, see [`website/README.md`](website/README.md).

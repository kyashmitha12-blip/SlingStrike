(function () {
  "use strict";

  const overlay = document.getElementById("ar-overlay");
  const statusElement = document.getElementById("ar-status");
  const supportElement = document.getElementById("ar-support");
  const gameScale = 0.42;
  let support = "checking";
  let callbacks = null;
  let session = null;
  let referenceSpace = null;
  let viewerSpace = null;
  let hitTestSource = null;
  let currentHit = null;
  let reticleMatrix = null;
  let anchor = null;
  let placedMatrix = null;
  let isPlaced = false;
  let endDestination = "menu";
  let activePointer = null;
  let placementPointer = null;
  let placementVersion = 0;

  function setStatus(message) {
    if (statusElement.textContent !== message) {
      statusElement.textContent = message;
    }
  }

  function showSupport(message) {
    supportElement.textContent = message;
  }

  function initialize() {
    if (!navigator.xr || typeof navigator.xr.isSessionSupported !== "function") {
      support = "unsupported";
      showSupport("Immersive WebXR AR is not available in this browser. You can still play 3D.");
      return;
    }

    navigator.xr.isSessionSupported("immersive-ar").then(available => {
      support = available ? "supported" : "unsupported";
      showSupport(available
        ? "WebXR AR is available. Camera permission is requested only when you start AR."
        : "This browser or device does not support immersive WebXR AR. You can still play 3D.");
    }).catch(error => {
      support = "unsupported";
      showSupport("Could not check WebXR AR support: " + error.message);
    });
  }

  function matrixScale(matrix, amount) {
    const result = Array.from(matrix);
    for (let column = 0; column < 3; column++) {
      for (let row = 0; row < 3; row++) {
        result[column * 4 + row] *= amount;
      }
    }
    return result;
  }

  function resetPlacedGame() {
    if (anchor && typeof anchor.delete === "function") {
      anchor.delete();
    }
    anchor = null;
    placedMatrix = null;
    isPlaced = false;
    placementVersion++;
    currentHit = null;
    reticleMatrix = null;
    placementPointer = null;
    setStatus("Move your phone slowly to scan for a horizontal surface.");
  }

  function placeOnCurrentSurface() {
    if (isPlaced || !currentHit || !referenceSpace) {
      setStatus("No surface is detected yet. Move your phone to scan the area.");
      return;
    }
    const pose = currentHit.getPose(referenceSpace);
    if (!pose) {
      setStatus("The surface pose is not available yet. Keep scanning.");
      return;
    }

    placedMatrix = Array.from(pose.transform.matrix);
    isPlaced = true;
    reticleMatrix = null;
    const hit = currentHit;
    const thisPlacement = ++placementVersion;
    currentHit = null;
    setStatus("Game placed. Drag the slingshot to aim, then release to shoot.");

    if (typeof hit.createAnchor === "function") {
      hit.createAnchor().then(createdAnchor => {
        if (session && isPlaced && placementVersion === thisPlacement) {
          anchor = createdAnchor;
        } else if (createdAnchor && typeof createdAnchor.delete === "function") {
          createdAnchor.delete();
        }
      }).catch(() => {
        // The saved reference-space pose remains fixed if anchors are unavailable.
      });
    }
  }

  function onOverlayPointerDown(event) {
    if (!session || event.target.closest("button")) return;
    event.preventDefault();
    overlay.setPointerCapture(event.pointerId);
    if (!isPlaced) {
      placementPointer = event.pointerId;
      return;
    }
    activePointer = event.pointerId;
    callbacks.onPointer("down", event.clientX / window.innerWidth, event.clientY / window.innerHeight);
  }

  function onOverlayPointerMove(event) {
    if (activePointer !== event.pointerId || !session) return;
    event.preventDefault();
    callbacks.onPointer("move", event.clientX / window.innerWidth, event.clientY / window.innerHeight);
  }

  function onOverlayPointerUp(event) {
    if (!session) return;
    if (placementPointer === event.pointerId) {
      placementPointer = null;
      placeOnCurrentSurface();
      return;
    }
    if (activePointer !== event.pointerId) return;
    event.preventDefault();
    activePointer = null;
    callbacks.onPointer("up", event.clientX / window.innerWidth, event.clientY / window.innerHeight);
  }

  function onOverlayPointerCancel(event) {
    if (!session) return;
    if (placementPointer === event.pointerId) {
      placementPointer = null;
    }
    if (activePointer === event.pointerId) {
      activePointer = null;
      callbacks.onPointer("cancel", 0, 0);
    }
  }

  function finishSession(endedSession) {
    if (session !== endedSession) return;
    const destination = endDestination;
    if (hitTestSource && typeof hitTestSource.cancel === "function") {
      hitTestSource.cancel();
    }
    if (anchor && typeof anchor.delete === "function") {
      anchor.delete();
    }
    session = null;
    referenceSpace = null;
    viewerSpace = null;
    hitTestSource = null;
    currentHit = null;
    reticleMatrix = null;
    anchor = null;
    placedMatrix = null;
    isPlaced = false;
    activePointer = null;
    placementPointer = null;
    overlay.hidden = true;
    overlay.style.visibility = "";
    overlay.style.pointerEvents = "";
    placementVersion++;
    window.SlingStrikeRenderer.showMenu();
    if (destination === "3d") {
      callbacks.onStart3D();
    } else if (destination === "menu") {
      callbacks.onBackToMenu();
    }
  }

  function onSessionEnd(event) {
    finishSession(event.target);
  }

  function renderFrame(timestamp, frame) {
    if (!session || frame.session !== session) return;
    callbacks.onFrame(timestamp);

    if (isPlaced && anchor) {
      const anchorPose = frame.getPose(anchor.anchorSpace, referenceSpace);
      if (anchorPose) {
        placedMatrix = Array.from(anchorPose.transform.matrix);
      }
    }

    if (!isPlaced && hitTestSource) {
      const hits = frame.getHitTestResults(hitTestSource);
      currentHit = hits.length > 0 ? hits[0] : null;
      const pose = currentHit && currentHit.getPose(referenceSpace);
      reticleMatrix = pose ? Array.from(pose.transform.matrix) : null;
      setStatus(reticleMatrix
        ? "Surface found — tap the reticle to place the game."
        : "Move your phone slowly to scan for a horizontal surface.");
    }

    const worldMatrix = isPlaced && placedMatrix
      ? matrixScale(placedMatrix, gameScale)
      : null;
    const layer = session.renderState.baseLayer;
    window.SlingStrikeRenderer.renderXR(frame, referenceSpace, layer, worldMatrix, reticleMatrix);
    session.requestAnimationFrame(renderFrame);
  }

  async function start(callbacksArg) {
    callbacks = callbacksArg;
    if (support === "checking") {
      showSupport("Still checking AR support. Please tap Start AR again in a moment.");
      return;
    }
    if (support !== "supported") {
      showSupport("This browser cannot start immersive WebXR AR. Choose 3D Game to play.");
      return;
    }

    let request;
    overlay.hidden = false;
    overlay.style.visibility = "hidden";
    overlay.style.pointerEvents = "none";
    try {
      request = navigator.xr.requestSession("immersive-ar", {
        requiredFeatures: ["hit-test", "dom-overlay"],
        optionalFeatures: ["anchors", "local-floor"],
        domOverlay: { root: overlay }
      });
    } catch (error) {
      overlay.hidden = true;
      overlay.style.visibility = "";
      overlay.style.pointerEvents = "";
      setStatus("Could not start AR: " + error.message);
      return;
    }

    try {
      session = await request;
      endDestination = "menu";
      session.addEventListener("end", onSessionEnd, { once: true });
      await window.SlingStrikeRenderer.prepareXR(session);
      viewerSpace = await session.requestReferenceSpace("viewer");
      try {
        referenceSpace = await session.requestReferenceSpace("local-floor");
      } catch (_) {
        referenceSpace = await session.requestReferenceSpace("local");
      }
      hitTestSource = await session.requestHitTestSource({ space: viewerSpace });
      window.SlingStrikeRenderer.enterAR();
      callbacks.onStartAR();
      setStatus("Move your phone slowly to scan for a horizontal surface.");
      session.requestAnimationFrame(renderFrame);
    } catch (error) {
      const failedSession = session;
      if (failedSession) {
        endDestination = "none";
        try {
          await failedSession.end();
        } catch (_) {
          finishSession(failedSession);
        }
      }
      const detail = error && error.name === "NotAllowedError"
        ? "AR or camera permission was denied. Allow camera access in browser settings, then try again."
        : error && error.name === "NotSupportedError"
          ? "This device does not provide the required WebXR hit-test and DOM overlay features."
          : "Could not initialize WebXR AR: " + (error.message || String(error));
      setStatus(detail);
      showSupport(detail);
      overlay.hidden = true;
      overlay.style.visibility = "";
      overlay.style.pointerEvents = "";
    }
  }

  function endSession(destination) {
    endDestination = destination;
    if (!session) {
      if (destination === "3d") {
        callbacks.onStart3D();
      } else {
        callbacks.onBackToMenu();
      }
      return;
    }
    session.end().catch(error => {
      setStatus("Could not close the AR session cleanly: " + error.message);
    });
  }

  function resetPlacement() {
    if (!session) return;
    resetPlacedGame();
    callbacks.onRestart();
  }

  overlay.addEventListener("pointerdown", onOverlayPointerDown);
  overlay.addEventListener("pointermove", onOverlayPointerMove);
  overlay.addEventListener("pointerup", onOverlayPointerUp);
  overlay.addEventListener("pointercancel", onOverlayPointerCancel);

  window.SlingStrikeXR = {
    initialize,
    start,
    resetPlacement,
    backToMenu: () => endSession("menu"),
    exitTo3D: () => endSession("3d")
  };
})();

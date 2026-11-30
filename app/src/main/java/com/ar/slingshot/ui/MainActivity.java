package com.ar.slingshot.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.animation.ValueAnimator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.ar.slingshot.R;
import com.ar.slingshot.game.Leaderboard;
import com.ar.slingshot.game.LevelConfig;
import com.google.ar.core.Anchor;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Session;
import com.google.ar.sceneform.AnchorNode;
import com.google.ar.sceneform.ArSceneView;
import com.google.ar.sceneform.FrameTime;
import com.google.ar.sceneform.Node;
import com.google.ar.sceneform.math.Quaternion;
import com.google.ar.sceneform.math.Vector3;
import com.google.ar.sceneform.rendering.Color;
import com.google.ar.sceneform.rendering.Material;
import com.google.ar.sceneform.rendering.MaterialFactory;
import com.google.ar.sceneform.rendering.ShapeFactory;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

public class MainActivity extends AppCompatActivity {
    private static final float PROJECTILE_RADIUS = 0.055f;
    private static final float TARGET_RADIUS = 0.18f;
    private static final float GRAVITY = 9.81f;
    private static final float FORK_HEIGHT = 0.68f;
    private static final Vector3 REST_POUCH = new Vector3(0, 0.52f, 0.28f);

    private GameArFragment arFragment;
    private TextView statusText;
    private TextView scoreText;
    private TextView ammoText;
    private TextView timeText;
    private TextView levelText;
    private TextView resultText;
    private TextView leaderboardText;
    private TextView aimText;
    private LinearLayout topHud;
    private LinearLayout actionPanel;
    private FrameLayout gameTouchLayer;
    private Button startButton;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final List<Node> targets = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Node> trajectoryDots = new ArrayList<>();
    private final Map<Node, TargetState> targetStates = new IdentityHashMap<>();

    private Leaderboard leaderboard;
    private AnchorNode gameAnchor;
    private Node gameRoot;
    private Node leftBand;
    private Node rightBand;
    private Node pouch;
    private Node loadedBall;
    private Material ballMaterial;
    private Material targetOuterMaterial;
    private Material targetInnerMaterial;
    private Material targetCenterMaterial;
    private Material healthMaterial;
    private Material trajectoryMaterial;
    private Material impactMaterial;

    private int score;
    private int ammo;
    private int remainingTime;
    private int level = 1;
    private boolean arAvailabilityReady;
    private boolean sessionInitialized;
    private Session arSession;
    private boolean placed;
    private boolean gameRunning;
    private boolean isDragging;
    private boolean ammoInFlight;
    private boolean transitionPending;
    private float dragStartX;
    private float dragStartY;
    private float pullX;
    private float pullY;

    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            if (!gameRunning) return;
            remainingTime--;
            updateHud();
            if (remainingTime <= 0) {
                endGame(getString(R.string.game_over));
            } else {
                handler.postDelayed(this, 1000);
            }
        }
    };

    private final Runnable availabilityCheck = this::checkArSupport;
    private final Runnable nextLevel = () -> {
        transitionPending = false;
        if (placed && !isFinishing()) startLevel();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        arFragment = (GameArFragment) getSupportFragmentManager().findFragmentById(R.id.arFragment);
        statusText = findViewById(R.id.statusText);
        scoreText = findViewById(R.id.scoreText);
        ammoText = findViewById(R.id.ammoText);
        timeText = findViewById(R.id.timeText);
        levelText = findViewById(R.id.levelText);
        resultText = findViewById(R.id.resultText);
        leaderboardText = findViewById(R.id.leaderboardText);
        aimText = findViewById(R.id.aimText);
        topHud = findViewById(R.id.topHud);
        actionPanel = findViewById(R.id.actionPanel);
        gameTouchLayer = findViewById(R.id.gameTouchLayer);
        startButton = findViewById(R.id.startButton);
        leaderboard = new Leaderboard(this);

        startButton.setEnabled(false);
        startButton.setOnClickListener(v -> {
            if (!placed || gameAnchor == null || !sessionInitialized) {
                showStatus(R.string.ar_place_first);
                return;
            }
            startLevel();
        });
        findViewById(R.id.playAgainButton).setOnClickListener(v -> playAgain());
        findViewById(R.id.restartButton).setOnClickListener(v -> restartApp());
        findViewById(R.id.leaderboardButton).setOnClickListener(v -> toggleLeaderboard());

        gameTouchLayer.setOnTouchListener(this::handleGameTouch);
        arFragment.setOnSessionInitializationListener(this::onArSessionInitialized);
        arFragment.setOnTapArPlaneListener((hitResult, plane, event) -> placeGame(hitResult.createAnchor()));
        arFragment.getViewLifecycleOwnerLiveData().observe(this, owner -> {
    ArSceneView sceneView = arFragment.getArSceneView();

    if (sceneView != null) {
        sceneView.getScene().addOnUpdateListener(this::onSceneUpdate);
    }
});
        if (hasCameraPermission()) {
            checkArSupport();
        } else {
            showStatus(R.string.camera_permission_required);
        }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void checkArSupport() {
        if (isFinishing()) return;
        if (!hasCameraPermission()) {
            showStatus(R.string.camera_permission_required);
            return;
        }

        ArCoreApk.Availability availability = ArCoreApk.getInstance().checkAvailability(this);
        if (availability.isUnsupported()) {
            arAvailabilityReady = false;
            startButton.setEnabled(false);
            showStatus(R.string.ar_unsupported);
        } else if (availability.isSupported()) {
            arAvailabilityReady = true;
            sessionInitialized = arSession != null && hasCameraPermission();
            if (!sessionInitialized) showStatus(R.string.ar_initializing);
            handler.removeCallbacks(availabilityCheck);
        } else {
            arAvailabilityReady = false;
            showStatus(R.string.ar_checking);
            handler.removeCallbacks(availabilityCheck);
            handler.postDelayed(availabilityCheck, 300);
        }
    }

    private void onArSessionInitialized(Session session) {
        arSession = session;
        sessionInitialized = session != null && arAvailabilityReady && hasCameraPermission();
        if (!sessionInitialized) {
            startButton.setEnabled(false);
            showStatus(R.string.ar_session_error);
        } else if (!placed) {
            showStatus(R.string.searching_plane);
        }
    }

    private void placeGame(Anchor anchor) {
        if (!arAvailabilityReady || !sessionInitialized || !hasCameraPermission()) {
            anchor.detach();
            showStatus(!hasCameraPermission()
                    ? R.string.camera_permission_required : R.string.ar_initializing);
            return;
        }
        if (placed) {
            anchor.detach();
            return;
        }

        gameAnchor = new AnchorNode(anchor);
        gameAnchor.setParent(arFragment.getArSceneView().getScene());
        gameRoot = new Node();
        gameRoot.setParent(gameAnchor);
        Vector3 cameraLocal = gameAnchor.worldToLocalPoint(
                arFragment.getArSceneView().getScene().getCamera().getWorldPosition());
        Vector3 towardCamera = new Vector3(cameraLocal.x, 0, cameraLocal.z);
        if (towardCamera.length() < 0.05f) {
            Vector3 cameraForward = gameAnchor.worldToLocalDirection(
                    arFragment.getArSceneView().getScene().getCamera().getForward());
            towardCamera = new Vector3(-cameraForward.x, 0, -cameraForward.z);
        }
        if (towardCamera.length() > 0.05f) {
            gameRoot.setLocalRotation(Quaternion.lookRotation(
        towardCamera.scaled(-1f).normalized(), Vector3.up()));
        }
        createSlingshot();
        placed = true;
        startButton.setEnabled(true);
        startButton.setVisibility(View.VISIBLE);
        showStatus(R.string.tap_to_place);
        statusText.setVisibility(View.GONE);
    }

    private void createSlingshot() {
        CompletableFuture<Material> wood =
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.39f, 0.22f, 0.11f));
        CompletableFuture<Material> band =
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.08f, 0.08f, 0.08f));
        CompletableFuture<Material> ammoMaterial =
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.88f, 0.12f, 0.12f));
        CompletableFuture<Material> lineMaterial =
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.9f, 0.95f, 1.0f));
        CompletableFuture<Material> impact =
                MaterialFactory.makeOpaqueWithColor(this, new Color(1.0f, 0.62f, 0.08f));

        wood.thenAccept(material -> runOnUiThread(() -> {
            Node leftFork = createCylinderNode(material, 0.024f, 0.72f);
            leftFork.setParent(gameRoot);
            leftFork.setLocalPosition(new Vector3(-0.17f, 0.35f, 0.18f));
            Node rightFork = createCylinderNode(material, 0.024f, 0.72f);
            rightFork.setParent(gameRoot);
            rightFork.setLocalPosition(new Vector3(0.17f, 0.35f, 0.18f));
        })).exceptionally(error -> { showAsyncError(error); return null; });

        band.thenAccept(material -> runOnUiThread(() -> {
            leftBand = createCylinderNode(material, 0.009f, 1f);
            leftBand.setParent(gameRoot);
            rightBand = createCylinderNode(material, 0.009f, 1f);
            rightBand.setParent(gameRoot);
            pouch = new Node();
            pouch.setParent(gameRoot);
            pouch.setRenderable(ShapeFactory.makeSphere(0.045f, Vector3.zero(), material));
            pouch.setLocalPosition(REST_POUCH);
        })).exceptionally(error -> { showAsyncError(error); return null; });

        ammoMaterial.thenAccept(material -> runOnUiThread(() -> {
            ballMaterial = material;
            if (gameRunning) createLoadedBall();
        })).exceptionally(error -> { showAsyncError(error); return null; });
        lineMaterial.thenAccept(material -> runOnUiThread(() -> {
            trajectoryMaterial = material;
            if (placed) createTrajectoryDots();
        })).exceptionally(error -> { showAsyncError(error); return null; });
        impact.thenAccept(material -> impactMaterial = material)
                .exceptionally(error -> { showAsyncError(error); return null; });

        createTargetMaterials();
    }

    private void createTargetMaterials() {
        MaterialFactory.makeOpaqueWithColor(this, new Color(0.1f, 0.12f, 0.16f))
                .thenAccept(material -> targetOuterMaterial = material)
                .exceptionally(error -> { showAsyncError(error); return null; });
        MaterialFactory.makeOpaqueWithColor(this, new Color(0.94f, 0.94f, 0.9f))
                .thenAccept(material -> targetInnerMaterial = material)
                .exceptionally(error -> { showAsyncError(error); return null; });
        MaterialFactory.makeOpaqueWithColor(this, new Color(0.84f, 0.12f, 0.18f))
                .thenAccept(material -> targetCenterMaterial = material)
                .exceptionally(error -> { showAsyncError(error); return null; });
        MaterialFactory.makeOpaqueWithColor(this, new Color(0.2f, 0.85f, 0.35f))
                .thenAccept(material -> healthMaterial = material)
                .exceptionally(error -> { showAsyncError(error); return null; });
    }

    private Node createCylinderNode(Material material, float radius, float height) {
        Node node = new Node();
        node.setRenderable(ShapeFactory.makeCylinder(radius, height, Vector3.zero(), material));
        return node;
    }

    private void startLevel() {
        if (!placed || gameAnchor == null || !sessionInitialized) {
            showStatus(R.string.ar_place_first);
            return;
        }
        handler.removeCallbacks(timerTick);
        clearTargets();
        clearProjectiles();
        hideTrajectory();
        if (loadedBall != null) {
            loadedBall.setParent(null);
            loadedBall = null;
        }

        startButton.setVisibility(View.GONE);
        actionPanel.setVisibility(View.GONE);
        leaderboardText.setVisibility(View.GONE);
        statusText.setVisibility(View.GONE);
        topHud.setVisibility(View.VISIBLE);
        gameTouchLayer.setVisibility(View.VISIBLE);
        gameTouchLayer.setClickable(true);
        aimText.setVisibility(View.VISIBLE);

        if (level == 1) score = 0;
        ammo = LevelConfig.ammoCount(level);
        remainingTime = LevelConfig.timeSeconds(level);
        gameRunning = true;
        ammoInFlight = false;
        isDragging = false;
        pullX = 0;
        pullY = 0;
        updateHud();
        spawnTargets(LevelConfig.targetCount(level));
        createLoadedBall();
        handler.postDelayed(timerTick, 1000);
    }

    private void spawnTargets(int count) {
        if (targetOuterMaterial != null && targetInnerMaterial != null
                && targetCenterMaterial != null && healthMaterial != null) {
            addTargets(count);
            return;
        }
        CompletableFuture.allOf(
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.1f, 0.12f, 0.16f))
                        .thenAccept(material -> targetOuterMaterial = material),
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.94f, 0.94f, 0.9f))
                        .thenAccept(material -> targetInnerMaterial = material),
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.84f, 0.12f, 0.18f))
                        .thenAccept(material -> targetCenterMaterial = material),
                MaterialFactory.makeOpaqueWithColor(this, new Color(0.2f, 0.85f, 0.35f))
                        .thenAccept(material -> healthMaterial = material)
        ).thenRun(() -> runOnUiThread(() -> {
            if (gameRunning && placed) addTargets(count);
        })).exceptionally(error -> { showAsyncError(error); return null; });
    }

    private void addTargets(int count) {
        if (!gameRunning || gameAnchor == null) return;
        Quaternion facing = Quaternion.axisAngle(new Vector3(1, 0, 0), 90f);
        for (int i = 0; i < count; i++) {
            Node target = new Node();
            target.setParent(gameRoot);
            target.setLocalPosition(new Vector3(
                    (random.nextFloat() - 0.5f) * 1.6f,
                    0.32f,
                    -0.85f - random.nextFloat() * 1.35f));

            addTargetDisk(target, 0.18f, 0.035f, 0.02f, facing, targetOuterMaterial);
            addTargetDisk(target, 0.135f, 0.04f, 0.045f, facing, targetInnerMaterial);
            addTargetDisk(target, 0.085f, 0.045f, 0.073f, facing, targetCenterMaterial);

            TargetState state = new TargetState();
            state.health = level + 1;
            state.destination = randomTargetPosition();
            for (int pipIndex = 0; pipIndex < state.health; pipIndex++) {
                Node pip = new Node();
                pip.setParent(target);
                pip.setLocalPosition(new Vector3(-0.035f + pipIndex * 0.07f, 0.29f, 0.05f));
                pip.setRenderable(ShapeFactory.makeSphere(0.025f, Vector3.zero(), healthMaterial));
                state.healthPips.add(pip);
            }
            targets.add(target);
            targetStates.put(target, state);
        }
    }

    private void addTargetDisk(Node parent, float radius, float height, float z,
                               Quaternion facing, Material material) {
        Node disk = createCylinderNode(material, radius, height);
        disk.setParent(parent);
        disk.setLocalPosition(new Vector3(0, 0, z));
        disk.setLocalRotation(facing);
    }

    private Vector3 randomTargetPosition() {
        return new Vector3((random.nextFloat() - 0.5f) * 1.6f,
                0.32f, -0.85f - random.nextFloat() * 1.35f);
    }

    private void createLoadedBall() {
        if (!gameRunning || ammo <= 0 || ammoInFlight || ballMaterial == null
                || pouch == null || loadedBall != null) return;
        loadedBall = new Node();
        loadedBall.setParent(gameRoot);
        loadedBall.setLocalPosition(pouch.getLocalPosition());
        loadedBall.setRenderable(ShapeFactory.makeSphere(PROJECTILE_RADIUS, Vector3.zero(), ballMaterial));
    }

    private void clearTargets() {
        for (Node target : targets) target.setParent(null);
        targets.clear();
        targetStates.clear();
    }

    private void clearProjectiles() {
        for (Projectile projectile : projectiles) projectile.node.setParent(null);
        projectiles.clear();
        ammoInFlight = false;
        if (loadedBall != null) {
            loadedBall.setParent(null);
            loadedBall = null;
        }
    }

    private void updateHud() {
        scoreText.setText(getString(R.string.score_label, score));
        ammoText.setText(getString(R.string.ammo_label, ammo));
        timeText.setText(getString(R.string.time_label, remainingTime));
        levelText.setText(getString(R.string.level_label, level));
    }

    private boolean handleGameTouch(View view, MotionEvent event) {
        if (!gameRunning || gameAnchor == null || pouch == null || ammoInFlight) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                isDragging = true;
                dragStartX = event.getX();
                dragStartY = event.getY();
                updatePull(0, 0, view.getWidth(), view.getHeight());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (isDragging) {
                    updatePull(event.getX() - dragStartX, event.getY() - dragStartY,
                            view.getWidth(), view.getHeight());
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (isDragging) {
                    updatePull(event.getX() - dragStartX, event.getY() - dragStartY,
                            view.getWidth(), view.getHeight());
                    isDragging = false;
                    fireProjectile();
                }
                view.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                resetPouch();
                return true;
            default:
                return true;
        }
    }

    private void updatePull(float deltaX, float deltaY, int width, int height) {
        if (width <= 0 || height <= 0) return;
        pullX = clamp(deltaX / width * 0.9f, -0.38f, 0.38f);
        pullY = clamp(deltaY / height * 0.9f, -0.28f, 0.34f);
        Vector3 pouchPosition = new Vector3(pullX, REST_POUCH.y - pullY,
                REST_POUCH.z + Math.min(0.12f, (float) Math.hypot(pullX, pullY) * 0.25f));
        pouch.setLocalPosition(pouchPosition);
        if (loadedBall != null) loadedBall.setLocalPosition(pouchPosition);
        updateElasticBands(pouchPosition);
        drawTrajectory(pouchPosition);
    }

    private void updateElasticBands(Vector3 pouchPosition) {
        if (leftBand == null || rightBand == null) return;
        setCylinderBetween(leftBand, new Vector3(-0.17f, FORK_HEIGHT, 0.18f), pouchPosition);
        setCylinderBetween(rightBand, new Vector3(0.17f, FORK_HEIGHT, 0.18f), pouchPosition);
    }

    private void setCylinderBetween(Node cylinder, Vector3 start, Vector3 end) {
        Vector3 delta = Vector3.subtract(end, start);
        float length = delta.length();
        if (length < 0.001f) return;
        cylinder.setLocalPosition(Vector3.add(start, end).scaled(0.5f));
        Quaternion alignZ = Quaternion.lookRotation(delta.normalized(), Vector3.up());
        cylinder.setLocalRotation(Quaternion.multiply(
                alignZ, Quaternion.axisAngle(new Vector3(1, 0, 0), 90f)));
        cylinder.setLocalScale(new Vector3(1f, length, 1f));
    }

    private Vector3 launchDirection(Vector3 pulledPouch) {
        Vector3 aim = new Vector3(-pulledPouch.x, pullY, -0.58f - Math.max(0, pulledPouch.z - REST_POUCH.z));
        return aim.normalized();
    }

    private void createTrajectoryDots() {
        if (trajectoryMaterial == null || gameRoot == null || !trajectoryDots.isEmpty()) return;
        for (int i = 0; i < 24; i++) {
            Node dot = new Node();
            dot.setParent(gameRoot);
            dot.setRenderable(ShapeFactory.makeSphere(0.012f, Vector3.zero(), trajectoryMaterial));
            dot.setLocalScale(Vector3.zero());
            trajectoryDots.add(dot);
        }
    }

    private void drawTrajectory(Vector3 origin) {
        if (trajectoryMaterial == null) return;
        createTrajectoryDots();
        Vector3 direction = launchDirection(origin);
        float pullDistance = (float) Math.hypot(pullX, pullY);
        float speed = 3.2f + Math.min(5.5f, pullDistance * 13f);
        Vector3 velocity = direction.scaled(speed);
        Vector3 previous = origin;
        for (int i = 0; i < trajectoryDots.size(); i++) {
            float time = (i + 1) * 0.075f;
            Vector3 position = new Vector3(
                    origin.x + velocity.x * time,
                    origin.y + velocity.y * time - 0.5f * GRAVITY * time * time,
                    origin.z + velocity.z * time);
            trajectoryDots.get(i).setLocalPosition(position);
            trajectoryDots.get(i).setLocalScale(new Vector3(1, 1, 1));
            if (position.y <= PROJECTILE_RADIUS || segmentHitsTarget(previous, position)) {
                hideTrajectoryFrom(i + 1);
                break;
            }
            previous = position;
        }
    }

    private void hideTrajectoryFrom(int index) {
        for (int i = index; i < trajectoryDots.size(); i++) {
            trajectoryDots.get(i).setLocalScale(Vector3.zero());
        }
    }

    private void hideTrajectory() {
        hideTrajectoryFrom(0);
    }

    private void fireProjectile() {
        Vector3 origin = pouch.getLocalPosition();
        float pullDistance = (float) Math.hypot(pullX, pullY);
        if (pullDistance < 0.045f || ammo <= 0 || ballMaterial == null) {
            resetPouch();
            return;
        }

        if (loadedBall != null) {
            loadedBall.setParent(null);
            loadedBall = null;
        }
        hideTrajectory();
        float speed = 3.2f + Math.min(5.5f, pullDistance * 13f);
        Vector3 velocity = launchDirection(origin).scaled(speed);
        Node projectileNode = new Node();
        projectileNode.setParent(gameRoot);
        projectileNode.setLocalPosition(origin);
        projectileNode.setRenderable(ShapeFactory.makeSphere(PROJECTILE_RADIUS, Vector3.zero(), ballMaterial));
        projectiles.add(new Projectile(projectileNode, origin, velocity));
        ammo--;
        ammoInFlight = true;
        resetPouch();
        updateHud();
    }

    private void resetPouch() {
        pullX = 0;
        pullY = 0;
        if (pouch != null) pouch.setLocalPosition(REST_POUCH);
        if (loadedBall != null) loadedBall.setLocalPosition(REST_POUCH);
        updateElasticBands(REST_POUCH);
        hideTrajectory();
    }

    private void onSceneUpdate(FrameTime frameTime) {
        if (!gameRunning || gameAnchor == null) return;
        float delta = Math.min(frameTime.getDeltaSeconds(), 0.05f);
        if (delta <= 0) return;
        moveTargets(delta);
        updateProjectiles(delta);
    }

    private void moveTargets(float delta) {
        for (Node target : targets) {
            TargetState state = targetStates.get(target);
            if (state == null) continue;
            Vector3 current = target.getLocalPosition();
            if (Vector3.subtract(state.destination, current).length() < 0.04f) {
                state.destination = randomTargetPosition();
            }
            Vector3 offset = Vector3.subtract(state.destination, current);
            float step = Math.min(offset.length(), 0.14f * delta);
            if (step > 0) target.setLocalPosition(Vector3.add(current, offset.normalized().scaled(step)));
        }
    }

    private void updateProjectiles(float delta) {
        Iterator<Projectile> projectileIterator = projectiles.iterator();
        while (projectileIterator.hasNext()) {
            Projectile projectile = projectileIterator.next();
            projectile.age += delta;
            projectile.velocity = Vector3.add(projectile.velocity, new Vector3(0, -GRAVITY * delta, 0));
            Vector3 nextPosition = Vector3.add(projectile.position, projectile.velocity.scaled(delta));

            Node hitTarget = firstHitTarget(projectile.position, nextPosition);
            if (hitTarget != null) {
                TargetState state = targetStates.get(hitTarget);
                Vector3 impactPoint = closestPointOnSegment(projectile.position, nextPosition,
                        hitTarget.getLocalPosition());
                spawnImpact(impactPoint);
                damageTarget(hitTarget, state, projectile.origin);
                removeProjectile(projectile, projectileIterator);
                if (targets.isEmpty()) {
                    if (level >= LevelConfig.MAX_LEVEL) endGame(getString(R.string.victory));
                    else completeLevel();
                    return;
                }
                continue;
            }

            projectile.position = nextPosition;
            projectile.node.setLocalPosition(nextPosition);
            if (nextPosition.y <= PROJECTILE_RADIUS || projectile.age >= 4f) {
                spawnImpact(new Vector3(nextPosition.x, Math.max(0.02f, nextPosition.y), nextPosition.z));
                removeProjectile(projectile, projectileIterator);
            }
        }

        if (!gameRunning) return;
        if (!ammoInFlight) {
            if (ammo > 0) createLoadedBall();
            else if (gameRunning && projectiles.isEmpty() && !targets.isEmpty()) {
                endGame(getString(R.string.game_over));
            }
        }
    }

    private Node firstHitTarget(Vector3 from, Vector3 to) {
        for (Node target : targets) {
            if (distanceToSegment(target.getLocalPosition(), from, to)
                    <= TARGET_RADIUS + PROJECTILE_RADIUS) return target;
        }
        return null;
    }

    private boolean segmentHitsTarget(Vector3 from, Vector3 to) {
        for (Node target : targets) {
            if (distanceToSegment(target.getLocalPosition(), from, to)
                    <= TARGET_RADIUS + PROJECTILE_RADIUS) return true;
        }
        return false;
    }

    private float distanceToSegment(Vector3 point, Vector3 start, Vector3 end) {
        Vector3 segment = Vector3.subtract(end, start);
        float lengthSquared = Vector3.dot(segment, segment);
        if (lengthSquared <= 0.000001f) return Vector3.subtract(point, start).length();
        float t = clamp(Vector3.dot(Vector3.subtract(point, start), segment) / lengthSquared, 0f, 1f);
        Vector3 closest = Vector3.add(start, segment.scaled(t));
        return Vector3.subtract(point, closest).length();
    }

    private Vector3 closestPointOnSegment(Vector3 start, Vector3 end, Vector3 point) {
        Vector3 segment = Vector3.subtract(end, start);
        float lengthSquared = Vector3.dot(segment, segment);
        if (lengthSquared <= 0.000001f) return start;
        float t = clamp(Vector3.dot(Vector3.subtract(point, start), segment) / lengthSquared, 0f, 1f);
        return Vector3.add(start, segment.scaled(t));
    }

    private void damageTarget(Node target, TargetState state, Vector3 projectileOrigin) {
        if (state == null) return;
        state.health--;
        if (!state.healthPips.isEmpty()) {
            Node pip = state.healthPips.remove(state.healthPips.size() - 1);
            pip.setParent(null);
        }
        if (state.health <= 0) {
            float distance = Vector3.subtract(target.getLocalPosition(), projectileOrigin).length();
            score += 10 + (int) distance;
            target.setParent(null);
            targets.remove(target);
            targetStates.remove(target);
            updateHud();
        }
    }

    private void removeProjectile(Projectile projectile, Iterator<Projectile> iterator) {
        projectile.node.setParent(null);
        iterator.remove();
        ammoInFlight = false;
    }

    private void spawnImpact(Vector3 position) {
        if (impactMaterial == null || gameAnchor == null) return;
        Node flash = new Node();
        flash.setParent(gameRoot);
        flash.setLocalPosition(position);
        flash.setRenderable(ShapeFactory.makeSphere(0.08f, Vector3.zero(), impactMaterial));
        ValueAnimator animator = ValueAnimator.ofFloat(0.55f, 1.8f);
        animator.setDuration(180);
        animator.addUpdateListener(value -> {
            float scale = (float) value.getAnimatedValue();
            flash.setLocalScale(new Vector3(scale, scale, scale));
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                flash.setParent(null);
            }
        });
        animator.start();
    }

    private void completeLevel() {
        if (!gameRunning) return;
        if (level >= LevelConfig.MAX_LEVEL) {
            endGame(getString(R.string.victory));
            return;
        }
        gameRunning = false;
        handler.removeCallbacks(timerTick);
        level++;
        clearProjectiles();
        gameTouchLayer.setVisibility(View.GONE);
        aimText.setVisibility(View.GONE);
        showStatus(getString(R.string.level_ready, level));
        transitionPending = true;
        handler.postDelayed(nextLevel, 1600);
    }

    private void endGame(String result) {
        if (!gameRunning) return;
        gameRunning = false;
        handler.removeCallbacks(timerTick);
        handler.removeCallbacks(nextLevel);
        transitionPending = false;
        clearProjectiles();
        hideTrajectory();
        topHud.setVisibility(View.GONE);
        gameTouchLayer.setVisibility(View.GONE);
        aimText.setVisibility(View.GONE);
        actionPanel.setVisibility(View.VISIBLE);
        resultText.setText(getString(R.string.game_result, result, score));
        leaderboard.addScore(score);
    }

    private void playAgain() {
        level = 1;
        score = 0;
        startLevel();
    }

    private void restartApp() {
        Intent intent = new Intent(this, MainActivity.class);
        finish();
        startActivity(intent);
    }

    private void toggleLeaderboard() {
        leaderboardText.setText(leaderboard.format());
        leaderboardText.setVisibility(
                leaderboardText.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
    }

    private void showStatus(int message) {
        statusText.setText(message);
        statusText.setVisibility(View.VISIBLE);
    }

    private void showStatus(String message) {
        statusText.setText(message);
        statusText.setVisibility(View.VISIBLE);
    }

    private void showAsyncError(Throwable error) {
        runOnUiThread(() -> {
            if (!isFinishing()) {
                statusText.setText(getString(R.string.ar_session_error_detail, error.getMessage()));
                statusText.setVisibility(View.VISIBLE);
            }
        });
    }

    private float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static class TargetState {
        int health = 2;
        Vector3 destination;
        final List<Node> healthPips = new ArrayList<>();
    }

    private static class Projectile {
        final Node node;
        final Vector3 origin;
        Vector3 position;
        Vector3 velocity;
        float age;

        Projectile(Node node, Vector3 origin, Vector3 velocity) {
            this.node = node;
            this.origin = origin;
            this.position = origin;
            this.velocity = velocity;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasCameraPermission()) checkArSupport();
        else showStatus(R.string.camera_permission_required);
        if (gameRunning) handler.postDelayed(timerTick, 1000);
        if (transitionPending) handler.postDelayed(nextLevel, 1600);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(timerTick);
        handler.removeCallbacks(availabilityCheck);
        handler.removeCallbacks(nextLevel);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (gameAnchor != null) {
            gameAnchor.setParent(null);
            Anchor anchor = gameAnchor.getAnchor();
            if (anchor != null) anchor.detach();
        }
        super.onDestroy();
    }
}

(function () {
  "use strict";

  const targets = [
    { color: [0.96, 0.34, 0.19] },
    { color: [0.91, 0.64, 0.24] },
    { color: [0.37, 0.74, 0.48] }
  ];

  let canvas;
  let gl;
  let program;
  let sphere;
  let cylinder;
  let cube;
  let ring;
  let matrixLocation;
  let colorLocation;
  let projection;
  let view;
  let currentWorldMatrix;
  let mode = "menu";
  let gameState = {
    x: 0, y: 1.45, z: 1.3, visible: true, aiming: false,
    destroyedMask: 0, score: 0, status: "Loading Java game prototype…",
    ammo: 6, won: false, gameOver: false,
    targets: [[-2.25, 1.8, -4.1], [0, 1.95, -4.1], [2.25, 1.8, -4.1]]
  };
  let scoreElement;
  let statusElement;

  function compileShader(type, source) {
    const shader = gl.createShader(type);
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
      console.error("SlingStrike WebGL shader error:", gl.getShaderInfoLog(shader));
      gl.deleteShader(shader);
      return null;
    }
    return shader;
  }

  function createProgram() {
    const vertexShader = compileShader(gl.VERTEX_SHADER, `
      attribute vec3 aPosition;
      attribute vec3 aNormal;
      uniform mat4 uMatrix;
      uniform vec3 uColor;
      varying vec3 vColor;
      void main() {
        float light = max(dot(normalize(aNormal), normalize(vec3(-0.4, 0.8, 0.6))), 0.0);
        vColor = uColor * (0.58 + light * 0.42);
        gl_Position = uMatrix * vec4(aPosition, 1.0);
      }
    `);
    const fragmentShader = compileShader(gl.FRAGMENT_SHADER, `
      precision mediump float;
      varying vec3 vColor;
      void main() {
        gl_FragColor = vec4(vColor, 1.0);
      }
    `);
    if (!vertexShader || !fragmentShader) {
      return null;
    }
    const result = gl.createProgram();
    gl.attachShader(result, vertexShader);
    gl.attachShader(result, fragmentShader);
    gl.linkProgram(result);
    if (!gl.getProgramParameter(result, gl.LINK_STATUS)) {
      console.error("SlingStrike WebGL program error:", gl.getProgramInfoLog(result));
      gl.deleteProgram(result);
      return null;
    }
    return result;
  }

  function createMesh(positions, normals) {
    const positionBuffer = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, positionBuffer);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(positions), gl.STATIC_DRAW);
    const normalBuffer = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, normalBuffer);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(normals), gl.STATIC_DRAW);
    return { positionBuffer, normalBuffer, count: positions.length / 3 };
  }

  function createSphere(rows, columns) {
    const positions = [];
    const normals = [];
    const point = (row, column) => {
      const theta = row * Math.PI / rows;
      const phi = column * Math.PI * 2 / columns;
      const sinTheta = Math.sin(theta);
      return [
        sinTheta * Math.cos(phi),
        Math.cos(theta),
        sinTheta * Math.sin(phi)
      ];
    };
    for (let row = 0; row < rows; row++) {
      for (let column = 0; column < columns; column++) {
        const a = point(row, column);
        const b = point(row + 1, column);
        const c = point(row, column + 1);
        const d = point(row + 1, column + 1);
        [a, b, c, c, b, d].forEach(vertex => {
          positions.push(vertex[0], vertex[1], vertex[2]);
          normals.push(vertex[0], vertex[1], vertex[2]);
        });
      }
    }
    return createMesh(positions, normals);
  }

  function createCylinder(segments) {
    const positions = [];
    const normals = [];
    for (let i = 0; i < segments; i++) {
      const first = i * Math.PI * 2 / segments;
      const second = (i + 1) * Math.PI * 2 / segments;
      const a = [Math.cos(first), -0.5, Math.sin(first)];
      const b = [Math.cos(second), -0.5, Math.sin(second)];
      const c = [Math.cos(first), 0.5, Math.sin(first)];
      const d = [Math.cos(second), 0.5, Math.sin(second)];
      [a, b, c, c, b, d].forEach(vertex => {
        positions.push(vertex[0], vertex[1], vertex[2]);
        normals.push(vertex[0], 0, vertex[2]);
      });
    }
    return createMesh(positions, normals);
  }

  function createCube() {
    const faces = [
      [[0, 0, 1], [[-1, -1, 1], [1, -1, 1], [-1, 1, 1], [1, 1, 1]]],
      [[0, 0, -1], [[1, -1, -1], [-1, -1, -1], [1, 1, -1], [-1, 1, -1]]],
      [[1, 0, 0], [[1, -1, 1], [1, -1, -1], [1, 1, 1], [1, 1, -1]]],
      [[-1, 0, 0], [[-1, -1, -1], [-1, -1, 1], [-1, 1, -1], [-1, 1, 1]]],
      [[0, 1, 0], [[-1, 1, 1], [1, 1, 1], [-1, 1, -1], [1, 1, -1]]],
      [[0, -1, 0], [[-1, -1, -1], [1, -1, -1], [-1, -1, 1], [1, -1, 1]]]
    ];
    const positions = [];
    const normals = [];
    faces.forEach(face => {
      const vertices = face[1];
      [vertices[0], vertices[1], vertices[2], vertices[2], vertices[1], vertices[3]]
        .forEach(vertex => {
          positions.push(vertex[0] * 0.5, vertex[1] * 0.5, vertex[2] * 0.5);
          normals.push(face[0][0], face[0][1], face[0][2]);
        });
    });
    return createMesh(positions, normals);
  }

  function createRing(segments) {
    const positions = [];
    const normals = [];
    for (let i = 0; i < segments; i++) {
      const a = i * Math.PI * 2 / segments;
      const b = (i + 1) * Math.PI * 2 / segments;
      const outerA = [Math.cos(a), 0, Math.sin(a)];
      const outerB = [Math.cos(b), 0, Math.sin(b)];
      const innerA = [Math.cos(a) * 0.78, 0, Math.sin(a) * 0.78];
      const innerB = [Math.cos(b) * 0.78, 0, Math.sin(b) * 0.78];
      [outerA, innerA, outerB, outerB, innerA, innerB].forEach(vertex => {
        positions.push(vertex[0], vertex[1], vertex[2]);
        normals.push(0, 1, 0);
      });
    }
    return createMesh(positions, normals);
  }

  function identity() {
    return [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
  }

  function multiply(a, b) {
    const result = new Array(16);
    for (let column = 0; column < 4; column++) {
      for (let row = 0; row < 4; row++) {
        let value = 0;
        for (let i = 0; i < 4; i++) {
          value += a[i * 4 + row] * b[column * 4 + i];
        }
        result[column * 4 + row] = value;
      }
    }
    return result;
  }

  function translation(x, y, z) {
    const result = identity();
    result[12] = x;
    result[13] = y;
    result[14] = z;
    return result;
  }

  function scaling(x, y, z) {
    return [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1];
  }

  function perspective(fieldOfView, aspect, near, far) {
    const f = 1 / Math.tan(fieldOfView / 2);
    const range = 1 / (near - far);
    return [
      f / aspect, 0, 0, 0,
      0, f, 0, 0,
      0, 0, (near + far) * range, -1,
      0, 0, near * far * 2 * range, 0
    ];
  }

  function normalize(vector) {
    const length = Math.hypot(vector[0], vector[1], vector[2]) || 1;
    return [vector[0] / length, vector[1] / length, vector[2] / length];
  }

  function cross(a, b) {
    return [
      a[1] * b[2] - a[2] * b[1],
      a[2] * b[0] - a[0] * b[2],
      a[0] * b[1] - a[1] * b[0]
    ];
  }

  function dot(a, b) {
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  }

  function lookAt(eye, center, up) {
    const z = normalize([eye[0] - center[0], eye[1] - center[1], eye[2] - center[2]]);
    const x = normalize(cross(up, z));
    const y = cross(z, x);
    return [
      x[0], y[0], z[0], 0,
      x[1], y[1], z[1], 0,
      x[2], y[2], z[2], 0,
      -dot(x, eye), -dot(y, eye), -dot(z, eye), 1
    ];
  }

  function quaternionFromY(direction) {
    const d = normalize(direction);
    let qx = d[2];
    let qy = 0;
    let qz = -d[0];
    let qw = 1 + d[1];
    if (qw < 0.0001) {
      qx = 1;
      qy = 0;
      qz = 0;
      qw = 0;
    }
    const length = Math.hypot(qx, qy, qz, qw) || 1;
    qx /= length;
    qy /= length;
    qz /= length;
    qw /= length;
    const xx = qx * qx;
    const yy = qy * qy;
    const zz = qz * qz;
    const xy = qx * qy;
    const xz = qx * qz;
    const yz = qy * qz;
    const wx = qw * qx;
    const wy = qw * qy;
    const wz = qw * qz;
    return [
      1 - 2 * (yy + zz), 2 * (xy + wz), 2 * (xz - wy), 0,
      2 * (xy - wz), 1 - 2 * (xx + zz), 2 * (yz + wx), 0,
      2 * (xz + wy), 2 * (yz - wx), 1 - 2 * (xx + yy), 0,
      0, 0, 0, 1
    ];
  }

  function uploadMesh(mesh) {
    const position = gl.getAttribLocation(program, "aPosition");
    gl.bindBuffer(gl.ARRAY_BUFFER, mesh.positionBuffer);
    gl.enableVertexAttribArray(position);
    gl.vertexAttribPointer(position, 3, gl.FLOAT, false, 0, 0);

    const normal = gl.getAttribLocation(program, "aNormal");
    gl.bindBuffer(gl.ARRAY_BUFFER, mesh.normalBuffer);
    gl.enableVertexAttribArray(normal);
    gl.vertexAttribPointer(normal, 3, gl.FLOAT, false, 0, 0);
  }

  function draw(mesh, model, color) {
    const worldModel = multiply(currentWorldMatrix, model);
    const matrix = multiply(projection, multiply(view, worldModel));
    uploadMesh(mesh);
    gl.uniformMatrix4fv(matrixLocation, false, new Float32Array(matrix));
    gl.uniform3fv(colorLocation, new Float32Array(color));
    gl.drawArrays(gl.TRIANGLES, 0, mesh.count);
  }

  function drawSphere(x, y, z, sx, sy, sz, color) {
    draw(sphere, multiply(translation(x, y, z), scaling(sx, sy, sz)), color);
  }

  function drawCylinderBetween(start, end, radius, color) {
    const delta = [end[0] - start[0], end[1] - start[1], end[2] - start[2]];
    const length = Math.hypot(delta[0], delta[1], delta[2]);
    if (length < 0.001) {
      return;
    }
    const midpoint = [
      (start[0] + end[0]) * 0.5,
      (start[1] + end[1]) * 0.5,
      (start[2] + end[2]) * 0.5
    ];
    const model = multiply(
      translation(midpoint[0], midpoint[1], midpoint[2]),
      multiply(quaternionFromY(delta), scaling(radius, length, radius)));
    draw(cylinder, model, color);
  }

  function resize() {
    const bounds = canvas.getBoundingClientRect();
    const ratio = Math.min(window.devicePixelRatio || 1, 2);
    const width = Math.max(1, Math.round(bounds.width * ratio));
    const height = Math.max(1, Math.round(bounds.height * ratio));
    if (canvas.width !== width || canvas.height !== height) {
      canvas.width = width;
      canvas.height = height;
      gl.viewport(0, 0, width, height);
      projection = perspective(Math.PI / 3.6, width / height, 0.1, 80);
    }
  }

  function initialize() {
    canvas = document.getElementById("game-canvas");
    scoreElement = document.getElementById("game-score");
    statusElement = document.getElementById("game-status");
    gl = canvas.getContext("webgl", { antialias: true, alpha: true });
    if (!gl) {
      return false;
    }

    program = createProgram();
    if (!program) {
      return false;
    }
    gl.useProgram(program);
    matrixLocation = gl.getUniformLocation(program, "uMatrix");
    colorLocation = gl.getUniformLocation(program, "uColor");
    sphere = createSphere(16, 24);
    cylinder = createCylinder(18);
    cube = createCube();
    ring = createRing(40);
    gl.enable(gl.DEPTH_TEST);
    gl.clearColor(0.055, 0.075, 0.055, 1);
    view = lookAt([0, 4.1, 10.5], [0, 1.6, -1], [0, 1, 0]);
    currentWorldMatrix = identity();
    window.addEventListener("resize", resize);
    resize();
    return true;
  }

  function updateHud() {
    const state = gameState;
    if (scoreElement.textContent !== String(state.score)) {
      scoreElement.textContent = String(state.score);
    }
    const arScoreElement = document.getElementById("ar-score");
    if (arScoreElement.textContent !== String(state.score)) {
      arScoreElement.textContent = String(state.score);
    }
    const ammoElement = document.getElementById("game-ammo");
    if (ammoElement.textContent !== String(state.ammo)) {
      ammoElement.textContent = String(state.ammo);
    }
    const arAmmoElement = document.getElementById("ar-ammo");
    if (arAmmoElement.textContent !== String(state.ammo)) {
      arAmmoElement.textContent = String(state.ammo);
    }
    const roundElement = document.getElementById("game-round");
    roundElement.textContent = state.won ? "VICTORY" : state.gameOver ? "GAME OVER" : "IN PLAY";
    if (statusElement.textContent !== state.status) {
      statusElement.textContent = state.status;
    }
    const arGameStatus = document.getElementById("ar-game-status");
    if (arGameStatus.textContent !== state.status) {
      arGameStatus.textContent = state.status;
    }
  }

  function renderScene(worldMatrix, clearAlpha) {
    currentWorldMatrix = worldMatrix;
    gl.clearColor(0, 0, 0, clearAlpha);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);

    draw(cube, multiply(translation(0, -0.14, -1), scaling(7, 0.25, 6)), [0.16, 0.2, 0.15]);

    const state = gameState;
    const restPouch = [0, 1.45, 1.38];
    const pouch = state.aiming ? [state.x, state.y, state.z] : restPouch;
    const forkLeft = [-0.27, 1.96, 1.3];
    const forkRight = [0.27, 1.96, 1.3];
    drawCylinderBetween([0, 0.16, 1.3], [0, 1.35, 1.3], 0.12, [0.48, 0.29, 0.15]);
    drawCylinderBetween([-0.27, 1.15, 1.3], forkLeft, 0.075, [0.66, 0.42, 0.22]);
    drawCylinderBetween([0.27, 1.15, 1.3], forkRight, 0.075, [0.66, 0.42, 0.22]);
    drawCylinderBetween(forkLeft, pouch, 0.025, [0.75, 0.84, 0.56]);
    drawCylinderBetween(forkRight, pouch, 0.025, [0.75, 0.84, 0.56]);
    drawSphere(pouch[0], pouch[1], pouch[2], 0.2, 0.15, 0.16, [0.25, 0.28, 0.2]);

    state.targets.forEach((target, index) => {
      if ((state.destroyedMask & (1 << index)) !== 0) {
        return;
      }
      const targetX = target[0];
      const targetY = target[1];
      const targetZ = target[2];
      drawCylinderBetween(
        [targetX, 0.02, targetZ],
        [targetX, targetY - 0.72, targetZ],
        0.055,
        [0.38, 0.4, 0.34]);
      drawSphere(targetX, targetY, targetZ, 0.83, 0.86, 0.22, targets[index].color);
      drawSphere(targetX, targetY, targetZ + 0.12, 0.55, 0.58, 0.15, [0.96, 0.95, 0.86]);
      drawSphere(targetX, targetY, targetZ + 0.22, 0.28, 0.3, 0.09, targets[index].color);
    });

    if (state.visible) {
      drawSphere(state.x, state.y, state.z, 0.17, 0.17, 0.17, [0.82, 0.96, 0.38]);
    }
    updateHud();
  }

  function render3D() {
    if (mode !== "3d") return;
    resize();
    projection = perspective(Math.PI / 3.6, canvas.width / canvas.height, 0.1, 80);
    view = lookAt([0, 4.1, 10.5], [0, 1.6, -1], [0, 1, 0]);
    renderScene(identity(), 1);
  }

  function renderXR(frame, referenceSpace, layer, worldMatrix, reticleMatrix) {
    const pose = frame.getViewerPose(referenceSpace);
    if (!pose) return;
    updateHud();
    gl.bindFramebuffer(gl.FRAMEBUFFER, layer.framebuffer);
    gl.enable(gl.SCISSOR_TEST);
    pose.views.forEach(xrView => {
      const viewport = layer.getViewport(xrView);
      gl.viewport(viewport.x, viewport.y, viewport.width, viewport.height);
      gl.scissor(viewport.x, viewport.y, viewport.width, viewport.height);
      projection = Array.from(xrView.projectionMatrix);
      view = Array.from(xrView.transform.inverse.matrix);
      if (worldMatrix) {
        renderScene(worldMatrix, 0);
      } else {
        gl.clearColor(0, 0, 0, 0);
        gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      }
      if (reticleMatrix) {
        currentWorldMatrix = reticleMatrix;
        draw(ring, scaling(0.14, 1, 0.14), [0.72, 1, 0.32]);
      }
    });
    gl.disable(gl.SCISSOR_TEST);
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  }

  async function prepareXR(session) {
    if (typeof gl.makeXRCompatible !== "function") {
      throw new Error("This WebGL context cannot be used with WebXR.");
    }
    await gl.makeXRCompatible();
    const layer = new XRWebGLLayer(session, gl, { alpha: true, depth: true, antialias: true });
    session.updateRenderState({ baseLayer: layer });
  }

  function setGameState(x, y, z, visible, aiming, destroyedMask, score, status,
    ammo, won, gameOver, targetPos0, targetPos1, targetPos2) {
    gameState = {
      x, y, z, visible, aiming, destroyedMask, score, status, ammo, won, gameOver,
      targets: [targetPos0, targetPos1, targetPos2]
    };
  }

  function showMenu() {
    mode = "menu";
    document.getElementById("mode-menu").hidden = false;
    document.getElementById("game-stage").hidden = true;
    document.getElementById("ar-overlay").hidden = true;
  }

  function enter3D() {
    mode = "3d";
    document.getElementById("mode-menu").hidden = true;
    document.getElementById("game-stage").hidden = false;
    document.getElementById("game-stage").dataset.mode = "3d";
    document.getElementById("ar-overlay").hidden = true;
    document.getElementById("back-to-menu").hidden = false;
    document.getElementById("exit-ar").hidden = true;
    document.getElementById("reset-ar-placement").hidden = true;
    document.getElementById("game-instructions").textContent =
      "Drag from the slingshot to aim, then release to fire. Clear all three targets before your six shots run out.";
  }

  function enterAR() {
    mode = "ar";
    document.getElementById("mode-menu").hidden = true;
    document.getElementById("game-stage").hidden = false;
    document.getElementById("game-stage").dataset.mode = "ar";
    document.getElementById("ar-overlay").hidden = false;
    document.getElementById("ar-overlay").style.visibility = "";
    document.getElementById("ar-overlay").style.pointerEvents = "auto";
    document.getElementById("back-to-menu").hidden = false;
    document.getElementById("exit-ar").hidden = false;
    document.getElementById("reset-ar-placement").hidden = false;
    document.getElementById("game-instructions").textContent =
      "Scan for a horizontal surface, tap the reticle to place the game, then drag and release to shoot.";
  }

  window.SlingStrikeRenderer = {
    initialize,
    setGameState,
    render3D,
    renderXR,
    prepareXR,
    showMenu,
    enter3D,
    enterAR,
    is3DActive: () => mode === "3d"
  };
})();

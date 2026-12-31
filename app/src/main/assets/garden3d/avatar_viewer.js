import * as THREE from 'three';
import { OrbitControls } from './lib/OrbitControls.js';
import { createAvatarController } from './avatar3d.js';
import { createSceneryController } from './avatar_scenery.js';

const container = document.getElementById('canvas-container');
const hintEl = document.getElementById('hint');

let renderer = null;
let scene = null;
let camera = null;
let controls = null;
let avatar = null;
let scenery = null;
let rafId = null;
let disposed = false;
let externallyPaused = false;
let lastFrameMs = 0;
let pendingState = null;

function reportWebGLError(reason) {
  stopLoop();
  if (typeof window.__notifyAvatarError === 'function') {
    window.__notifyAvatarError(reason);
    return;
  }
  try {
    window.AndroidAvatar?.onWebGLError?.(String(reason || 'webgl_error'));
  } catch (_) {}
}

function stopLoop() {
  if (rafId !== null) {
    cancelAnimationFrame(rafId);
    rafId = null;
  }
}

function startLoop() {
  if (disposed || externallyPaused || document.hidden || rafId !== null || !renderer) return;
  lastFrameMs = performance.now();
  rafId = requestAnimationFrame(tick);
}

function tick(nowMs) {
  rafId = null;
  if (disposed || externallyPaused || document.hidden || !renderer) return;

  const dt = Math.min((nowMs - lastFrameMs) / 1000, 0.1);
  lastFrameMs = nowMs;

  avatar?.update(dt);
  scenery?.update(dt);
  controls?.update();
  renderer.render(scene, camera);

  rafId = requestAnimationFrame(tick);
}

function handleResize() {
  if (disposed || !renderer || !camera || !container) return;
  const w = Math.max(container.clientWidth, 1);
  const h = Math.max(container.clientHeight, 1);
  camera.aspect = w / h;
  camera.updateProjectionMatrix();
  renderer.setSize(w, h, false);
}

function handleVisibilityChange() {
  if (document.hidden) {
    stopLoop();
  } else {
    startLoop();
  }
}

function setAvatarPaused(paused) {
  externallyPaused = Boolean(paused);
  if (externallyPaused) {
    stopLoop();
  } else {
    startLoop();
  }
}

function handleContextLost(event) {
  event.preventDefault();
  reportWebGLError('webglcontextlost');
}

function applyAvatarJson(jsonOrObj) {
  try {
    const parsed = typeof jsonOrObj === 'string' ? JSON.parse(jsonOrObj) : jsonOrObj;
    if (!avatar) {
      pendingState = parsed;
      return;
    }
    avatar.applyState(parsed);
    scenery?.applyState(parsed?.scene);
  } catch (err) {
    console.warn('Avatar state parse warning:', err);
  }
}

function readInitialBridgeState() {
  try {
    if (window.AndroidAvatar && typeof window.AndroidAvatar.getInitialAvatarState === 'function') {
      const raw = window.AndroidAvatar.getInitialAvatarState();
      if (typeof raw === 'string' && raw.length > 0) {
        return JSON.parse(raw);
      }
    }
  } catch (err) {
    console.warn('Initial avatar state read warning:', err);
  }
  return null;
}

function disposeAvatarScene() {
  if (disposed) return;
  disposed = true;
  stopLoop();

  window.removeEventListener('resize', handleResize);
  window.removeEventListener('pagehide', disposeAvatarScene);
  document.removeEventListener('visibilitychange', handleVisibilityChange);

  if (renderer?.domElement) {
    renderer.domElement.removeEventListener('webglcontextlost', handleContextLost);
  }

  avatar?.dispose();
  avatar = null;

  scenery?.dispose();
  scenery = null;

  controls?.dispose();
  controls = null;

  if (renderer) {
    renderer.dispose();
    renderer.domElement?.remove();
    renderer = null;
  }
  scene = null;
  camera = null;
}

window.updateAvatarState = applyAvatarJson;
window.setAvatarPaused = setAvatarPaused;
window.disposeAvatarScene = disposeAvatarScene;

function init() {
  if (!container) {
    reportWebGLError('missing_container');
    return;
  }

  try {
    const width = Math.max(container.clientWidth, 1);
    const height = Math.max(container.clientHeight, 1);

    renderer = new THREE.WebGLRenderer({
      antialias: true,
      alpha: true,
      powerPreference: 'default',
    });
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.setSize(width, height, false);
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.domElement.addEventListener('webglcontextlost', handleContextLost, false);
    container.appendChild(renderer.domElement);

    scene = new THREE.Scene();

    // Panoramic heroic 3/4 camera framing both hero headroom and 360° Middle-earth horizon
    camera = new THREE.PerspectiveCamera(32, width / height, 0.1, 120);
    camera.position.set(0.82, 1.76, 4.44);

    // Dynamic atmospheric 3-point lighting tuned per Middle-earth backdrop preset
    const hemiLight = new THREE.HemisphereLight(0xfff2e6, 0x7b8c6e, 1.16);
    scene.add(hemiLight);

    const keyLight = new THREE.DirectionalLight(0xfff3db, 1.50);
    keyLight.position.set(2.4, 4.8, 3.2);
    keyLight.castShadow = true;
    keyLight.shadow.mapSize.set(512, 512);
    keyLight.shadow.camera.near = 0.5;
    keyLight.shadow.camera.far = 14;
    keyLight.shadow.camera.left = -2.2;
    keyLight.shadow.camera.right = 2.2;
    keyLight.shadow.camera.top = 2.6;
    keyLight.shadow.camera.bottom = -1.6;
    keyLight.shadow.bias = -0.0015;
    keyLight.shadow.radius = 4;
    scene.add(keyLight);

    const fillLight = new THREE.DirectionalLight(0xcfe2fa, 0.56);
    fillLight.position.set(-2.8, 2.4, 1.8);
    scene.add(fillLight);

    const rimLight = new THREE.DirectionalLight(0xffcf99, 0.55);
    rimLight.position.set(-1.6, 3.2, -2.8);
    scene.add(rimLight);

    const initialState = pendingState || readInitialBridgeState() || undefined;
    pendingState = null;

    scenery = createSceneryController(
      THREE,
      scene,
      { hemiLight, keyLight, fillLight, rimLight },
      initialState?.scene,
    );

    avatar = createAvatarController(THREE, null, initialState);
    avatar.group.position.set(0, 0, 0);
    scene.add(avatar.group);

    controls = new OrbitControls(camera, renderer.domElement);
    controls.target.set(0, 0.92, 0);
    controls.enableDamping = true;
    controls.dampingFactor = 0.08;
    controls.enablePan = false;
    controls.enableZoom = false;
    controls.minPolarAngle = Math.PI * 0.28;
    controls.maxPolarAngle = Math.PI * 0.50;
    controls.rotateSpeed = 0.85;
    controls.update();

    controls.addEventListener('start', () => {
      if (hintEl) hintEl.style.opacity = '0';
    });

    window.addEventListener('resize', handleResize);
    window.addEventListener('pagehide', disposeAvatarScene);
    document.addEventListener('visibilitychange', handleVisibilityChange);

    renderer.render(scene, camera);
    window.AndroidAvatar?.onSceneReady?.();
    startLoop();
  } catch (err) {
    reportWebGLError(`init_failed: ${err && err.message ? err.message : err}`);
  }
}

init();

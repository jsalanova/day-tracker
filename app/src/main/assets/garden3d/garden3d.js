import * as THREE from 'three';
import { OrbitControls } from './lib/OrbitControls.js';
import { GLTFLoader } from './lib/GLTFLoader.js';
import { createAvatarController } from './avatar3d.js';
import {
  PROMENADE_NODES,
  SOCIAL_COOLDOWN_SEC,
  nearestPromenadeNode,
  pickScenicNode,
  planPathToPoint,
  planPromenadePath,
  shouldTriggerSocialGreeting,
  stepAgentMotion,
} from './garden_nav.js';
import {
  createGhibliToonRamp,
  addGhibliOutline,
  createWatercolorPaperDataUrl,
  createContactShadowTexture,
  createSunbeamTexture,
  createGhibliLeafClusterTexture,
  createBambooLeafFanTexture,
  createCeramicPotTexture,
  createIslandTextures,
  createStoneTextures,
  createWoodTextures,
  createBarkTextures,
  createCliffTextures,
  createBambooTexture,
  createKoiTexture,
  createButterflyWingTexture,
  createLilyPadTexture,
  createGrassCloverTuftTexture,
} from './textures.js';

// Subtle cold-press Japanese watercolor paper grain overlay across the 3D scene
const paperGrainEl = document.getElementById('paper-grain');
if (paperGrainEl) {
  paperGrainEl.style.backgroundImage = `url(${createWatercolorPaperDataUrl()})`;
}

// ── Scene State & Bridge ───────────────────────────────────────────────────────
const container = document.getElementById('canvas-container');
const toastEl = document.getElementById('toast');
const hintEl = document.getElementById('hint');
let toastTimer = null;

function showToast(msg) {
  if (!msg) return;
  toastEl.textContent = msg;
  toastEl.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove('show'), 2400);
}

const state = {
  season: 'SPRING',        // SPRING, SUMMER, AUTUMN, WINTER
  backdrop: 'AUTO',        // AUTO, DAWN, SUNSET, NIGHT
  structure: 'NONE',       // NONE, TORII_GATE, TEA_HOUSE, BAMBOO_FOUNTAIN
  companionName: 'Kitsune',
  showHero: true,
  heroName: 'Aventurero',
  heroAvatar: null,
  showKitsune: true,
  showDucklings: false,
  showCat: false,
  showFrog: true,
  showCairn: false,
  showButterflies: true,
  showFloatingLantern: false,
  allDoneToday: false,
  zenRain: false,
  koiCount: 4,
  lotusCount: 2,
  selectedHabitId: -1,
  dailyGiftAvailable: false,
  dailyEvent: 'GOLDEN_DEW',
  habits: [],
};

// ── Renderer, Camera, Controls ─────────────────────────────────────────────────
const initW = container.clientWidth || window.innerWidth || 360;
const initH = container.clientHeight || window.innerHeight || 360;
const renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance', alpha: false });
renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
renderer.setSize(initW, initH, false);
renderer.shadowMap.enabled = true;
renderer.shadowMap.type = THREE.PCFSoftShadowMap;
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.02;
renderer.outputColorSpace = THREE.SRGBColorSpace;
container.appendChild(renderer.domElement);

const scene = new THREE.Scene();
scene.fog = new THREE.FogExp2(0xdcf0ec, 0.015);

const camera = new THREE.PerspectiveCamera(40, initW / Math.max(1, initH), 0.2, 120);
// Cozy storybook Ghibli diorama angle: reveals cerulean sky, towering clouds, hills, bridge & Fox in profile!
camera.position.set(0.25, 4.75, 10.65);

const controls = new OrbitControls(camera, renderer.domElement);
controls.enableDamping = true;
controls.dampingFactor = 0.075;
controls.target.set(0.0, 0.90, -0.35);
controls.minDistance = 5.4;
controls.maxDistance = 17.5;
controls.minPolarAngle = 0.28;
controls.maxPolarAngle = Math.PI * 0.44;
controls.enablePan = false;
controls.rotateSpeed = 0.72;
controls.addEventListener('start', () => {
  if (hintEl) hintEl.style.opacity = '0';
});
setTimeout(() => {
  if (hintEl) hintEl.style.opacity = '0';
}, 5500);

// ── Sky Dome Shader (Dynamic Day / Dawn / Sunset / Night) ──────────────────────
const skyUniforms = {
  uTopColor: { value: new THREE.Color(0x52a4da) },
  uMidColor: { value: new THREE.Color(0xbce6ea) },
  uBotColor: { value: new THREE.Color(0xf3f7e8) },
  uSunDir: { value: new THREE.Vector3(0.55, 0.55, -0.62).normalize() },
  uSunColor: { value: new THREE.Color(0xfffbe2) },
  uMtnFar: { value: new THREE.Color(0x7caac2) },
  uMtnMid: { value: new THREE.Color(0x5c9484) },
  uMtnNear: { value: new THREE.Color(0x477d5c) },
  uNightMix: { value: 0.0 },
  uTime: { value: 0.0 },
};

const skyMat = new THREE.ShaderMaterial({
  side: THREE.BackSide,
  depthWrite: false,
  uniforms: skyUniforms,
  vertexShader: `
    varying vec3 vDir;
    void main() {
      vec4 wp = modelMatrix * vec4(position, 1.0);
      vDir = normalize(position);
      gl_Position = projectionMatrix * viewMatrix * wp;
    }
  `,
  fragmentShader: `
    uniform vec3 uTopColor;
    uniform vec3 uMidColor;
    uniform vec3 uBotColor;
    uniform vec3 uSunDir;
    uniform vec3 uSunColor;
    uniform vec3 uMtnFar;
    uniform vec3 uMtnMid;
    uniform vec3 uMtnNear;
    uniform float uNightMix;
    uniform float uTime;
    varying vec3 vDir;
    float hash(vec3 p) {
      p = fract(p * 0.3183099 + 0.1);
      p *= 17.0;
      return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
    }
    void main() {
      float h = clamp(vDir.y, -0.25, 1.0);
      vec3 col = mix(uBotColor, uMidColor, smoothstep(-0.14, 0.06, h));
      col = mix(col, uTopColor, smoothstep(0.04, 0.34, h));
      // 3-layer misty Studio Ghibli Japanese mountain valley + wooded treeline silhouettes!
      float az = atan(vDir.z, vDir.x);
      float mtn1 = 0.105 + 0.052 * sin(az * 3.0 + 0.8) + 0.024 * sin(az * 7.0 - 1.2) + 0.012 * cos(az * 13.0);
      float mtn2 = 0.058 + 0.036 * sin(az * 4.0 + 2.4) + 0.018 * cos(az * 9.0 + 0.4);
      // Fine organic cedar/pine treeline bumps along the nearest forested hill!
      float trees = 0.008 * abs(sin(az * 42.0)) + 0.005 * sin(az * 73.0 + 1.1);
      float mtn3 = 0.016 + 0.022 * sin(az * 5.0 - 0.7) + 0.012 * cos(az * 11.0 + 1.6) + trees;

      float mask1 = smoothstep(mtn1 + 0.014, mtn1 - 0.006, vDir.y) * smoothstep(-0.22, 0.01, vDir.y);
      float mask2 = smoothstep(mtn2 + 0.010, mtn2 - 0.005, vDir.y) * smoothstep(-0.22, 0.00, vDir.y);
      float mask3 = smoothstep(mtn3 + 0.006, mtn3 - 0.003, vDir.y) * smoothstep(-0.22, -0.02, vDir.y);
      // Soft atmospheric mist near valley floor
      vec3 c1 = mix(uMtnFar, uMidColor, smoothstep(0.08, -0.02, vDir.y) * 0.48);
      vec3 c2 = mix(uMtnMid, uBotColor, smoothstep(0.04, -0.05, vDir.y) * 0.35);
      vec3 c3 = mix(uMtnNear, uBotColor, smoothstep(0.01, -0.08, vDir.y) * 0.25);
      col = mix(col, c1, mask1 * 0.72);
      col = mix(col, c2, mask2 * 0.76);
      col = mix(col, c3, mask3 * 0.80);

      // Soft sun / full moon halo
      float sunDot = max(dot(normalize(vDir), normalize(uSunDir)), 0.0);
      col += uSunColor * pow(sunDot, 9.0) * 0.30;
      col += uSunColor * smoothstep(0.992, 0.997, sunDot) * 0.95;
      // Twinkling stars at night
      if (uNightMix > 0.05 && vDir.y > 0.08) {
        vec3 cell = floor(vDir * 85.0);
        float s = hash(cell);
        if (s > 0.987) {
          float tw = 0.55 + 0.45 * sin(uTime * 2.4 + s * 60.0);
          col += vec3(0.95, 0.97, 1.0) * tw * uNightMix * smoothstep(0.08, 0.32, vDir.y);
        }
      }
      gl_FragColor = vec4(col, 1.0);
    }
  `,
});
const skyDome = new THREE.Mesh(new THREE.SphereGeometry(58, 28, 18), skyMat);
scene.add(skyDome);

// ── Luminous Ghibli Watercolor Lighting (soft warm sun + airy sky fill!) ──────
const hemiLight = new THREE.HemisphereLight(0xf0fbff, 0x82ad6a, 1.18);
scene.add(hemiLight);

const sunLight = new THREE.DirectionalLight(0xfff8e8, 1.15);
sunLight.position.set(8, 12, 6);
sunLight.castShadow = true;
sunLight.shadow.mapSize.set(1024, 1024);
sunLight.shadow.camera.near = 2;
sunLight.shadow.camera.far = 32;
sunLight.shadow.camera.left = -9;
sunLight.shadow.camera.right = 9;
sunLight.shadow.camera.top = 9;
sunLight.shadow.camera.bottom = -9;
sunLight.shadow.bias = -0.0008;
scene.add(sunLight);

const fillLight = new THREE.DirectionalLight(0xc2eaf5, 0.52);
fillLight.position.set(-7, 5, -6);
scene.add(fillLight);

// Soft warm sky-bounce from beneath the floating island so cliff strata stay luminous
const underBounceLight = new THREE.DirectionalLight(0xfff0d4, 0.56);
underBounceLight.position.set(4, -8, 5);
scene.add(underBounceLight);

// ── Ghibli Cel-Shaded Watercolor Materials & Warm-Sepia Hand-Inked Outlines ────
const ghibliRamp = createGhibliToonRamp();

function matToon(color = 0xffffff, extra = {}) {
  return new THREE.MeshToonMaterial({ color, gradientMap: ghibliRamp, ...extra });
}

function matFlat(color) {
  return matToon(color);
}

const stoneMossTex = createStoneTextures(101, true);
const stoneDryTex = createStoneTextures(205, false);
const woodTex = createWoodTextures('#b3865c', '#744e30', false);
const lacquerTex = createWoodTextures('#cf5042', '#94281e', true);
const barkTex = createBarkTextures();
const cliffTex = createCliffTextures();
const bambooTex = createBambooTexture();
const bambooFanTex = createBambooLeafFanTexture();
const ceramicPotTex = createCeramicPotTexture();
const contactShadowTex = createContactShadowTexture();
const lilyPadTex = createLilyPadTexture();
const grassTuftTex = createGrassCloverTuftTexture();
const butterflyTex = {
  MONARCH: createButterflyWingTexture('MONARCH'),
  YELLOW: createButterflyWingTexture('YELLOW'),
  MORPHO: createButterflyWingTexture('MORPHO'),
};
const koiTexList = [0, 1, 2, 3].map((v) => createKoiTexture(v));
const islandTexCache = {};
const leafCardTexCache = {};

function getLeafCardTex(kind) {
  if (!leafCardTexCache[kind]) leafCardTexCache[kind] = createGhibliLeafClusterTexture(kind);
  return leafCardTexCache[kind];
}

// Custom Tapered Organic Tree Trunk & Branch Builder (flares at roots, tapers at tips!)
function buildTaperedBranch(curve, rStart, rEnd, tubularSegs = 14, radialSegs = 9, mat = null) {
  const frames = curve.computeFrenetFrames(tubularSegs, false);
  const positions = [];
  const uvs = [];
  const indices = [];
  const v = new THREE.Vector3();

  for (let i = 0; i <= tubularSegs; i++) {
    const t = i / tubularSegs;
    const p = curve.getPointAt(t);
    // Natural flared root collar near t=0, smooth taper toward branch tip
    const rootFlare = t < 0.22 ? Math.pow(1.0 - t / 0.22, 2.0) * rStart * 0.48 : 0;
    const r = THREE.MathUtils.lerp(rStart, rEnd, Math.pow(t, 0.85)) + rootFlare;
    const N = frames.normals[i];
    const B = frames.binormals[i];
    for (let j = 0; j <= radialSegs; j++) {
      const ang = (j / radialSegs) * Math.PI * 2;
      const sinA = Math.sin(ang);
      const cosA = -Math.cos(ang);
      // Slight organic root fluting at the base
      const flute = t < 0.25 ? 1.0 + Math.sin(ang * 4.0) * 0.16 * (1.0 - t / 0.25) : 1.0;
      v.copy(p)
        .addScaledVector(N, cosA * r * flute)
        .addScaledVector(B, sinA * r * flute);
      positions.push(v.x, v.y, v.z);
      uvs.push(j / radialSegs, t * 2.5);
    }
  }
  const stride = radialSegs + 1;
  for (let i = 0; i < tubularSegs; i++) {
    for (let j = 0; j < radialSegs; j++) {
      const a = i * stride + j;
      const b = (i + 1) * stride + j;
      const c = (i + 1) * stride + (j + 1);
      const d = i * stride + (j + 1);
      indices.push(a, b, d, b, c, d);
    }
  }
  const geo = new THREE.BufferGeometry();
  geo.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geo.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geo.setIndex(indices);
  geo.computeVertexNormals();
  const m = new THREE.Mesh(geo, mat);
  m.castShadow = true;
  m.receiveShadow = true;
  return m;
}

// Soft Ground-Contact Watercolor AO Disc (grounds rocks, trees, shrubs & planters into grass!)
const contactShadowGeo = new THREE.PlaneGeometry(1, 1);
contactShadowGeo.rotateX(-Math.PI / 2);
const contactShadowMat = new THREE.MeshBasicMaterial({
  map: contactShadowTex,
  transparent: true,
  depthWrite: false,
  opacity: 0.82,
});
function addContactShadow(parent, x, z, rx, rz = rx, opacityScale = 1.0) {
  const m = new THREE.Mesh(
    contactShadowGeo,
    opacityScale === 1.0 ? contactShadowMat : contactShadowMat.clone()
  );
  if (opacityScale !== 1.0) m.material.opacity = 0.82 * opacityScale;
  m.scale.set(rx * 2.2, 1, rz * 2.2);
  m.position.set(x, terrainHeight(x, z) + 0.022, z);
  parent.add(m);
  return m;
}

// Real Ghibli 3D Foliage Builder: Pure Multi-Layer Soft-Billboard Leaf Clusters!
// Inner deep-shaded cards + outer sunlit cards = lush fluffy volume with ZERO solid spheres & ZERO edge-on lines!
const billboardFoliage = [];
const foliageShadeMats = [];
function buildGhibliCanopyCluster(cx, cy, cz, radius, leafMat, cardCount = 13, seed = 1, shadeTintHex = null) {
  const g = new THREE.Group();
  g.position.set(cx, cy, cz);

  // Inner shaded foliage cards (deep cool watercolor shadow volume, zero solid balls!)
  if (shadeTintHex !== null) {
    const shadeMat = matToon(shadeTintHex, {
      map: leafMat.map,
      alphaTest: 0.30,
      side: THREE.DoubleSide,
    });
    foliageShadeMats.push({ mat: shadeMat, sourceMat: leafMat, isSakura: shadeTintHex === 0xd4a6ba });
    const innerGeo = new THREE.PlaneGeometry(radius * 1.50, radius * 1.32);
    for (let i = 0; i < 5; i++) {
      const a = (i / 5) * Math.PI * 2 + seed;
      const card = new THREE.Mesh(innerGeo, shadeMat);
      card.position.set(Math.cos(a) * radius * 0.22, -radius * 0.14 + (i % 2) * radius * 0.10, Math.sin(a) * radius * 0.22);
      g.add(card);
      billboardFoliage.push({ mesh: card, roll: ((i % 3) - 1) * 0.22, phase: a });
    }
  }

  // Outer lush sunlit leaf-cluster cards
  const cardGeo = new THREE.PlaneGeometry(radius * 1.58, radius * 1.40);
  for (let i = 0; i < cardCount; i++) {
    const t = (i + 0.4) / cardCount;
    const phi = Math.acos(1 - 1.34 * t);
    const theta = i * 2.39996 + seed;
    const dist = radius * (0.28 + (i % 3) * 0.20);
    const card = new THREE.Mesh(cardGeo, leafMat);
    card.position.set(
      Math.sin(phi) * Math.cos(theta) * dist,
      Math.cos(phi) * dist * 0.58 + radius * 0.06,
      Math.sin(phi) * Math.sin(theta) * dist
    );
    g.add(card);
    billboardFoliage.push({ mesh: card, roll: ((i % 5) - 2) * 0.18, phase: theta });
  }
  return g;
}

// ── Pond Layout Math (Centered at (0, -0.35), semi-axes Rx=2.65, Rz=1.75) ──────
const POND_CX = 0.0;
const POND_CZ = -0.35;
const POND_RX = 2.68;
const POND_RZ = 1.78;
const ISLAND_RADIUS = 6.35;

function pondDistNorm(x, z) {
  const dx = (x - POND_CX) / POND_RX;
  const dz = (z - POND_CZ) / POND_RZ;
  return Math.sqrt(dx * dx + dz * dz);
}

function terrainHeight(x, z) {
  const r = Math.hypot(x, z);
  const pd = pondDistNorm(x, z);
  // Pond basin depression
  if (pd < 1.0) {
    const t = 1.0 - pd;
    return -0.58 * (t * t * (3 - 2 * t)) - 0.08;
  }
  // Gentle mossy hills around the rim + raised back meadow
  const shoreBlend = Math.min(1, (pd - 1.0) / 0.42);
  let h = 0.14 * shoreBlend;
  // Back hill slope behind the pond
  if (z < -1.8) h += Math.min(0.95, (-z - 1.8) * 0.24) * (1 - Math.max(0, (r - 4.8) / 2.0));
  // Subtle organic rolling undulation
  h += Math.sin(x * 0.65) * Math.cos(z * 0.65) * 0.08 * shoreBlend;
  // Smooth taper at island outer edge
  if (r > ISLAND_RADIUS - 0.8) {
    const edge = Math.min(1, (r - (ISLAND_RADIUS - 0.8)) / 0.9);
    h -= edge * 0.45;
  }
  return h;
}

// ── Sculpted Floating Japanese Sanctuary Island (UV-Mapped Hand-Painted Ghibli) ─
const worldGroup = new THREE.Group();
scene.add(worldGroup);

const grassMat = matToon(0xffffff);

function createIslandTopGeometry() {
  const rings = 30;
  const segs = 60;
  const positions = [];
  const uvs = [];
  const indices = [];

  positions.push(0, terrainHeight(0, 0), 0);
  uvs.push(0.5, 0.5);

  for (let ri = 1; ri <= rings; ri++) {
    const rFrac = ri / rings;
    const rad = rFrac * ISLAND_RADIUS;
    for (let si = 0; si < segs; si++) {
      const a = (si / segs) * Math.PI * 2;
      const x = Math.cos(a) * rad;
      const z = Math.sin(a) * rad;
      const y = terrainHeight(x, z);
      positions.push(x, y, z);
      uvs.push(x / (ISLAND_RADIUS * 2) + 0.5, z / (ISLAND_RADIUS * 2) + 0.5);
    }
  }
  // Center fan
  for (let si = 0; si < segs; si++) {
    const next = (si + 1) % segs;
    indices.push(0, 1 + next, 1 + si);
  }
  for (let ri = 1; ri < rings; ri++) {
    const rowA = 1 + (ri - 1) * segs;
    const rowB = 1 + ri * segs;
    for (let si = 0; si < segs; si++) {
      const next = (si + 1) % segs;
      indices.push(rowA + si, rowA + next, rowB + next);
      indices.push(rowA + si, rowB + next, rowB + si);
    }
  }
  const geo = new THREE.BufferGeometry();
  geo.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geo.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geo.setIndex(indices);
  geo.computeVertexNormals();
  return geo;
}

const islandTopGeo = createIslandTopGeometry();
const islandTop = new THREE.Mesh(islandTopGeo, grassMat);
islandTop.receiveShadow = true;
islandTop.name = 'ground';
worldGroup.add(islandTop);

let currentTerrainSeason = null;
function paintTerrainBySeason(season) {
  if (currentTerrainSeason === season && grassMat.map) return;
  currentTerrainSeason = season;
  if (!islandTexCache[season]) {
    islandTexCache[season] = createIslandTextures(season, ISLAND_RADIUS, {
      cx: POND_CX,
      cz: POND_CZ,
      rx: POND_RX,
      rz: POND_RZ,
    });
  }
  const tex = islandTexCache[season];
  grassMat.map = tex.map;
  grassMat.needsUpdate = true;
}

// Sculpted Watertight Floating Island Cliff Skirt + Watercolor Earth Base
let islandRimMat = null;
function buildIslandCliffSkirt() {
  const segs = 44;
  const g = new THREE.Group();
  const rimGeo = new THREE.CylinderGeometry(ISLAND_RADIUS * 0.996, ISLAND_RADIUS * 0.95, 0.52, segs, 1, false);
  const rimPos = rimGeo.attributes.position;
  for (let i = 0; i < rimPos.count; i++) {
    const x = rimPos.getX(i);
    const y = rimPos.getY(i);
    const z = rimPos.getZ(i);
    const r = Math.hypot(x, z);
    if (r > 0.1) {
      const topY = terrainHeight((x / r) * ISLAND_RADIUS, (z / r) * ISLAND_RADIUS);
      if (y > 0) rimPos.setY(i, topY - 0.015);
      else rimPos.setY(i, topY - 0.56);
    } else {
      rimPos.setY(i, y > 0 ? -0.45 : -0.95);
    }
  }
  rimGeo.computeVertexNormals();
  islandRimMat = matToon(0x8bb568, { map: stoneMossTex.map });
  g.add(new THREE.Mesh(rimGeo, islandRimMat));

  const cliffGeo = new THREE.CylinderGeometry(ISLAND_RADIUS * 0.945, ISLAND_RADIUS * 0.28, 2.35, 28, 4, false);
  const cPos = cliffGeo.attributes.position;
  for (let i = 0; i < cPos.count; i++) {
    const x = cPos.getX(i);
    const y = cPos.getY(i);
    const z = cPos.getZ(i);
    if (y < 0.9 && y > -1.05) {
      const wave = 1.0 + Math.sin(x * 1.15 + z * 0.95) * 0.075 + Math.cos(x * 0.7 - z * 1.3) * 0.045;
      cPos.setX(i, x * wave);
      cPos.setZ(i, z * wave);
    }
  }
  cliffGeo.computeVertexNormals();
  const cliffMesh = new THREE.Mesh(cliffGeo, matToon(0xffffff, { map: cliffTex.map }));
  cliffMesh.position.y = -1.78;
  g.add(cliffMesh);
  return g;
}
worldGroup.add(buildIslandCliffSkirt());

// Towering Fluffy Miyazaki Cumulus Clouds With Custom Pastel Watercolor Shader!
const cloudGroup = new THREE.Group();
scene.add(cloudGroup);
const cloudUniforms = {
  uSunDir: { value: new THREE.Vector3(0.55, 0.72, 0.42).normalize() },
  uTopCol: { value: new THREE.Color(0xfffef7) },
  uMidCol: { value: new THREE.Color(0xf6eee0) },
  uBotCol: { value: new THREE.Color(0xc2d5e4) },
};
const cloudMat = new THREE.ShaderMaterial({
  uniforms: cloudUniforms,
  vertexShader: `
    varying vec3 vNormalW;
    varying vec3 vViewPos;
    void main() {
      vec4 wp = modelMatrix * vec4(position, 1.0);
      vNormalW = normalize(mat3(modelMatrix) * normal);
      vec4 mv = viewMatrix * wp;
      vViewPos = -mv.xyz;
      gl_Position = projectionMatrix * mv;
    }
  `,
  fragmentShader: `
    uniform vec3 uSunDir;
    uniform vec3 uTopCol;
    uniform vec3 uMidCol;
    uniform vec3 uBotCol;
    varying vec3 vNormalW;
    varying vec3 vViewPos;
    void main() {
      vec3 n = normalize(vNormalW);
      float lit = dot(n, normalize(uSunDir)) * 0.5 + 0.5;
      float up = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
      vec3 col = mix(uBotCol, uMidCol, smoothstep(0.18, 0.62, up * 0.72 + lit * 0.28));
      col = mix(col, uTopCol, smoothstep(0.55, 0.88, lit * 0.65 + up * 0.35));
      gl_FragColor = vec4(col, 1.0);
    }
  `,
});
const cloudAnchors = [];
[
  [-12, 5.2, -19, 1.75], [8.5, 5.6, -18, 2.05], [17, 5.2, 5, 1.35],
  [-17, 5.4, 9, 1.35], [-1.5, 6.2, -23, 1.85],
].forEach(([cx, cy, cz, sc], idx) => {
  const cg = new THREE.Group();
  [
    [0, 0, 0, 1.65], [1.55, -0.25, 0.2, 1.25], [-1.45, -0.28, -0.1, 1.20],
    [0.52, 1.05, -0.12, 1.28], [-0.52, 0.72, 0.15, 1.08], [0.12, 1.82, -0.05, 0.92],
  ].forEach(([px, py, pz, r]) => {
    const puff = new THREE.Mesh(new THREE.SphereGeometry(r * sc, 12, 10), cloudMat);
    puff.scale.set(1.22, 0.88, 0.98);
    puff.position.set(px * sc, py * sc, pz * sc);
    cg.add(puff);
  });
  cg.position.set(cx, cy, cz);
  cloudGroup.add(cg);
  cloudAnchors.push({ mesh: cg, angle: Math.atan2(cz, cx), dist: Math.hypot(cx, cz), y: cy, speed: 0.014 + idx * 0.003 });
});

// Soft Slanting Golden Komorebi Sunbeams Through the Sakura Tree (feathered 4-edge gradient!)
const komorebiGroup = new THREE.Group();
const sunbeamMat = new THREE.MeshBasicMaterial({
  map: createSunbeamTexture(),
  color: 0xfff8dc,
  transparent: true,
  opacity: 0.22,
  blending: THREE.AdditiveBlending,
  depthWrite: false,
  side: THREE.DoubleSide,
});
[[-1.6, 2.5, -1.2, 1.55], [-0.15, 2.7, -0.6, 1.30], [1.25, 2.6, -1.0, 1.15]].forEach(([bx, by, bz, bw], idx) => {
  const beam = new THREE.Mesh(new THREE.PlaneGeometry(bw, 6.2), sunbeamMat);
  beam.position.set(bx, by, bz);
  beam.rotation.set(0.18, 0.35 + idx * 0.2, -0.34);
  komorebiGroup.add(beam);
});
worldGroup.add(komorebiGroup);

// Tiny Sunlit Ghibli Wildflowers Dotted on the Mossy Hills
const wildflowerColors = [0xfff3a8, 0xffc6d9, 0xffffff, 0xb8e6ff];
[
  [-3.8, 1.8], [-3.4, 2.2], [-4.2, -0.8], [3.6, 1.9], [4.1, 1.3],
  [2.8, -2.9], [-1.8, -3.5], [0.4, -3.8], [3.9, -0.4], [-4.0, 1.2],
].forEach(([fx, fz], i) => {
  const fl = new THREE.Mesh(new THREE.DodecahedronGeometry(0.075, 0), matFlat(wildflowerColors[i % wildflowerColors.length], 0.6));
  fl.position.set(fx, terrainHeight(fx, fz) + 0.06, fz);
  worldGroup.add(fl);
});

// ── Custom Animated GLSL Pond Water Shader (Fresnel Sky Reflection, Caustics, Interactive Ripples) ─
const waterUniforms = {
  uTime: { value: 0 },
  uDeepColor: { value: new THREE.Color(0x3f8f90) },
  uShallowColor: { value: new THREE.Color(0x7fc9bf) },
  uSkyReflect: { value: new THREE.Color(0xbce6ea) },
  uGlintColor: { value: new THREE.Color(0xfff9e6) },
  uMoonMix: { value: 0.0 },
  uRippleCenter: { value: new THREE.Vector2(0, 0) },
  uRippleAge: { value: 10.0 },
};

const waterGeo = new THREE.CircleGeometry(1.0, 56);
waterGeo.rotateX(-Math.PI / 2);
waterGeo.scale(POND_RX * 1.03, 1, POND_RZ * 1.03);

const waterMat = new THREE.ShaderMaterial({
  transparent: true,
  depthWrite: false,
  uniforms: waterUniforms,
  vertexShader: `
    uniform float uTime;
    varying vec2 vWorldXZ;
    varying vec2 vLocal;
    varying vec3 vWorldPos;
    void main() {
      vec3 p = position;
      p.y += sin(p.x * 2.2 + uTime * 1.7) * 0.014 + cos(p.z * 2.6 - uTime * 1.4) * 0.014;
      vec4 wp = modelMatrix * vec4(p, 1.0);
      vWorldXZ = wp.xz;
      vWorldPos = wp.xyz;
      vLocal = vec2(p.x / ${POND_RX.toFixed(2)}, p.z / ${POND_RZ.toFixed(2)});
      gl_Position = projectionMatrix * viewMatrix * wp;
    }
  `,
  fragmentShader: `
    uniform float uTime;
    uniform vec3 uDeepColor;
    uniform vec3 uShallowColor;
    uniform vec3 uSkyReflect;
    uniform vec3 uGlintColor;
    uniform float uMoonMix;
    uniform vec2 uRippleCenter;
    uniform float uRippleAge;
    varying vec2 vWorldXZ;
    varying vec2 vLocal;
    varying vec3 vWorldPos;

    void main() {
      float edge = length(vLocal);
      vec3 col = mix(uDeepColor, uShallowColor, smoothstep(0.16, 0.94, edge));
      // Painterly horizontal Ghibli watercolor ripple bands reflecting clouds & sky!
      float brushWave = sin(vWorldXZ.y * 14.0 + sin(vWorldXZ.x * 3.5 + uTime * 1.1) * 1.8 - uTime * 1.35);
      float skyRibbon = smoothstep(0.28, 0.85, brushWave * 0.5 + 0.5) * (1.0 - edge * 0.45);
      col = mix(col, uSkyReflect, skyRibbon * 0.34);
      // Soft reflected warm coral tint of the red Japanese bridge in the back-left water!
      float bridgeBand = exp(-pow((vWorldXZ.x + 0.85) * 0.82, 2.0)) * exp(-pow((vWorldXZ.y + 1.05) * 1.55, 2.0));
      float bridgeStripes = 0.5 + 0.5 * sin(vWorldXZ.y * 20.0 + sin(vWorldXZ.x * 5.0 + uTime * 1.8) * 1.4);
      col = mix(col, vec3(0.84, 0.38, 0.32), bridgeBand * bridgeStripes * 0.28);
      // Delicate sunlit watercolor caustics
      float c1 = sin(vWorldXZ.x * 3.6 + uTime * 1.1 + sin(vWorldXZ.y * 3.0 - uTime * 0.8));
      float c2 = cos(vWorldXZ.y * 4.4 - uTime * 1.3 + cos(vWorldXZ.x * 2.7 + uTime * 0.7));
      float caustic = smoothstep(0.58, 0.96, (c1 * c2 + 1.0) * 0.5);
      col = mix(col, uGlintColor, caustic * 0.26);
      // Soft shimmering full-moon reflection path dancing across the night pond!
      if (uMoonMix > 0.05) {
        float moonX = exp(-pow((vWorldXZ.x - 0.35) * 1.45, 2.0));
        float moonBars = smoothstep(0.32, 0.88, sin(vWorldXZ.y * 19.0 + sin(vWorldXZ.x * 5.0 + uTime * 1.7) * 1.5 - uTime * 1.9) * 0.5 + 0.5);
        col = mix(col, vec3(1.0, 0.96, 0.80), moonX * moonBars * uMoonMix * 0.72 * (1.0 - edge * 0.4));
      }
      // Soft shoreline foam wash
      float foam = smoothstep(0.85, 0.985, edge) * (0.45 + 0.35 * sin(atan(vLocal.y, vLocal.x) * 10.0 + uTime * 1.4));
      col = mix(col, vec3(0.96, 0.99, 0.99), foam * 0.46);
      // Interactive circular tap/feed ripple!
      if (uRippleAge < 2.2) {
        float dist = length(vWorldXZ - uRippleCenter);
        float ringR = uRippleAge * 1.35;
        float ring1 = exp(-pow((dist - ringR) * 7.5, 2.0));
        float ring2 = exp(-pow((dist - ringR * 0.62) * 8.5, 2.0)) * 0.65;
        float fade = (1.0 - uRippleAge / 2.2);
        col = mix(col, vec3(1.0), (ring1 + ring2) * fade * 0.85);
      }
      float alpha = mix(0.50, 0.78, smoothstep(0.0, 0.96, edge));
      gl_FragColor = vec4(col, alpha);
    }
  `,
});

const pondWater = new THREE.Mesh(waterGeo, waterMat);
pondWater.position.set(POND_CX, -0.05, POND_CZ);
pondWater.name = 'pond';
worldGroup.add(pondWater);

// ── World-Up Mossy Ghibli Granite Rock Shader (moss always grows cleanly on top!) ─
const rockShaderUniforms = {
  uSunDir: { value: new THREE.Vector3(8, 12, 6).normalize() },
  uMossTop: { value: new THREE.Color(0x8bc056) },
  uMossMid: { value: new THREE.Color(0x5b9446) },
  uStoneLit: { value: new THREE.Color(0xddd6c4) },
  uStoneShade: { value: new THREE.Color(0x7c8786) },
  uNightDim: { value: 1.0 },
};

const mossyRockMat = new THREE.ShaderMaterial({
  uniforms: rockShaderUniforms,
  vertexShader: `
    varying vec3 vWorldNormal;
    varying vec3 vWorldPos;
    void main() {
      vec4 wp = modelMatrix * vec4(position, 1.0);
      vWorldPos = wp.xyz;
      vWorldNormal = normalize(mat3(modelMatrix) * normal);
      gl_Position = projectionMatrix * viewMatrix * wp;
    }
  `,
  fragmentShader: `
    uniform vec3 uSunDir;
    uniform vec3 uMossTop;
    uniform vec3 uMossMid;
    uniform vec3 uStoneLit;
    uniform vec3 uStoneShade;
    uniform float uNightDim;
    varying vec3 vWorldNormal;
    varying vec3 vWorldPos;

    float noise2(vec2 p) {
      return sin(p.x * 4.7 + sin(p.y * 5.3)) * 0.5 + 0.5;
    }
    void main() {
      vec3 n = normalize(vWorldNormal);
      float ndl = dot(n, normalize(uSunDir)) * 0.5 + 0.5;
      // Soft 2-band Ghibli gouache toon lighting
      float litBand = smoothstep(0.32, 0.58, ndl) * 0.65 + smoothstep(0.65, 0.85, ndl) * 0.35;
      float grain = noise2(vWorldPos.xz * 3.8 + vWorldPos.y * 2.9) * 0.6 + noise2(vWorldPos.xz * 9.5) * 0.4;
      vec3 stoneCol = mix(uStoneShade, uStoneLit, litBand * (0.82 + grain * 0.18));
      // Feathered painterly moss + lichen breakup clinging naturally to upper rock faces!
      float mossNoise = noise2(vWorldPos.xz * 2.1) * 0.62 + noise2(vWorldPos.xz * 5.8 + 1.4) * 0.38;
      float mossMask = smoothstep(0.42, 0.78, n.y + (mossNoise - 0.5) * 0.44);
      vec3 mossCol = mix(uMossMid, uMossTop, smoothstep(0.30, 0.82, ndl) * (0.85 + mossNoise * 0.15));
      vec3 col = mix(stoneCol, mossCol, mossMask * 0.86);
      // Wet darker stone collar right near the waterline!
      float wet = 1.0 - smoothstep(-0.08, 0.14, vWorldPos.y);
      col *= mix(1.0, 0.76, wet * 0.55);
      gl_FragColor = vec4(col * uNightDim, 1.0);
    }
  `,
});
const steppingStoneMat = matToon(0xfaf5eb, { map: stoneDryTex.map });

function addStone(x, z, sx, sy, sz, rotY = 0, flatLedge = false) {
  const geo = new THREE.IcosahedronGeometry(0.45, 2);
  const pos = geo.attributes.position;
  for (let i = 0; i < pos.count; i++) {
    let vx = pos.getX(i), vy = pos.getY(i), vz = pos.getZ(i);
    // Flatten top slightly on Japanese slate ledge rocks for authentic garden variety!
    if (flatLedge && vy > 0.16) vy = 0.16 + (vy - 0.16) * 0.35;
    const n = 1.0 + Math.sin(vx * 5.6 + x * 1.7) * 0.11 + Math.cos(vz * 5.1 + z * 1.4) * 0.11;
    pos.setXYZ(i, vx * n, vy * n, vz * n);
  }
  geo.computeVertexNormals();
  const mesh = new THREE.Mesh(geo, mossyRockMat);
  mesh.scale.set(sx, sy, sz);
  mesh.position.set(x, terrainHeight(x, z) + sy * (flatLedge ? 0.06 : 0.10), z);
  mesh.rotation.set(0.06, rotY, 0.04);
  mesh.castShadow = true;
  mesh.receiveShadow = true;
  worldGroup.add(mesh);
  addContactShadow(worldGroup, x, z, sx * 0.50, sz * 0.48, 0.85);
}

// Varied Japanese Rock Clusters (paired flat ledges + hero boulders + nestling small pebbles!)
[
  [-2.65, -0.58, 1.45, 0.68, 1.05, 0.2, true], [-2.18, -0.15, 0.65, 0.42, 0.58, 1.1, false],
  [-2.28, 0.88, 1.15, 0.58, 0.95, 0.8, true], [-1.72, 1.15, 0.58, 0.35, 0.52, 2.0, false],
  [-2.42, -1.52, 1.42, 0.95, 1.18, 1.6, false],
  [2.68, -0.88, 1.48, 0.88, 1.12, 0.5, false], [2.25, -0.45, 0.72, 0.42, 0.68, 2.4, true],
  [2.42, 0.74, 1.25, 0.56, 0.92, 1.2, true], [1.95, 1.12, 0.60, 0.34, 0.54, 0.3, false],
  [1.88, -1.85, 1.25, 0.72, 0.96, 1.9, false],
  [-0.95, 1.44, 1.08, 0.42, 0.76, 0.4, true], [0.95, 1.42, 1.02, 0.40, 0.74, 2.6, true],
  [2.85, 0.08, 1.12, 0.64, 0.88, 0.9, false],
].forEach(([x, z, sx, sy, sz, rot, ledge]) => addStone(x, z, sx, sy, sz, rot, ledge));

// Flat weathered stepping stones curving across the sunlit front lawn
const steppingStones = [
  [-2.1, 2.35], [-1.1, 2.65], [-0.05, 2.75], [0.95, 2.55], [2.05, 2.15], [2.95, 1.45],
];
steppingStones.forEach(([x, z], i) => {
  const stepMesh = new THREE.Mesh(new THREE.CylinderGeometry(0.36, 0.41, 0.08, 14), steppingStoneMat);
  stepMesh.position.set(x, terrainHeight(x, z) + 0.02, z);
  stepMesh.rotation.y = i * 0.7;
  stepMesh.receiveShadow = true;
  worldGroup.add(stepMesh);
  addContactShadow(worldGroup, x, z, 0.42, 0.40, 0.50);
});

// Helper: exact elevation for Fox paws (cleanly steps ON TOP of stepping stones without clipping!)
function foxGroundHeight(x, z) {
  let y = terrainHeight(x, z);
  for (const [sx, sz] of steppingStones) {
    if (Math.hypot(x - sx, z - sz) < 0.42) {
      y = Math.max(y, terrainHeight(sx, sz) + 0.065);
    }
  }
  return y;
}

// Painted Ghibli Wild-Grass, Clover & Tiny Daisy Sprig Tufts (replaces rigid cones!)
const grassTufts = [];
const grassTuftMat = matToon(0xffffff, {
  map: grassTuftTex,
  alphaTest: 0.28,
  side: THREE.DoubleSide,
});
const tuftCardGeo = new THREE.PlaneGeometry(0.56, 0.46);
[
  [-3.1, -1.0], [-2.7, 0.4], [-1.5, 1.58], [1.55, 1.48], [3.1, 0.5], [3.0, -1.3],
  [-3.8, -1.9], [-3.2, -2.5], [2.2, -2.2], [-4.0, 0.9], [3.7, 1.2], [-0.4, -2.8],
  [-2.3, 1.32], [2.32, 1.12], [-1.9, -1.9], [2.8, -1.7], [0.35, 1.58], [-0.42, 1.54],
].forEach(([gx, gz], idx) => {
  const tuft = new THREE.Group();
  tuft.position.set(gx, terrainHeight(gx, gz) + 0.16, gz);
  const sc = 0.82 + (idx % 3) * 0.18;
  tuft.scale.setScalar(sc);
  for (let c = 0; c < 2; c++) {
    const card = new THREE.Mesh(tuftCardGeo, grassTuftMat);
    card.rotation.y = idx * 0.9 + c * (Math.PI * 0.48);
    tuft.add(card);
  }
  worldGroup.add(tuft);
  grassTufts.push({ group: tuft, phase: idx * 0.8 });
});

// ── Iconic Red Japanese Arched Wooden Bridge (Piers, Stone Abutments & Giboshi!) ─
function buildRedBridge() {
  const group = new THREE.Group();
  const redMat = matToon(0xffffff, { map: lacquerTex.map });
  const deckMat = matToon(0xffffff, { map: woodTex.map });
  const pierMat = matToon(0x5c4232, { map: woodTex.map });
  const goldMat = matToon(0xf7d66d);
  const foamRingMat = new THREE.MeshBasicMaterial({ color: 0xf4fbfb, transparent: true, opacity: 0.62, side: THREE.DoubleSide });
  const planks = 15;
  const span = 3.15;

  for (let i = 0; i < planks; i++) {
    const t = i / (planks - 1);
    const x = (t - 0.5) * span;
    const archY = Math.sin(t * Math.PI) * 0.55;
    const slope = Math.cos(t * Math.PI) * 0.48;
    const plank = addGhibliOutline(new THREE.Mesh(new THREE.BoxGeometry(0.20, 0.07, 0.92), deckMat), 1.04, 0x4f3526);
    plank.position.set(x, archY, 0);
    plank.rotation.z = slope * 0.65;
    plank.castShadow = true;
    plank.receiveShadow = true;
    group.add(plank);
  }
  // 4 Sturdy Dark-Cedar Support Piers Plunging Into the Pond + Waterline Foam Rings!
  for (const px of [-0.75, 0.75]) {
    for (const pz of [-0.36, 0.36]) {
      const pier = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.068, 0.88, 8), pierMat);
      pier.position.set(px, -0.08, pz);
      pier.castShadow = true;
      group.add(pier);
      const foam = new THREE.Mesh(new THREE.RingGeometry(0.065, 0.13, 14), foamRingMat);
      foam.rotation.x = -Math.PI / 2;
      foam.position.set(px, -0.06, pz);
      group.add(foam);
    }
  }
  // Natural Stone Abutments Grounding Both Ends of the Bridge Into the Banks
  for (const sx of [-span * 0.5 - 0.16, span * 0.5 + 0.16]) {
    const abut = new THREE.Mesh(new THREE.CylinderGeometry(0.50, 0.58, 0.16, 10), steppingStoneMat);
    abut.scale.set(0.85, 1, 1.12);
    abut.position.set(sx, -0.03, 0);
    abut.receiveShadow = true;
    group.add(abut);
  }
  // Curved red side rails, posts & ornate tapered lotus-bud golden Giboshi finials
  for (const side of [-0.46, 0.46]) {
    const curvePts = [];
    for (let i = 0; i <= 12; i++) {
      const t = i / 12;
      curvePts.push(new THREE.Vector3((t - 0.5) * span, Math.sin(t * Math.PI) * 0.55 + 0.44, side));
    }
    const railCurve = new THREE.CatmullRomCurve3(curvePts);
    const railMesh = addGhibliOutline(new THREE.Mesh(new THREE.TubeGeometry(railCurve, 20, 0.045, 7, false), redMat), 1.07, 0x5c201a);
    railMesh.castShadow = true;
    group.add(railMesh);

    const lowerPts = curvePts.map(p => new THREE.Vector3(p.x, p.y - 0.22, p.z));
    const lowerMesh = new THREE.Mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(lowerPts), 16, 0.028, 6, false), redMat);
    group.add(lowerMesh);

    for (const pi of [0, 3, 6, 9, 12]) {
      const p = curvePts[pi];
      const post = addGhibliOutline(new THREE.Mesh(new THREE.BoxGeometry(0.075, 0.52, 0.075), redMat), 1.06, 0x5c201a);
      post.position.set(p.x, p.y - 0.22, p.z);
      post.castShadow = true;
      group.add(post);
      if (pi === 0 || pi === 6 || pi === 12) {
        const collar = new THREE.Mesh(new THREE.CylinderGeometry(0.048, 0.056, 0.05, 8), goldMat);
        collar.position.set(p.x, p.y + 0.04, p.z);
        group.add(collar);
        const bud = new THREE.Mesh(new THREE.ConeGeometry(0.052, 0.11, 8), goldMat);
        bud.position.set(p.x, p.y + 0.11, p.z);
        group.add(bud);
      }
    }
  }
  group.position.set(-0.95, 0.02, -1.62);
  group.rotation.y = 0.22;
  return group;
}
worldGroup.add(buildRedBridge());

// ── Animated Zen Stone Waterfall Cascading Into the Back-Right Cove of the Pond ─
const waterfallUniforms = {
  uTime: { value: 0 },
  uNightDim: { value: 1.0 },
};
const waterfallSplashMeshes = [];
function buildZenWaterfall() {
  const g = new THREE.Group();
  // Stacked mossy cascade ledge rocks framing the water spout
  const topRock = new THREE.Mesh(new THREE.IcosahedronGeometry(0.54, 2), mossyRockMat);
  topRock.scale.set(1.35, 0.96, 1.15);
  topRock.position.set(0, 0.48, -0.22);
  topRock.castShadow = true;
  g.add(topRock);
  // Natural flat overhanging slate lip so water pours cleanly out from beneath the stone!
  const spoutLip = new THREE.Mesh(new THREE.CylinderGeometry(0.36, 0.42, 0.11, 10), steppingStoneMat);
  spoutLip.scale.set(1.15, 1, 0.85);
  spoutLip.position.set(0, 0.72, -0.02);
  g.add(spoutLip);
  const sideL = new THREE.Mesh(new THREE.IcosahedronGeometry(0.38, 2), mossyRockMat);
  sideL.scale.set(1.1, 0.85, 1.0);
  sideL.position.set(-0.48, 0.20, 0.06);
  g.add(sideL);
  const sideR = new THREE.Mesh(new THREE.IcosahedronGeometry(0.40, 2), mossyRockMat);
  sideR.scale.set(1.05, 0.90, 1.0);
  sideR.position.set(0.46, 0.22, 0.04);
  g.add(sideR);

  // Curved cascading ribbon mesh with animated GLSL flowing watercolor streaks!
  const fallGeo = new THREE.PlaneGeometry(0.52, 0.86, 6, 12);
  const fPos = fallGeo.attributes.position;
  for (let i = 0; i < fPos.count; i++) {
    const vy = fPos.getY(i); // -0.43..+0.43
    const t = 1.0 - (vy + 0.43) / 0.86; // 0 at top spout -> 1 at pond splash
    fPos.setZ(i, Math.sin(t * Math.PI * 0.52) * 0.34);
  }
  fallGeo.computeVertexNormals();
  const fallMat = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    side: THREE.DoubleSide,
    uniforms: waterfallUniforms,
    vertexShader: `
      varying vec2 vUv;
      void main() {
        vUv = uv;
        gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
      }
    `,
    fragmentShader: `
      uniform float uTime;
      uniform float uNightDim;
      varying vec2 vUv;
      void main() {
        float flow = vUv.y * 5.0 + uTime * 2.8;
        float streak1 = sin(vUv.x * 22.0 + sin(flow) * 1.4) * 0.5 + 0.5;
        float streak2 = sin(vUv.x * 38.0 - uTime * 4.2 + vUv.y * 10.0) * 0.5 + 0.5;
        float foam = smoothstep(0.45, 0.92, streak1 * 0.65 + streak2 * 0.35);
        float bottomSplash = smoothstep(0.28, 0.0, vUv.y);
        float edgeFade = smoothstep(0.0, 0.16, vUv.x) * smoothstep(1.0, 0.84, vUv.x);
        float topFade = smoothstep(1.0, 0.88, vUv.y);
        vec3 col = mix(vec3(0.54, 0.86, 0.88), vec3(0.97, 0.995, 1.0), clamp(foam * 0.72 + bottomSplash * 0.85, 0.0, 1.0));
        float alpha = edgeFade * topFade * (0.68 + foam * 0.25);
        gl_FragColor = vec4(col * uNightDim, alpha);
      }
    `,
  });
  const fallMesh = new THREE.Mesh(fallGeo, fallMat);
  fallMesh.position.set(0, 0.36, 0.06);
  g.add(fallMesh);

  // Pulsing foam splash rings on the pond right under the cascade
  for (let i = 0; i < 2; i++) {
    const ring = new THREE.Mesh(
      new THREE.RingGeometry(0.14, 0.28, 18),
      new THREE.MeshBasicMaterial({ color: 0xf6fdfd, transparent: true, opacity: 0.62, side: THREE.DoubleSide, depthWrite: false })
    );
    ring.rotation.x = -Math.PI / 2;
    ring.position.set(0, -0.02, 0.44);
    g.add(ring);
    waterfallSplashMeshes.push({ mesh: ring, phase: i * 0.5 });
  }

  g.position.set(1.42, 0.0, -1.78);
  g.rotation.y = -0.52;
  addContactShadow(worldGroup, 1.42, -1.78, 0.95, 0.82, 0.80);
  return g;
}
worldGroup.add(buildZenWaterfall());

// ── Hero Ghibli Sakura Tree (Gnarled Trunk + True Painted Leaf-Cluster Canopy!) ─
const seasonalSakuraCardMat = matToon(0xffffff, {
  map: getLeafCardTex('SAKURA'),
  alphaTest: 0.30,
  side: THREE.DoubleSide,
});
const sakuraTreeGroup = new THREE.Group();
const trunkMat = matToon(0xffffff, { map: barkTex.map });

function buildSakuraTree() {
  const g = new THREE.Group();
  // Tapered gnarled trunk with natural flared roots gripping the mossy hill!
  const trunkCurve = new THREE.CatmullRomCurve3([
    new THREE.Vector3(0, 0, 0),
    new THREE.Vector3(0.28, 0.95, 0.16),
    new THREE.Vector3(0.84, 1.98, 0.36),
    new THREE.Vector3(1.58, 2.58, 0.56),
  ]);
  g.add(buildTaperedBranch(trunkCurve, 0.28, 0.08, 16, 10, trunkMat));

  // Tapered overhanging branches framing the red bridge!
  const b2 = new THREE.CatmullRomCurve3([
    new THREE.Vector3(0.55, 1.65, 0.25),
    new THREE.Vector3(-0.35, 2.25, 0.10),
    new THREE.Vector3(-0.92, 2.60, -0.25),
  ]);
  g.add(buildTaperedBranch(b2, 0.14, 0.04, 12, 8, trunkMat));

  const b3 = new THREE.CatmullRomCurve3([
    new THREE.Vector3(0.95, 2.15, 0.40),
    new THREE.Vector3(1.95, 2.52, 0.85),
    new THREE.Vector3(2.48, 2.40, 1.12),
  ]);
  g.add(buildTaperedBranch(b3, 0.10, 0.03, 10, 7, trunkMat));

  // Lush soft-billboard Ghibli cherry-blossom clusters (ZERO edge-on cardboard!)
  [
    [1.55, 2.82, 0.55, 1.15, 13], [0.72, 3.05, 0.25, 1.22, 13], [2.25, 2.52, 1.02, 0.92, 10],
    [0.02, 2.75, -0.15, 1.02, 11], [-0.85, 2.74, -0.28, 0.95, 10], [1.15, 2.65, -0.22, 0.90, 9],
  ].forEach(([x, y, z, r, cnt], i) => {
    g.add(buildGhibliCanopyCluster(x, y, z, r, seasonalSakuraCardMat, cnt, i * 1.9, 0xd4a6ba));
  });
  g.position.set(-3.75, terrainHeight(-3.75, -2.35) - 0.08, -2.35);
  addContactShadow(worldGroup, -3.75, -2.35, 1.25, 1.10, 0.88);
  return g;
}
sakuraTreeGroup.add(buildSakuraTree());
worldGroup.add(sakuraTreeGroup);

// Companion Leafy Ghibli Oak Tree (tapered trunk + roots + Y-fork branches!) & Painted Shrubs
const oakLeafCardMat = matToon(0xffffff, {
  map: getLeafCardTex('OAK'),
  alphaTest: 0.30,
  side: THREE.DoubleSide,
});
const shrubLeafCardMat = matToon(0xffffff, {
  map: getLeafCardTex('SHRUB'),
  alphaTest: 0.30,
  side: THREE.DoubleSide,
});

function buildBackOakAndShrubs() {
  const g = new THREE.Group();
  const baseH = terrainHeight(2.35, -3.45);
  const oakCurve = new THREE.CatmullRomCurve3([
    new THREE.Vector3(2.35, baseH - 0.06, -3.45),
    new THREE.Vector3(2.32, baseH + 0.65, -3.42),
    new THREE.Vector3(2.22, baseH + 1.48, -3.36),
  ]);
  g.add(buildTaperedBranch(oakCurve, 0.21, 0.07, 12, 9, trunkMat));
  // Visible Y-fork branches entering the green crown
  g.add(buildTaperedBranch(new THREE.CatmullRomCurve3([
    new THREE.Vector3(2.30, baseH + 0.92, -3.40),
    new THREE.Vector3(1.88, baseH + 1.38, -3.22),
  ]), 0.10, 0.04, 8, 7, trunkMat));
  g.add(buildTaperedBranch(new THREE.CatmullRomCurve3([
    new THREE.Vector3(2.28, baseH + 0.98, -3.40),
    new THREE.Vector3(2.76, baseH + 1.42, -3.48),
  ]), 0.10, 0.04, 8, 7, trunkMat));
  addContactShadow(worldGroup, 2.35, -3.45, 1.05, 0.95, 0.85);

  [
    [2.28, baseH + 1.88, -3.38, 1.05, 12],
    [1.68, baseH + 1.62, -3.15, 0.78, 9],
    [2.92, baseH + 1.66, -3.52, 0.82, 9],
    [2.25, baseH + 2.35, -3.40, 0.75, 8],
  ].forEach(([x, y, z, r, cnt], i) => {
    g.add(buildGhibliCanopyCluster(x, y, z, r, oakLeafCardMat, cnt, 30 + i * 2.3, 0x8bb882));
  });

  // Soft fluffy painted watercolor bushes hugging the pond & bridge edges!
  [[-3.08, 0.42, 0.56], [0.55, -2.18, 0.52], [3.42, -0.35, 0.58], [-2.95, -1.85, 0.52]].forEach(([bx, bz, br], i) => {
    g.add(buildGhibliCanopyCluster(bx, terrainHeight(bx, bz) + br * 0.44, bz, br, shrubLeafCardMat, 9, 50 + i * 3.1, 0x82b07c));
    addContactShadow(worldGroup, bx, bz, br * 0.95, br * 0.90, 0.82);
  });
  return g;
}
worldGroup.add(buildBackOakAndShrubs());

// Authentic Hand-Painted Japanese Bamboo Groves (organic leaning culms + delicate leaf twigs!)
const bambooStalks = [];
const bambooFanMat = matToon(0xffffff, {
  map: bambooFanTex,
  alphaTest: 0.28,
  side: THREE.DoubleSide,
});

function buildBambooGrove(cx, cz, count) {
  const stalkMat = matToon(0xffffff, { map: bambooTex });
  const nodeMat = matToon(0xd2e8a4);
  const twigMat = matToon(0x528842);
  const fanGeo = new THREE.PlaneGeometry(0.95, 0.88);
  addContactShadow(worldGroup, cx, cz, 1.15, 1.05, 0.70);
  for (let i = 0; i < count; i++) {
    const angle = (i / count) * Math.PI * 2 + cx;
    const rad = 0.24 + (i % 3) * 0.34;
    const x = cx + Math.cos(angle) * rad;
    const z = cz + Math.sin(angle) * rad;
    const h = 2.1 + (i % 4) * 0.55;
    const pivot = new THREE.Group();
    pivot.position.set(x, terrainHeight(x, z) - 0.05, z);
    // Natural subtle outward lean so bamboo looks organic instead of rigid vertical poles!
    const baseLeanZ = Math.cos(angle) * 0.065;
    const baseLeanX = Math.sin(angle) * 0.055;
    pivot.rotation.set(baseLeanX, 0, baseLeanZ);
    const pole = new THREE.Mesh(new THREE.CylinderGeometry(0.042, 0.058, h, 8), stalkMat);
    pole.position.y = h / 2;
    pole.castShadow = true;
    pivot.add(pole);
    for (let ny = 0.52; ny < h - 0.15; ny += 0.55) {
      const ring = new THREE.Mesh(new THREE.CylinderGeometry(0.063, 0.063, 0.030, 8), nodeMat);
      ring.position.y = ny;
      pivot.add(ring);
    }
    for (let l = 0; l < 3; l++) {
      const la = l * 2.1 + i * 0.8;
      const ly = h * (0.64 + l * 0.16);
      // Slender twig connecting bamboo node to painted leaf fan
      const twig = new THREE.Mesh(new THREE.CylinderGeometry(0.008, 0.014, 0.34, 5), twigMat);
      twig.position.set(Math.cos(la) * 0.14, ly - 0.08, Math.sin(la) * 0.14);
      twig.rotation.set(Math.sin(la) * 0.72, 0, -Math.cos(la) * 0.72);
      pivot.add(twig);
      const fan = new THREE.Mesh(fanGeo, bambooFanMat);
      fan.position.set(Math.cos(la) * 0.24, ly, Math.sin(la) * 0.24);
      fan.rotation.set(0.28, la, 0.22);
      pivot.add(fan);
    }
    worldGroup.add(pivot);
    bambooStalks.push({ group: pivot, baseLeanZ, phase: i * 0.9 + cx });
  }
}
buildBambooGrove(4.05, -2.15, 7);
buildBambooGrove(-4.65, 0.25, 5);

// ── Stone Lantern Tōrō (with Warm Flickering Point Light!) ─────────────────────
const lanternGroup = new THREE.Group();
let lanternCoreMat = null;
let lanternLight = null;
let lanternManualLit = null;

function buildStoneLantern() {
  // Authentic weathered carved Japanese stone (not solid green moss!)
  const stoneMat = matToon(0xe6e0d2, { map: stoneDryTex.map });
  const roofMossAccent = matToon(0xc8d2b4, { map: stoneMossTex.map });
  const g = new THREE.Group();
  const base = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.34, 0.16, 6), stoneMat);
  base.position.y = 0.08;
  g.add(base);
  const pillar = new THREE.Mesh(new THREE.CylinderGeometry(0.10, 0.135, 0.58, 6), stoneMat);
  pillar.position.y = 0.45;
  pillar.castShadow = true;
  g.add(pillar);
  const shelf = new THREE.Mesh(new THREE.CylinderGeometry(0.28, 0.16, 0.11, 6), stoneMat);
  shelf.position.y = 0.78;
  g.add(shelf);
  // Authentic open-window Hibukuro firebox: 4 corner pillars framing an inner warm lantern flame!
  for (const cx of [-0.125, 0.125]) {
    for (const cz of [-0.125, 0.125]) {
      const col = new THREE.Mesh(new THREE.CylinderGeometry(0.024, 0.026, 0.28, 6), stoneMat);
      col.position.set(cx, 0.96, cz);
      g.add(col);
    }
  }
  lanternCoreMat = new THREE.MeshStandardMaterial({
    color: 0xffe69c,
    emissive: 0xffab33,
    emissiveIntensity: 1.8,
    roughness: 0.3,
  });
  const flame = new THREE.Mesh(new THREE.SphereGeometry(0.085, 8, 7), lanternCoreMat);
  flame.scale.set(0.82, 1.28, 0.82);
  flame.position.y = 0.95;
  g.add(flame);
  // Flared hexagonal carved stone pagoda roof with subtle weathered moss patina
  const roofLower = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.46, 0.11, 6), stoneMat);
  roofLower.position.y = 1.14;
  roofLower.castShadow = true;
  g.add(roofLower);
  const roofUpper = addGhibliOutline(new THREE.Mesh(new THREE.ConeGeometry(0.28, 0.20, 6), roofMossAccent), 1.045, 0x544a3f);
  roofUpper.position.y = 1.28;
  g.add(roofUpper);
  const finial = new THREE.Mesh(new THREE.SphereGeometry(0.058, 8, 7), stoneMat);
  finial.scale.set(1, 1.25, 1);
  finial.position.y = 1.40;
  g.add(finial);

  lanternLight = new THREE.PointLight(0xffbe55, 2.2, 7.5, 1.7);
  lanternLight.position.set(0, 0.98, 0);
  g.add(lanternLight);

  // Prominent picturesque placement right beside the right pond shore (no longer hidden behind bamboo!)
  g.position.set(2.96, terrainHeight(2.96, -1.15) - 0.02, -1.15);
  g.name = 'lantern';
  addContactShadow(worldGroup, 2.96, -1.15, 0.48, 0.46, 0.85);
  return g;
}
lanternGroup.add(buildStoneLantern());
worldGroup.add(lanternGroup);

// ── Dynamic Zen Structures (Torii Gate / Tea House / Animated Shishi-odoshi) ──
const structureGroup = new THREE.Group();
worldGroup.add(structureGroup);
let shishiArmPivot = null;

function rebuildStructure() {
  while (structureGroup.children.length) structureGroup.remove(structureGroup.children[0]);
  shishiArmPivot = null;

  if (state.structure === 'TORII_GATE') {
    const g = new THREE.Group();
    const verm = matToon(0xffffff, { map: lacquerTex.map });
    const dark = matToon(0x3a3436);
    for (const sx of [-0.72, 0.72]) {
      const p = new THREE.Mesh(new THREE.CylinderGeometry(0.09, 0.11, 2.1, 12), verm);
      p.position.set(sx, 1.05, 0);
      p.castShadow = true;
      g.add(p);
      const foot = new THREE.Mesh(new THREE.CylinderGeometry(0.14, 0.15, 0.22, 12), dark);
      foot.position.set(sx, 0.11, 0);
      g.add(foot);
    }
    const lowerBar = new THREE.Mesh(new THREE.BoxGeometry(1.88, 0.12, 0.12), verm);
    lowerBar.position.y = 1.68;
    g.add(lowerBar);
    const topBar = new THREE.Mesh(new THREE.BoxGeometry(2.35, 0.16, 0.20), verm);
    topBar.position.y = 2.08;
    topBar.castShadow = true;
    g.add(topBar);
    const capBar = new THREE.Mesh(new THREE.BoxGeometry(2.48, 0.08, 0.24), dark);
    capBar.position.y = 2.19;
    g.add(capBar);
    g.position.set(0.85, terrainHeight(0.85, -3.55) - 0.04, -3.55);
    g.rotation.y = -0.18;
    structureGroup.add(g);
  } else if (state.structure === 'TEA_HOUSE') {
    const g = new THREE.Group();
    const wood = matToon(0xffffff, { map: woodTex.map });
    const wall = matToon(0xf9f1e2);
    const roofM = matToon(0x52636a, { map: stoneDryTex.map });
    const winM = new THREE.MeshStandardMaterial({
      color: 0xffe6a8,
      emissive: 0xffb347,
      emissiveIntensity: 0.75,
      roughness: 0.5,
    });
    const deck = new THREE.Mesh(new THREE.BoxGeometry(2.1, 0.18, 1.7), wood);
    deck.position.y = 0.09;
    deck.receiveShadow = true;
    g.add(deck);
    const body = new THREE.Mesh(new THREE.BoxGeometry(1.65, 1.15, 1.3), wall);
    body.position.y = 0.75;
    body.castShadow = true;
    g.add(body);
    const win = new THREE.Mesh(new THREE.PlaneGeometry(0.72, 0.62), winM);
    win.position.set(0, 0.75, 0.66);
    g.add(win);
    const roof = new THREE.Mesh(new THREE.ConeGeometry(1.65, 0.78, 4), roofM);
    roof.rotation.y = Math.PI / 4;
    roof.position.y = 1.66;
    roof.castShadow = true;
    g.add(roof);
    g.position.set(1.25, terrainHeight(1.25, -3.65) - 0.04, -3.65);
    g.rotation.y = -0.25;
    structureGroup.add(g);
  } else if (state.structure === 'BAMBOO_FOUNTAIN') {
    const g = new THREE.Group();
    const bam = matToon(0xffffff, { map: bambooTex });
    const basin = new THREE.Mesh(new THREE.CylinderGeometry(0.38, 0.34, 0.22, 14), mossyRockMat);
    basin.position.y = 0.11;
    g.add(basin);
    for (const sz of [-0.18, 0.18]) {
      const st = new THREE.Mesh(new THREE.CylinderGeometry(0.04, 0.045, 0.58, 8), bam);
      st.position.set(0.18, 0.29, sz);
      g.add(st);
    }
    shishiArmPivot = new THREE.Group();
    shishiArmPivot.position.set(0.18, 0.48, 0);
    const tube = new THREE.Mesh(new THREE.CylinderGeometry(0.065, 0.065, 0.78, 10), bam);
    tube.rotation.z = Math.PI / 2;
    tube.castShadow = true;
    shishiArmPivot.add(tube);
    g.add(shishiArmPivot);
    g.position.set(2.48, terrainHeight(2.48, 0.65) - 0.02, 0.65);
    g.rotation.y = 0.4;
    structureGroup.add(g);
  }
}

// ── Zen Cairn, Lotuses, Floating Lantern, Twin Lily Pads & 3D Jumping Frog ────
const cairnGroup = new THREE.Group();
[0.34, 0.26, 0.19, 0.13].forEach((r, idx) => {
  const s = new THREE.Mesh(new THREE.SphereGeometry(r, 9, 7), matFlat(0x888b84 + idx * 0x050505, 0.9));
  s.scale.set(1.15, 0.56, 1.05);
  s.position.y = 0.10 + idx * 0.21;
  s.castShadow = true;
  cairnGroup.add(s);
});
cairnGroup.position.set(3.55, terrainHeight(3.55, 0.55) - 0.02, 0.55);
worldGroup.add(cairnGroup);

// Twin Painted Watercolor Lily Pads + 3D Parabolic-Leap Frog
const padPositions = [new THREE.Vector3(-1.25, -0.02, 0.28), new THREE.Vector3(-0.22, -0.02, -0.22)];
const lilyPadMat = matToon(0xffffff, { map: lilyPadTex, alphaTest: 0.25, side: THREE.DoubleSide });
const lilyPads = padPositions.map((pos, idx) => {
  const pad = new THREE.Mesh(new THREE.PlaneGeometry(0.82, 0.82), lilyPadMat);
  pad.rotation.x = -Math.PI / 2;
  pad.rotation.z = idx * 2.1 + 0.5;
  pad.position.copy(pos);
  pad.receiveShadow = true;
  worldGroup.add(pad);
  return pad;
});

// Cute Sculpted Ghibli Pond Frog (cream belly, rosy cheeks, folded hind legs & anime eye sparkles!)
const frogGroup = new THREE.Group();
const frogMat = matToon(0x74ba52);
const frogBellyMat = matToon(0xedf7c6);
const frogBody = new THREE.Mesh(new THREE.SphereGeometry(0.155, 14, 11), frogMat);
frogBody.scale.set(1.12, 0.78, 1.24);
frogBody.position.y = 0.11;
frogBody.castShadow = true;
frogGroup.add(frogBody);
const frogBelly = new THREE.Mesh(new THREE.SphereGeometry(0.12, 10, 8), frogBellyMat);
frogBelly.scale.set(0.95, 0.65, 1.05);
frogBelly.position.set(0, 0.08, 0.05);
frogGroup.add(frogBelly);
for (const side of [-1, 1]) {
  // Folded little hind legs
  const leg = new THREE.Mesh(new THREE.SphereGeometry(0.068, 8, 7), frogMat);
  leg.scale.set(0.85, 0.62, 1.35);
  leg.position.set(side * 0.145, 0.06, -0.04);
  frogGroup.add(leg);
  // Expressive anime eyes with crisp white glint dots + rosy cheek blush
  const socket = new THREE.Mesh(new THREE.SphereGeometry(0.052, 9, 8), frogMat);
  socket.position.set(side * 0.072, 0.21, 0.075);
  frogGroup.add(socket);
  const eye = new THREE.Mesh(new THREE.SphereGeometry(0.042, 9, 8), matToon(0xfffef8));
  eye.position.set(side * 0.074, 0.215, 0.098);
  frogGroup.add(eye);
  const pupil = new THREE.Mesh(new THREE.SphereGeometry(0.024, 8, 7), new THREE.MeshBasicMaterial({ color: 0x1d241c }));
  pupil.position.set(side * 0.075, 0.218, 0.128);
  frogGroup.add(pupil);
  const glint = new THREE.Mesh(new THREE.SphereGeometry(0.009, 6, 5), new THREE.MeshBasicMaterial({ color: 0xffffff }));
  glint.position.set(side * 0.068, 0.228, 0.145);
  frogGroup.add(glint);
  const cheek = new THREE.Mesh(new THREE.CircleGeometry(0.026, 8), new THREE.MeshBasicMaterial({ color: 0xff9eb5, transparent: true, opacity: 0.72 }));
  cheek.position.set(side * 0.115, 0.125, 0.125);
  cheek.rotation.y = side * 0.55;
  frogGroup.add(cheek);
}
frogGroup.name = 'frog';
worldGroup.add(frogGroup);

const frogState = {
  padIdx: 0,
  phase: 'IDLE', // IDLE, CROUCH, AIR, LAND
  p: 1,
  timer: 5.0,
  from: padPositions[0].clone(),
  to: padPositions[0].clone(),
  padDip: [0, 0],
};

function triggerFrogJump() {
  if (frogState.phase === 'CROUCH' || frogState.phase === 'AIR') return;
  const next = frogState.padIdx === 0 ? 1 : 0;
  frogState.from.copy(padPositions[frogState.padIdx]);
  frogState.to.copy(padPositions[next]);
  frogState.phase = 'CROUCH';
  frogState.p = 0;
}

// Floating Cupped-Petal Ghibli Lotus Flowers on Painted Lily Pads
const lotusGroup = new THREE.Group();
worldGroup.add(lotusGroup);
function buildLotus(x, z, color) {
  const g = new THREE.Group();
  const leaf = new THREE.Mesh(new THREE.PlaneGeometry(0.68, 0.68), lilyPadMat);
  leaf.rotation.x = -Math.PI / 2;
  leaf.rotation.z = x * 1.7;
  g.add(leaf);
  const outerMat = matToon(color);
  const innerMat = matToon(0xfff4f8);
  const petalGeo = new THREE.SphereGeometry(0.085, 8, 6);
  // Outer ring of 7 gently cupped open petals
  for (let i = 0; i < 7; i++) {
    const a = (i / 7) * Math.PI * 2;
    const pet = new THREE.Mesh(petalGeo, outerMat);
    pet.scale.set(0.62, 1.35, 0.36);
    pet.position.set(Math.cos(a) * 0.11, 0.065, Math.sin(a) * 0.11);
    pet.rotation.set(Math.sin(a) * 0.85, -a, -Math.cos(a) * 0.85);
    g.add(pet);
  }
  // Inner crown of 5 delicate upright cupped petals
  for (let i = 0; i < 5; i++) {
    const a = (i / 5) * Math.PI * 2 + 0.3;
    const pet = new THREE.Mesh(petalGeo, innerMat);
    pet.scale.set(0.50, 1.15, 0.34);
    pet.position.set(Math.cos(a) * 0.065, 0.095, Math.sin(a) * 0.065);
    pet.rotation.set(Math.sin(a) * 0.42, -a, -Math.cos(a) * 0.42);
    g.add(pet);
  }
  const core = new THREE.Mesh(new THREE.SphereGeometry(0.055, 8, 6), matToon(0xffe066));
  core.position.y = 0.075;
  g.add(core);
  g.position.set(x, -0.012, z);
  return g;
}
const lotuses = [
  buildLotus(1.18, 0.25, 0xff9ec2),
  buildLotus(0.55, -0.95, 0xffd56b),
  buildLotus(-1.55, -0.82, 0xffb3cf),
];
lotuses.forEach((l) => lotusGroup.add(l));

// Floating Pond Lantern
const floatingLantern = new THREE.Group();
const flBase = new THREE.Mesh(new THREE.BoxGeometry(0.32, 0.05, 0.32), matFlat(0x6e4b34, 0.85));
floatingLantern.add(flBase);
const flBody = new THREE.Mesh(
  new THREE.BoxGeometry(0.22, 0.28, 0.22),
  new THREE.MeshStandardMaterial({ color: 0xfff0c2, emissive: 0xffae3a, emissiveIntensity: 1.5, roughness: 0.4 })
);
flBody.position.y = 0.16;
floatingLantern.add(flBody);
const flLight = new THREE.PointLight(0xffb84d, 1.2, 4.0);
flLight.position.y = 0.25;
floatingLantern.add(flLight);
floatingLantern.position.set(0.35, -0.01, 0.42);
worldGroup.add(floatingLantern);

// ── REAL 3D SKELETAL ANIMATED FOX (fox.glb via GLTFLoader + AnimationMixer!) ──
let foxRoot = new THREE.Group();
foxRoot.position.set(2.05, foxGroundHeight(2.05, 2.15), 2.15);
foxRoot.name = 'kitsune';
worldGroup.add(foxRoot);

let foxMixer = null;
const foxActions = {};
let activeFoxAction = null;

function fadeFoxAction(name, duration = 0.26) {
  const next = foxActions[name];
  if (!next || activeFoxAction === next) return;
  if (activeFoxAction) activeFoxAction.fadeOut(duration);
  next.reset().fadeIn(duration).play();
  activeFoxAction = next;
}

const gltfLoader = new GLTFLoader();
gltfLoader.load(
  './fox.glb',
  (gltf) => {
    const model = gltf.scene;
    model.scale.setScalar(0.0138);
    model.traverse((obj) => {
      if (obj.isMesh) {
        obj.castShadow = true;
        obj.receiveShadow = true;
        if (obj.material) {
          // Soft Ghibli watercolor wrap-lighting + warm golden Fresnel rim on rigged Fox!
          obj.material.roughness = 0.92;
          obj.material.metalness = 0.0;
          if (obj.material.emissive) {
            obj.material.emissive.setHex(0x4a2410);
            obj.material.emissiveIntensity = 0.34;
          }
          if (obj.material.map) {
            obj.material.map.anisotropy = 4;
            obj.material.map.needsUpdate = true;
          }
          obj.material.onBeforeCompile = (shader) => {
            shader.fragmentShader = shader.fragmentShader.replace(
              '#include <dithering_fragment>',
              `
              vec3 viewDirG = normalize(vViewPosition);
              float rimG = pow(1.0 - clamp(dot(normalize(normal), viewDirG), 0.0, 1.0), 2.4);
              gl_FragColor.rgb = mix(gl_FragColor.rgb, gl_FragColor.rgb * 1.12 + vec3(0.18, 0.12, 0.05), rimG * 0.48);
              #include <dithering_fragment>
              `
            );
          };
          obj.material.needsUpdate = true;
        }
      }
    });
    foxRoot.add(model);

    // Soft feathered watercolor contact shadow beneath Fox paws
    const shadowDisc = new THREE.Mesh(contactShadowGeo, contactShadowMat);
    shadowDisc.scale.set(0.95, 1, 1.15);
    shadowDisc.position.y = 0.02;
    foxRoot.add(shadowDisc);

    foxMixer = new THREE.AnimationMixer(model);
    gltf.animations.forEach((clip) => {
      const action = foxMixer.clipAction(clip);
      foxActions[clip.name] = action;
    });
    // Start with cute idle Survey!
    fadeFoxAction('Survey', 0.05);
    console.log('FOX_GLB_LOADED clips=' + gltf.animations.map((a) => a.name).join(','));
  },
  undefined,
  (err) => console.error('Fox GLB load error:', err)
);

function getDynamicObstacles() {
  const obs = [];
  if (typeof plantNodes !== 'undefined') {
    plantNodes.forEach((node) => {
      obs.push({ x: node.position.x, z: node.position.z, r: 0.56 });
    });
  }
  if (typeof dailyGiftGroup !== 'undefined' && dailyGiftGroup.visible) {
    obs.push({ x: dailyGiftGroup.position.x, z: dailyGiftGroup.position.z, r: 0.42 });
  }
  if (state.structure === 'BAMBOO_FOUNTAIN') {
    obs.push({ x: 2.48, z: 0.65, r: 0.56 });
  }
  return obs;
}

const foxAI = {
  mode: 'IDLE', // IDLE, WALK, RUN, HAPPY, SOCIAL
  timer: 2.4,
  happyTimer: 0,
  happyPhase: 0,
  happyBaseYaw: 0,
  faceTargetYaw: null,
  nodeIdx: 5, // SE_step
  reservedNodeIdx: -1,
  pendingDiverge: false,
  nav: { x: 2.05, z: 2.15, path: [], walkElapsed: 0, stallTimer: 0, anchorX: 2.05, anchorZ: 2.15 },
};

function directFoxTo(x, z, fast = false) {
  const dyn = getDynamicObstacles();
  const otherPos = heroRoot.visible ? { x: heroRoot.position.x, z: heroRoot.position.z } : null;
  foxAI.nav.x = foxRoot.position.x;
  foxAI.nav.z = foxRoot.position.z;
  const path = planPathToPoint(foxAI.nav, x, z, {
    dynamicObstacles: dyn,
    otherPos,
    minOtherSep: 1.32,
  });
  foxAI.nav.path = path;
  foxAI.nav.walkElapsed = 0;
  foxAI.nav.stallTimer = 0;
  foxAI.nav.anchorX = foxAI.nav.x;
  foxAI.nav.anchorZ = foxAI.nav.z;
  foxAI.reservedNodeIdx = path.length > 0 && path[path.length - 1].nodeIdx != null ? path[path.length - 1].nodeIdx : -1;
  foxAI.faceTargetYaw = null;
  foxAI.happyTimer = 0;
  const goal = path[path.length - 1] || foxAI.nav;
  const dist = Math.hypot(goal.x - foxAI.nav.x, goal.z - foxAI.nav.z);
  foxAI.mode = fast || dist > 3.2 ? 'RUN' : 'WALK';
  fadeFoxAction(foxAI.mode === 'RUN' ? 'Run' : 'Walk', 0.22);
}

function directFoxToPromenadeNode(goalIdx) {
  const dyn = getDynamicObstacles();
  const otherPos = heroRoot.visible ? { x: heroRoot.position.x, z: heroRoot.position.z } : null;
  foxAI.nav.x = foxRoot.position.x;
  foxAI.nav.z = foxRoot.position.z;
  const startIdx = nearestPromenadeNode(foxAI.nav.x, foxAI.nav.z, dyn);
  const path = planPromenadePath(startIdx, goalIdx, dyn, otherPos);
  foxAI.nav.path = path;
  foxAI.nav.walkElapsed = 0;
  foxAI.nav.stallTimer = 0;
  foxAI.nav.anchorX = foxAI.nav.x;
  foxAI.nav.anchorZ = foxAI.nav.z;
  foxAI.reservedNodeIdx = goalIdx;
  foxAI.faceTargetYaw = null;
  foxAI.happyTimer = 0;
  foxAI.mode = 'WALK';
  fadeFoxAction('Walk', 0.24);
}

// ── Living Interactive 3D Hero Avatar on the Island (Fault-Isolated!) ─────────
const heroRoot = new THREE.Group();
heroRoot.name = 'garden_hero';
heroRoot.position.set(-1.75, foxGroundHeight(-1.75, 2.52), 2.52);
heroRoot.rotation.y = 0.28;
worldGroup.add(heroRoot);

const heroShadowDisc = new THREE.Mesh(contactShadowGeo, contactShadowMat);
heroShadowDisc.scale.set(0.86, 1, 0.86);
heroShadowDisc.position.y = 0.025;
heroRoot.add(heroShadowDisc);

let heroAvatarCtrl = null;
let heroInitFailed = false;
let socialCooldown = 8.0;

const heroAI = {
  mode: 'IDLE', // IDLE, WALK, EMOTE, SOCIAL
  timer: 4.0,
  emoteTimer: 0,
  faceTargetYaw: null,
  nodeIdx: 1, // SW_step
  reservedNodeIdx: -1,
  pendingDiverge: false,
  nav: { x: -1.75, z: 2.52, path: [], walkElapsed: 0, stallTimer: 0, anchorX: -1.75, anchorZ: 2.52 },
};

function directHeroToPromenadeNode(goalIdx) {
  const dyn = getDynamicObstacles();
  const otherPos = foxRoot.visible ? { x: foxRoot.position.x, z: foxRoot.position.z } : null;
  heroAI.nav.x = heroRoot.position.x;
  heroAI.nav.z = heroRoot.position.z;
  const startIdx = nearestPromenadeNode(heroAI.nav.x, heroAI.nav.z, dyn);
  const path = planPromenadePath(startIdx, goalIdx, dyn, otherPos);
  heroAI.nav.path = path;
  heroAI.nav.walkElapsed = 0;
  heroAI.nav.stallTimer = 0;
  heroAI.nav.anchorX = heroAI.nav.x;
  heroAI.nav.anchorZ = heroAI.nav.z;
  heroAI.reservedNodeIdx = goalIdx;
  heroAI.faceTargetYaw = null;
  heroAI.emoteTimer = 0;
  heroAI.mode = 'WALK';
  try {
    heroAvatarCtrl?.setMode('WALK');
  } catch (err) {
    console.error('Hero setMode error:', err);
  }
}

function triggerHeroFoxGreeting() {
  if (!heroRoot.visible || !heroAvatarCtrl || !foxRoot.visible) return;
  socialCooldown = SOCIAL_COOLDOWN_SEC;
  heroAI.nav.path = [];
  foxAI.nav.path = [];
  heroAI.reservedNodeIdx = -1;
  foxAI.reservedNodeIdx = -1;

  const hToF = Math.atan2(foxRoot.position.x - heroRoot.position.x, foxRoot.position.z - heroRoot.position.z);
  const fToH = Math.atan2(heroRoot.position.x - foxRoot.position.x, heroRoot.position.z - foxRoot.position.z);

  heroAI.mode = 'SOCIAL';
  heroAI.emoteTimer = 2.05;
  heroAI.faceTargetYaw = hToF;
  heroAI.pendingDiverge = true;

  foxAI.mode = 'SOCIAL';
  foxAI.happyTimer = 2.05;
  foxAI.happyPhase = 0;
  foxAI.happyBaseYaw = fToH;
  foxAI.faceTargetYaw = fToH;
  foxAI.pendingDiverge = true;
  fadeFoxAction('Survey', 0.22);

  try {
    heroAvatarCtrl.setMode('IDLE');
    heroAvatarCtrl.triggerEmote('WAVE');
  } catch (err) {
    console.error('Hero social wave error:', err);
  }

  const midX = (heroRoot.position.x + foxRoot.position.x) * 0.5;
  const midZ = (heroRoot.position.z + foxRoot.position.z) * 0.5;
  const midY = Math.max(heroRoot.position.y, foxRoot.position.y) + 0.85;
  spawnBurst(midX, midY, midZ, 0xff9ec2, 5, 'heart');
  spawnBurst(midX, midY + 0.12, midZ, 0xffe57f, 6, 'sparkle');
}

function syncHeroAvatar(showHero, heroAvatarData) {
  const visible = Boolean(showHero) && !heroInitFailed;
  heroRoot.visible = visible;
  if (!visible) return;
  try {
    if (!heroAvatarCtrl) {
      heroAvatarCtrl = createAvatarController(THREE, ghibliRamp, heroAvatarData || undefined);
      heroAvatarCtrl.group.scale.setScalar(0.68);
      heroRoot.add(heroAvatarCtrl.group);
    } else if (heroAvatarData) {
      heroAvatarCtrl.applyState(heroAvatarData);
    }
  } catch (err) {
    heroInitFailed = true;
    heroRoot.visible = false;
    console.error('Hero 3D isolated build failure:', err);
  }
}

function triggerHeroWave(showGreetingToast = true, facePos = null) {
  if (!heroRoot.visible || !heroAvatarCtrl) return;
  const target = facePos || camera.position;
  const dx = target.x - heroRoot.position.x;
  const dz = target.z - heroRoot.position.z;
  heroAI.faceTargetYaw = Math.atan2(dx, dz);
  heroAI.nav.path = [];
  heroAI.reservedNodeIdx = -1;
  heroAI.mode = 'EMOTE';
  heroAI.emoteTimer = 1.85;
  try {
    heroAvatarCtrl.setMode('IDLE');
    heroAvatarCtrl.triggerEmote('WAVE');
  } catch (err) {
    console.error('Hero wave error:', err);
  }
  spawnBurst(heroRoot.position.x, heroRoot.position.y + 1.08, heroRoot.position.z, 0xffe066, 10, 'sparkle');
  if (showGreetingToast) {
    showToast(`👋 ¡${state.heroName || 'Aventurero'} te saluda desde el jardín!`);
    // Subtle companion awareness: nearby idle Fox glances curiously toward Hero!
    if (
      foxRoot.visible &&
      foxAI.mode === 'IDLE' &&
      Math.hypot(foxRoot.position.x - heroRoot.position.x, foxRoot.position.z - heroRoot.position.z) < 2.8
    ) {
      foxAI.faceTargetYaw = Math.atan2(
        heroRoot.position.x - foxRoot.position.x,
        heroRoot.position.z - foxRoot.position.z
      );
    }
  }
}

function triggerHeroCelebrate(targetPos = null) {
  if (!heroRoot.visible || !heroAvatarCtrl) return;
  if (targetPos) {
    const dx = targetPos.x - heroRoot.position.x;
    const dz = targetPos.z - heroRoot.position.z;
    if (Math.hypot(dx, dz) > 0.05) {
      heroAI.faceTargetYaw = Math.atan2(dx, dz);
    }
  }
  heroAI.nav.path = [];
  heroAI.reservedNodeIdx = -1;
  heroAI.mode = 'EMOTE';
  heroAI.emoteTimer = 2.25;
  try {
    heroAvatarCtrl.setMode('IDLE');
    heroAvatarCtrl.triggerEmote('CELEBRATE');
  } catch (err) {
    console.error('Hero celebrate error:', err);
  }
  spawnBurst(heroRoot.position.x, heroRoot.position.y + 1.15, heroRoot.position.z, 0xffe57f, 10, 'sparkle');
}

// Mount initial starter hero gracefully (updated incrementally on first updateGardenState)
syncHeroAvatar(state.showHero, state.heroAvatar);

// ── Optional 3D Ducklings Companion on Pond ────────────────────────────────────
const ducklingsGroup = new THREE.Group();
function makeDuck(scale, color) {
  const g = new THREE.Group();
  const body = new THREE.Mesh(new THREE.SphereGeometry(0.18 * scale, 8, 7), matFlat(color, 0.72));
  body.scale.set(1.0, 0.75, 1.35);
  body.position.y = 0.08 * scale;
  g.add(body);
  const head = new THREE.Mesh(new THREE.SphereGeometry(0.12 * scale, 8, 7), matFlat(color, 0.72));
  head.position.set(0, 0.20 * scale, 0.14 * scale);
  g.add(head);
  const beak = new THREE.Mesh(new THREE.ConeGeometry(0.045 * scale, 0.10 * scale, 5), matFlat(0xf0932b, 0.65));
  beak.rotation.x = Math.PI / 2;
  beak.position.set(0, 0.19 * scale, 0.26 * scale);
  g.add(beak);
  return g;
}
const ducks = [makeDuck(1.0, 0xfaf7ef), makeDuck(0.58, 0xffe066), makeDuck(0.54, 0xffd54f)];
ducks.forEach((d) => ducklingsGroup.add(d));
worldGroup.add(ducklingsGroup);

// ── Articulated 3D Swimming Koi Fish (Hand-Painted Kohaku / Sanke / Yamabuki!) ─
const koiAgents = [];
const koiGroup = new THREE.Group();
worldGroup.add(koiGroup);

function createKoiMesh(variantIdx) {
  const g = new THREE.Group();
  const mBody = matToon(0xffffff, { map: koiTexList[variantIdx % koiTexList.length] });
  const mFin = new THREE.MeshStandardMaterial({
    color: 0xfff6ea,
    transparent: true,
    opacity: 0.78,
    roughness: 0.45,
    side: THREE.DoubleSide,
  });
  const head = new THREE.Mesh(new THREE.SphereGeometry(0.115, 12, 10), mBody);
  head.scale.set(0.86, 0.65, 1.38);
  head.position.z = 0.08;
  g.add(head);

  // Translucent flowing pectoral fins
  for (const s of [-1, 1]) {
    const pFin = new THREE.Mesh(new THREE.CircleGeometry(0.085, 7), mFin);
    pFin.rotation.x = -Math.PI / 2 + 0.15;
    pFin.rotation.z = s * 0.45;
    pFin.scale.set(1.2, 0.65, 1);
    pFin.position.set(s * 0.095, -0.02, 0.04);
    g.add(pFin);
  }

  // Delicate translucent dorsal fin riding along the koi's back
  const dFin = new THREE.Mesh(new THREE.CircleGeometry(0.072, 7), mFin);
  dFin.rotation.y = Math.PI / 2;
  dFin.scale.set(1.45, 0.45, 1);
  dFin.position.set(0, 0.072, -0.02);
  g.add(dFin);

  const midPivot = new THREE.Group();
  midPivot.position.z = -0.02;
  const mid = new THREE.Mesh(new THREE.SphereGeometry(0.098, 12, 10), mBody);
  mid.scale.set(0.78, 0.60, 1.48);
  mid.position.z = -0.10;
  midPivot.add(mid);

  const tailPivot = new THREE.Group();
  tailPivot.position.z = -0.19;
  for (const s of [-1, 1]) {
    const lobe = new THREE.Mesh(new THREE.CircleGeometry(0.105, 8), mFin);
    lobe.rotation.y = Math.PI / 2;
    lobe.scale.set(1.35, 0.42, 1);
    lobe.position.set(0, s * 0.032, -0.10);
    lobe.rotation.x = s * 0.32;
    tailPivot.add(lobe);
  }

  midPivot.add(tailPivot);
  g.add(midPivot);
  g.userData = { midPivot, tailPivot };
  return g;
}

const koiShadowMat = new THREE.MeshBasicMaterial({
  map: contactShadowTex,
  color: 0x0b2a2e,
  transparent: true,
  opacity: 0.46,
  depthWrite: false,
});

for (let i = 0; i < 6; i++) {
  const mesh = createKoiMesh(i);
  mesh.scale.setScalar(1.32);
  koiGroup.add(mesh);
  // Soft underwater shadow gliding across the pond pebbles beneath each koi!
  const shadow = new THREE.Mesh(contactShadowGeo, koiShadowMat);
  shadow.scale.set(0.38, 1, 0.72);
  koiGroup.add(shadow);
  const a = (i / 6) * Math.PI * 2;
  koiAgents.push({
    mesh,
    shadow,
    x: POND_CX + Math.cos(a) * 1.15,
    z: POND_CZ + Math.sin(a) * 0.75,
    heading: a + Math.PI / 2,
    tx: POND_CX - Math.cos(a) * 1.1,
    tz: POND_CZ - Math.sin(a) * 0.7,
    speed: 0.65,
    phase: i * 1.7,
    kickTimer: 0.8 + i * 0.25,
    kicking: i % 2 === 0,
  });
}

// ── 3D Food Pellets, Floating Hearts, Water Droplets & Daily Dewdrop Gift ─────
const fxParticles = [];
const fxGroup = new THREE.Group();
worldGroup.add(fxGroup);

let feedTarget = null;
let feedTimer = 0;

function spawnBurst(x, y, z, color, count, kind = 'sparkle') {
  const geo = kind === 'drop'
    ? new THREE.ConeGeometry(0.045, 0.12, 5)
    : new THREE.OctahedronGeometry(kind === 'heart' ? 0.085 : 0.06, 0);
  const mat = new THREE.MeshBasicMaterial({ color, transparent: true, opacity: 0.95 });
  for (let i = 0; i < count; i++) {
    const m = new THREE.Mesh(geo, mat.clone());
    const a = (i / count) * Math.PI * 2 + Math.random() * 0.5;
    m.position.set(
      x + (Math.random() - 0.5) * 0.45,
      y + (kind === 'drop' ? 1.15 + Math.random() * 0.5 : Math.random() * 0.2),
      z + (Math.random() - 0.5) * 0.45
    );
    fxGroup.add(m);
    fxParticles.push({
      mesh: m,
      vx: kind === 'drop' ? 0 : Math.cos(a) * (0.45 + Math.random() * 0.4),
      vy: kind === 'drop' ? -(1.4 + Math.random() * 0.5) : (0.95 + Math.random() * 0.75),
      vz: kind === 'drop' ? 0 : Math.sin(a) * (0.45 + Math.random() * 0.4),
      life: 0,
      maxLife: kind === 'drop' ? 0.85 : 1.25,
      kind,
    });
  }
}

function triggerFeedKoi(x = 0.0, z = -0.35) {
  feedTarget = new THREE.Vector2(x, z);
  feedTimer = 4.2;
  waterUniforms.uRippleCenter.value.set(x, z);
  waterUniforms.uRippleAge.value = 0.0;
  spawnBurst(x, 0.05, z, 0xe8a84a, 6, 'sparkle');
  if (state.showKitsune) directFoxTo(x * 0.65, 2.38, false);
  if (heroRoot.visible && heroAI.mode === 'IDLE') {
    heroAI.faceTargetYaw = Math.atan2(x - heroRoot.position.x, z - heroRoot.position.z);
  }
  showToast('🐟 ¡Los koi acuden a comer!');
}

// Daily Sanctuary Glowing Dewdrop Gift
const dailyGiftGroup = new THREE.Group();
const giftCore = new THREE.Mesh(
  new THREE.OctahedronGeometry(0.18, 1),
  new THREE.MeshStandardMaterial({ color: 0xfff5c0, emissive: 0xffd54f, emissiveIntensity: 1.6, roughness: 0.2 })
);
dailyGiftGroup.add(giftCore);
const giftRing = new THREE.Mesh(
  new THREE.TorusGeometry(0.28, 0.02, 6, 18),
  new THREE.MeshBasicMaterial({ color: 0xffe57f, transparent: true, opacity: 0.75 })
);
giftRing.rotation.x = Math.PI / 2;
dailyGiftGroup.add(giftRing);
dailyGiftGroup.position.set(-2.25, terrainHeight(-2.25, 1.85) + 0.36, 1.85);
dailyGiftGroup.name = 'dailyGift';
worldGroup.add(dailyGiftGroup);

// ── 3D Painted Watercolor Butterflies (Monarch, Golden Swallowtail & Rare Blue Morpho!) ─
const butterflies = [];
const butterflyGroup = new THREE.Group();
worldGroup.add(butterflyGroup);

function makeButterfly(kind) {
  const g = new THREE.Group();
  const wMat = new THREE.MeshBasicMaterial({
    map: butterflyTex[kind],
    alphaTest: 0.25,
    transparent: true,
    side: THREE.DoubleSide,
  });
  const wGeo = new THREE.PlaneGeometry(0.24, 0.24);
  const rightPivot = new THREE.Group();
  const rw = new THREE.Mesh(wGeo, wMat);
  rw.position.x = 0.11;
  rw.rotation.x = -Math.PI / 2;
  rightPivot.add(rw);
  const leftPivot = new THREE.Group();
  const lw = new THREE.Mesh(wGeo, wMat);
  lw.scale.x = -1;
  lw.position.x = -0.11;
  lw.rotation.x = -Math.PI / 2;
  leftPivot.add(lw);
  // Tiny dark ink body
  const body = new THREE.Mesh(new THREE.CapsuleGeometry(0.014, 0.09, 4, 6), new THREE.MeshBasicMaterial({ color: 0x3b281c }));
  body.rotation.x = Math.PI / 2;
  g.add(body, leftPivot, rightPivot);
  g.userData = { leftPivot, rightPivot };
  return g;
}

['MONARCH', 'YELLOW', 'MORPHO'].forEach((kind, i) => {
  const b = makeButterfly(kind);
  butterflyGroup.add(b);
  butterflies.push({
    mesh: b,
    isRare: i === 2,
    angle: i * 2.1,
    rad: 1.8 + i * 0.65,
    baseY: 1.35 + i * 0.3,
    speed: 0.42 + i * 0.09,
  });
});

// ── 3D Seasonal Petals / Snow / Fireflies ──────────────────────────────────────
const PETAL_COUNT = 55;
const petalMeshes = [];
const petalGroup = new THREE.Group();
worldGroup.add(petalGroup);
const petalGeo = new THREE.PlaneGeometry(0.11, 0.065);
const petalMat = new THREE.MeshBasicMaterial({ color: 0xffcde0, side: THREE.DoubleSide, transparent: true, opacity: 0.88 });
for (let i = 0; i < PETAL_COUNT; i++) {
  const m = new THREE.Mesh(petalGeo, petalMat);
  m.position.set((Math.random() - 0.5) * 11, 0.4 + Math.random() * 5.2, (Math.random() - 0.5) * 10);
  petalGroup.add(m);
  petalMeshes.push({ mesh: m, seed: Math.random() * 20, speed: 0.35 + Math.random() * 0.45 });
}

const fireflyGroup = new THREE.Group();
worldGroup.add(fireflyGroup);
const fireflies = [];
const ffGeo = new THREE.SphereGeometry(0.045, 5, 5);
const ffMat = new THREE.MeshBasicMaterial({ color: 0xfff3a8 });
for (let i = 0; i < 16; i++) {
  const m = new THREE.Mesh(ffGeo, ffMat);
  fireflyGroup.add(m);
  fireflies.push({ mesh: m, a: i * 0.9, r: 1.5 + (i % 4) * 0.9, y: 0.55 + (i % 5) * 0.38 });
}

// ── 3D Habit Plants Growing by Species & Level (1..14)! ────────────────────────
const plantsGroup = new THREE.Group();
worldGroup.add(plantsGroup);
const plantNodes = new Map();

function buildHabitPlant3D(h) {
  const g = new THREE.Group();
  const stage = h.stageIndex || 0; // 0..13
  const accent = new THREE.Color(h.color || 0x4caf50);
  const scale = 0.52 + Math.min(13, stage) * 0.055;

  // Artisanal Matte Japanese Stoneware Planter (warm stoneware glaze + mossy pebbles, no glaring white rim!)
  const potMat = matToon(0xffffff, { map: ceramicPotTex });
  const potBody = new THREE.Mesh(new THREE.CylinderGeometry(0.35, 0.26, 0.24, 16), potMat);
  potBody.position.y = 0.12;
  potBody.castShadow = true;
  potBody.receiveShadow = true;
  g.add(potBody);
  const potRim = new THREE.Mesh(new THREE.TorusGeometry(0.345, 0.026, 8, 18), matToon(0xc8b39a));
  potRim.rotation.x = Math.PI / 2;
  potRim.position.y = 0.235;
  g.add(potRim);
  const soil = new THREE.Mesh(new THREE.CircleGeometry(0.33, 14), matToon(0x634b38));
  soil.rotation.x = -Math.PI / 2;
  soil.position.y = 0.228;
  g.add(soil);
  // Tiny decorative mossy pebbles resting naturally on the planter soil
  [[-0.16, 0.12, 0.048], [0.18, -0.09, 0.042], [-0.08, -0.18, 0.036]].forEach(([px, pz, pr]) => {
    const peb = new THREE.Mesh(new THREE.SphereGeometry(pr, 7, 5), steppingStoneMat);
    peb.scale.set(1.2, 0.65, 1.0);
    peb.position.set(px, 0.238, pz);
    g.add(peb);
  });
  // Soft watercolor contact shadow under the planter
  const potAo = new THREE.Mesh(contactShadowGeo, contactShadowMat);
  potAo.scale.set(1.04, 1, 1.04);
  potAo.position.y = 0.015;
  g.add(potAo);

  // Selection ring
  if (h.id === state.selectedHabitId) {
    const ring = new THREE.Mesh(
      new THREE.RingGeometry(0.42, 0.49, 28),
      new THREE.MeshBasicMaterial({ color: 0xfff3ad, transparent: true, opacity: 0.85, side: THREE.DoubleSide })
    );
    ring.rotation.x = -Math.PI / 2;
    ring.position.y = 0.028;
    g.add(ring);
  }

  // Lift plant stems cleanly out of the ceramic pot rim!
  const plantContent = new THREE.Group();
  plantContent.position.y = 0.21;
  g.add(plantContent);

  const sp = h.species || 'CLASSIC';
  if (stage <= 1) {
    // Charming 3-leaf baby Ghibli sprout with gentle curved stem & tiny center bud!
    const stem = new THREE.Mesh(new THREE.CylinderGeometry(0.028, 0.038, 0.30, 8), matFlat(0x63ab4a));
    stem.position.y = 0.15;
    plantContent.add(stem);
    [[-1, 0.13, 0.27, 0.135, 0.38], [1, -0.12, 0.25, 0.12, -0.45], [0.2, 0.04, 0.32, 0.085, 0.15]].forEach(([s, lx, ly, lr, rz], idx) => {
      const lf = new THREE.Mesh(new THREE.SphereGeometry(lr, 10, 8), matFlat(idx === 2 ? 0xa4dc6c : 0x82c95a));
      lf.scale.set(1.42, 0.34, 0.78);
      lf.position.set(s * 0.11, ly, idx === 2 ? 0.06 : 0);
      lf.rotation.set(idx === 2 ? 0.35 : 0, idx * 0.8, rz);
      plantContent.add(lf);
    });
  } else if (sp === 'BAMBOO') {
    const bamMat = matToon(0xffffff, { map: bambooTex });
    const miniFanGeo = new THREE.PlaneGeometry(0.55 * scale, 0.50 * scale);
    const poles = stage >= 7 ? 4 : 3;
    for (let i = 0; i < poles; i++) {
      const ph = (0.72 + (i % 2) * 0.30) * scale;
      const pole = new THREE.Mesh(new THREE.CylinderGeometry(0.042, 0.052, ph, 10), bamMat);
      pole.position.set((i - (poles - 1) / 2) * 0.12, ph / 2, (i % 2 - 0.5) * 0.09);
      pole.castShadow = true;
      plantContent.add(pole);
      for (let l = 0; l < 2; l++) {
        const la = l * 2.4 + i;
        const fan = new THREE.Mesh(miniFanGeo, bambooFanMat);
        fan.position.set(pole.position.x + Math.cos(la) * 0.10, ph * (0.78 + l * 0.14), pole.position.z + Math.sin(la) * 0.10);
        fan.rotation.set(0.25, la, 0.2);
        plantContent.add(fan);
      }
    }
  } else if (sp === 'BONSAI') {
    const trunk = new THREE.Mesh(new THREE.CylinderGeometry(0.065, 0.11, 0.58 * scale, 10), trunkMat);
    trunk.position.y = 0.29 * scale;
    trunk.rotation.z = 0.16;
    trunk.castShadow = true;
    plantContent.add(trunk);
    [[0.18, 0.62, 0.05, 0.34], [-0.18, 0.48, -0.08, 0.26], [0.02, 0.76, -0.05, 0.28]].forEach(([x, y, z, r], i) => {
      plantContent.add(buildGhibliCanopyCluster(x * scale, y * scale, z * scale, r * scale, oakLeafCardMat, 7, 80 + i));
    });
  } else if (sp === 'SUNFLOWER') {
    const stem = new THREE.Mesh(new THREE.CylinderGeometry(0.042, 0.055, 0.80 * scale, 10), matFlat(0x5ca34b));
    stem.position.y = 0.40 * scale;
    stem.castShadow = true;
    plantContent.add(stem);
    for (const s of [-1, 1]) {
      const sl = new THREE.Mesh(new THREE.SphereGeometry(0.145 * scale, 8, 6), matFlat(0x74bd58));
      sl.scale.set(1.45, 0.28, 0.82);
      sl.position.set(s * 0.15 * scale, 0.36 * scale, 0.03);
      sl.rotation.set(0.25, 0, -s * 0.55);
      plantContent.add(sl);
    }
    const headG = new THREE.Group();
    headG.position.set(0, 0.82 * scale, 0.04);
    headG.rotation.x = 0.40;
    // Warm honey-amber sunflower center + golden seed ring
    const disc = new THREE.Mesh(new THREE.CylinderGeometry(0.20 * scale, 0.20 * scale, 0.07, 16), matToon(0x8a5b32));
    disc.rotation.x = Math.PI / 2;
    headG.add(disc);
    const seedCore = new THREE.Mesh(new THREE.CylinderGeometry(0.12 * scale, 0.12 * scale, 0.08, 12), matToon(0xb87e3c));
    seedCore.rotation.x = Math.PI / 2;
    headG.add(seedCore);
    const pMat = matFlat(0xffd43b);
    for (let p = 0; p < 12; p++) {
      const a = (p / 12) * Math.PI * 2;
      const pet = new THREE.Mesh(new THREE.SphereGeometry(0.085 * scale, 7, 5), pMat);
      pet.scale.set(1.5, 0.55, 0.32);
      pet.position.set(Math.cos(a) * 0.25 * scale, Math.sin(a) * 0.25 * scale, -0.01);
      pet.rotation.z = a;
      headG.add(pet);
    }
    plantContent.add(headG);
  } else if (sp === 'LAVENDER') {
    for (let i = -2; i <= 2; i++) {
      const sh = (0.58 + (2 - Math.abs(i)) * 0.13) * scale;
      const st = new THREE.Mesh(new THREE.CylinderGeometry(0.022, 0.03, sh, 6), matFlat(0x659958));
      st.position.set(i * 0.08, sh / 2, (i % 2) * 0.06);
      st.rotation.z = -i * 0.12;
      plantContent.add(st);
      const spk = new THREE.Mesh(new THREE.CapsuleGeometry(0.052 * scale, 0.19 * scale, 5, 8), matFlat(0xa47ad9));
      spk.position.set(st.position.x * 1.15, sh + 0.05, st.position.z);
      spk.rotation.z = -i * 0.12;
      plantContent.add(spk);
    }
  } else {
    const leafM = sp === 'SAKURA' ? seasonalSakuraCardMat : shrubLeafCardMat;
    plantContent.add(buildGhibliCanopyCluster(0, 0.36 * scale, 0, 0.44 * scale, leafM, 8, h.id % 19));
    if (stage >= 5) {
      const blossomCol = sp === 'CAMELLIA' ? 0xe85d75 : sp === 'SAKURA' ? 0xffe4ee : accent;
      const bMat = matFlat(blossomCol);
      const count = stage >= 9 ? 7 : 4;
      for (let b = 0; b < count; b++) {
        const a = (b / count) * Math.PI * 2;
        const fl = new THREE.Mesh(new THREE.SphereGeometry(0.082 * scale, 7, 6), bMat);
        fl.position.set(Math.cos(a) * 0.30 * scale, (0.40 + (b % 2) * 0.16) * scale, Math.sin(a) * 0.30 * scale);
        plantContent.add(fl);
      }
    }
  }

  // Level 6+: miniature 5-petal watercolor companion flowers blooming on the soil!
  if (stage >= 5) {
    const petMat = matFlat(accent);
    const cenMat = matFlat(0xffe57f);
    for (let b = 0; b < 3; b++) {
      const a = (b / 3) * Math.PI * 2 + 0.5;
      const fg = new THREE.Group();
      fg.position.set(Math.cos(a) * 0.22, 0.035, Math.sin(a) * 0.22);
      for (let p = 0; p < 5; p++) {
        const pa = (p / 5) * Math.PI * 2;
        const pm = new THREE.Mesh(new THREE.SphereGeometry(0.028, 5, 4), petMat);
        pm.scale.set(1.1, 0.45, 1.1);
        pm.position.set(Math.cos(pa) * 0.032, 0, Math.sin(pa) * 0.032);
        fg.add(pm);
      }
      const cm = new THREE.Mesh(new THREE.SphereGeometry(0.022, 5, 4), cenMat);
      cm.position.y = 0.008;
      fg.add(cm);
      plantContent.add(fg);
    }
  }
  // Level 13-14 (GOLDEN / STARRY): radiant floating 3D halo ring!
  if (stage >= 12) {
    const halo = new THREE.Mesh(
      new THREE.TorusGeometry(0.44 * scale, 0.024, 6, 22),
      new THREE.MeshBasicMaterial({ color: stage === 13 ? 0xd8c2ff : 0xffe57f, transparent: true, opacity: 0.85 })
    );
    halo.rotation.x = Math.PI / 2;
    halo.position.y = 0.72 * scale;
    plantContent.add(halo);
  }

  g.userData = { habitId: h.id, bounce: 0 };
  return g;
}

function rebuildHabitPlants() {
  while (plantsGroup.children.length) plantsGroup.remove(plantsGroup.children[0]);
  plantNodes.clear();
  for (let i = billboardFoliage.length - 1; i >= 0; i--) {
    let p = billboardFoliage[i].mesh.parent;
    while (p && p !== scene) p = p.parent;
    if (p !== scene) billboardFoliage.splice(i, 1);
  }
  const list = state.habits || [];
  if (!list.length) return;

  // Arrange habits along a graceful sunny semicircle on the front lawn
  const n = list.length;
  list.forEach((h, i) => {
    const frac = n === 1 ? 0.5 : i / (n - 1);
    const angle = THREE.MathUtils.lerp(Math.PI * 0.78, Math.PI * 0.22, frac);
    const rad = 3.65 + (i % 2) * 0.42;
    const x = Math.cos(angle) * rad;
    const z = Math.sin(angle) * rad + 0.25;
    const plant = buildHabitPlant3D(h);
    plant.position.set(x, terrainHeight(x, z) - 0.02, z);
    plant.name = `habit:${h.id}`;
    plantsGroup.add(plant);
    plantNodes.set(h.id, plant);
  });
}

// ── Dynamic Atmosphere / Season / Time-of-Day Update ───────────────────────────
function applyAtmosphere() {
  const isNight = state.backdrop === 'NIGHT';
  const isSunset = state.backdrop === 'SUNSET';
  const isDawn = state.backdrop === 'DAWN';

  // Sky dome, 3-layer mountain palette, pastel clouds & pond moon reflection!
  if (isNight) {
    skyUniforms.uTopColor.value.setHex(0x0b1533);
    skyUniforms.uMidColor.value.setHex(0x182e5c);
    skyUniforms.uBotColor.value.setHex(0x263f6b);
    skyUniforms.uSunColor.value.setHex(0xfff7dc);
    skyUniforms.uMtnFar.value.setHex(0x1c3158);
    skyUniforms.uMtnMid.value.setHex(0x16294a);
    skyUniforms.uMtnNear.value.setHex(0x11223b);
    skyUniforms.uNightMix.value = 1.0;
    cloudUniforms.uTopCol.value.setHex(0x526b96);
    cloudUniforms.uMidCol.value.setHex(0x374c75);
    cloudUniforms.uBotCol.value.setHex(0x1f2f50);
    scene.fog.color.setHex(0x1a2d50);
    hemiLight.color.setHex(0x88a8e8);
    hemiLight.groundColor.setHex(0x243836);
    hemiLight.intensity = 0.78;
    sunLight.color.setHex(0xc8deff);
    sunLight.intensity = 0.65;
    waterUniforms.uDeepColor.value.setHex(0x112c4d);
    waterUniforms.uShallowColor.value.setHex(0x2a5478);
    waterUniforms.uMoonMix.value = 1.0;
  } else if (isSunset) {
    skyUniforms.uTopColor.value.setHex(0x5c508a);
    skyUniforms.uMidColor.value.setHex(0xea8f6a);
    skyUniforms.uBotColor.value.setHex(0xffd99e);
    skyUniforms.uSunColor.value.setHex(0xffd280);
    skyUniforms.uMtnFar.value.setHex(0x8a6d8c);
    skyUniforms.uMtnMid.value.setHex(0x6e5c70);
    skyUniforms.uMtnNear.value.setHex(0x4e524a);
    skyUniforms.uNightMix.value = 0.15;
    cloudUniforms.uTopCol.value.setHex(0xfff0d4);
    cloudUniforms.uMidCol.value.setHex(0xf7b99c);
    cloudUniforms.uBotCol.value.setHex(0x9c789a);
    scene.fog.color.setHex(0xf2b894);
    hemiLight.color.setHex(0xffd6b8);
    hemiLight.groundColor.setHex(0x665848);
    hemiLight.intensity = 0.98;
    sunLight.color.setHex(0xffbd75);
    sunLight.intensity = 1.25;
    waterUniforms.uDeepColor.value.setHex(0x3b6375);
    waterUniforms.uShallowColor.value.setHex(0xa8a894);
    waterUniforms.uMoonMix.value = 0.25;
  } else if (isDawn) {
    skyUniforms.uTopColor.value.setHex(0x7ca6d8);
    skyUniforms.uMidColor.value.setHex(0xf6c3ba);
    skyUniforms.uBotColor.value.setHex(0xfff1d6);
    skyUniforms.uSunColor.value.setHex(0xffe6ba);
    skyUniforms.uMtnFar.value.setHex(0x92a4bf);
    skyUniforms.uMtnMid.value.setHex(0x72928c);
    skyUniforms.uMtnNear.value.setHex(0x527d62);
    skyUniforms.uNightMix.value = 0.0;
    cloudUniforms.uTopCol.value.setHex(0xfffaf2);
    cloudUniforms.uMidCol.value.setHex(0xfce0d8);
    cloudUniforms.uBotCol.value.setHex(0xc8cce0);
    scene.fog.color.setHex(0xf6dcd0);
    hemiLight.color.setHex(0xffe8dd);
    hemiLight.groundColor.setHex(0x688862);
    hemiLight.intensity = 1.05;
    sunLight.color.setHex(0xffdfb8);
    sunLight.intensity = 1.15;
    waterUniforms.uDeepColor.value.setHex(0x367580);
    waterUniforms.uShallowColor.value.setHex(0x88cbc8);
    waterUniforms.uMoonMix.value = 0.0;
  } else {
    // Exact Studio Ghibli cerulean-azure sky, pastel lavender-shadow clouds & 3-layer misty forest mountains!
    skyUniforms.uTopColor.value.setHex(state.season === 'WINTER' ? 0x7cb0d8 : 0x4ea2dc);
    skyUniforms.uMidColor.value.setHex(state.season === 'AUTUMN' ? 0xdde8e0 : 0xbce6ec);
    skyUniforms.uBotColor.value.setHex(0xf4f8ea);
    skyUniforms.uSunColor.value.setHex(0xfffbe2);
    skyUniforms.uMtnFar.value.setHex(state.season === 'WINTER' ? 0x9ab9cf : state.season === 'AUTUMN' ? 0x9aa896 : 0x7caac2);
    skyUniforms.uMtnMid.value.setHex(state.season === 'WINTER' ? 0x7fa0b5 : state.season === 'AUTUMN' ? 0x8a875e : 0x5c9484);
    skyUniforms.uMtnNear.value.setHex(state.season === 'WINTER' ? 0x6c8ca0 : state.season === 'AUTUMN' ? 0x766c44 : 0x477d5c);
    skyUniforms.uNightMix.value = 0.0;
    cloudUniforms.uTopCol.value.setHex(0xfffef8);
    cloudUniforms.uMidCol.value.setHex(0xf8efe2);
    cloudUniforms.uBotCol.value.setHex(0xc2d4e6);
    scene.fog.color.setHex(state.season === 'WINTER' ? 0xdcebf4 : 0xd9f0ec);
    hemiLight.color.setHex(0xf2fcff);
    hemiLight.groundColor.setHex(0x84ad6c);
    hemiLight.intensity = 1.18;
    sunLight.color.setHex(0xfff9ea);
    sunLight.intensity = 1.15;
    waterUniforms.uDeepColor.value.setHex(0x3f8f90);
    waterUniforms.uShallowColor.value.setHex(0x7fc9bf);
    waterUniforms.uMoonMix.value = 0.0;
  }

  // Seasonal painted island terrain + Ghibli leaf-cluster card canopies!
  paintTerrainBySeason(state.season);
  const sakuraKind = state.season === 'AUTUMN' ? 'AUTUMN' : state.season === 'WINTER' ? 'WINTER' : state.season === 'SUMMER' ? 'OAK' : 'SAKURA';
  seasonalSakuraCardMat.map = getLeafCardTex(sakuraKind);
  seasonalSakuraCardMat.needsUpdate = true;
  oakLeafCardMat.map = getLeafCardTex(state.season === 'AUTUMN' ? 'AUTUMN' : state.season === 'WINTER' ? 'WINTER' : 'OAK');
  oakLeafCardMat.needsUpdate = true;
  shrubLeafCardMat.map = getLeafCardTex(state.season === 'AUTUMN' ? 'AUTUMN' : state.season === 'WINTER' ? 'WINTER' : 'SHRUB');
  shrubLeafCardMat.needsUpdate = true;

  if (islandRimMat) {
    islandRimMat.color.setHex(
      state.season === 'AUTUMN' ? 0xa89b54 : state.season === 'WINTER' ? 0xd4e5f0 : 0x8bb568
    );
  }
  rockShaderUniforms.uNightDim.value = isNight ? 0.56 : isSunset ? 0.94 : 1.0;
  waterfallUniforms.uNightDim.value = isNight ? 0.52 : isSunset ? 0.95 : 1.0;
  rockShaderUniforms.uMossTop.value.setHex(
    state.season === 'AUTUMN' ? 0xb59a48 : state.season === 'WINTER' ? 0xe4eff6 : 0x8bc056
  );
  rockShaderUniforms.uMossMid.value.setHex(
    state.season === 'AUTUMN' ? 0x7c7838 : state.season === 'WINTER' ? 0xb8cfde : 0x5b9446
  );
  foliageShadeMats.forEach(({ mat, sourceMat }) => {
    mat.map = sourceMat.map;
    mat.needsUpdate = true;
  });
  grassTuftMat.color.setHex(
    state.season === 'AUTUMN' ? 0xe0cc88 : state.season === 'WINTER' ? 0xe8f3fa : 0xffffff
  );
  komorebiGroup.visible = !isNight && !state.zenRain;
  waterUniforms.uSkyReflect.value.copy(skyUniforms.uMidColor.value);

  // Petal / leaf / snow particle tint
  if (state.season === 'AUTUMN') petalMat.color.setHex(0xe86b35);
  else if (state.season === 'WINTER') petalMat.color.setHex(0xffffff);
  else if (state.season === 'SUMMER') petalMat.color.setHex(0xfff6b8);
  else petalMat.color.setHex(0xffcde0);

  // Lantern & visibility flags
  const lit = lanternManualLit !== null ? lanternManualLit : (isNight || isSunset);
  if (lanternLight) lanternLight.intensity = lit ? (isNight ? 3.2 : 1.8) : 0.0;
  if (lanternCoreMat) lanternCoreMat.emissiveIntensity = lit ? 1.8 : 0.08;

  foxRoot.visible = state.showKitsune;
  syncHeroAvatar(state.showHero, state.heroAvatar);
  ducklingsGroup.visible = state.showDucklings;
  frogGroup.visible = state.showFrog;
  lilyPads.forEach((p) => (p.visible = state.showFrog));
  cairnGroup.visible = state.showCairn;
  floatingLantern.visible = state.showFloatingLantern || state.dailyEvent === 'LANTERN_FESTIVAL';
  butterflyGroup.visible = state.showButterflies && state.season !== 'WINTER' && !state.zenRain;
  fireflyGroup.visible = isNight || state.allDoneToday;
  dailyGiftGroup.visible = state.dailyGiftAvailable;

  lotuses.forEach((l, i) => (l.visible = i < state.lotusCount));
  koiAgents.forEach((k, i) => {
    const vis = i < state.koiCount;
    k.mesh.visible = vis;
    if (k.shadow) k.shadow.visible = vis;
  });
  butterflies.forEach((b) => {
    b.mesh.visible = !b.isRare || state.dailyEvent === 'BLUE_MORPHO';
  });
}

// ── Tap Raycasting (distinguishes clean tap from 360° camera drag!) ────────────
const raycaster = new THREE.Raycaster();
const pointer = new THREE.Vector2();
let downPos = null;
let downTime = 0;

renderer.domElement.addEventListener('pointerdown', (e) => {
  downPos = { x: e.clientX, y: e.clientY };
  downTime = performance.now();
});

renderer.domElement.addEventListener('pointerup', (e) => {
  if (!downPos) return;
  const dist = Math.hypot(e.clientX - downPos.x, e.clientY - downPos.y);
  const dt = performance.now() - downTime;
  downPos = null;
  if (dist > 14 || dt > 420) return; // Was an orbit camera drag, not a tap!

  const rect = renderer.domElement.getBoundingClientRect();
  pointer.x = ((e.clientX - rect.left) / rect.width) * 2 - 1;
  pointer.y = -((e.clientY - rect.top) / rect.height) * 2 + 1;
  raycaster.setFromCamera(pointer, camera);

  // 1. Check Daily Gift tap
  if (dailyGiftGroup.visible && raycaster.intersectObject(dailyGiftGroup, true).length > 0) {
    spawnBurst(dailyGiftGroup.position.x, dailyGiftGroup.position.y, dailyGiftGroup.position.z, 0xffe57f, 14, 'sparkle');
    state.dailyGiftAvailable = false;
    dailyGiftGroup.visible = false;
    if (window.AndroidGarden?.onCollectDailyGift) window.AndroidGarden.onCollectDailyGift();
    showToast('✨ ¡Regalo diario recogido! +12 vínculo');
    return;
  }

  // 2. Check 3D Hero tap (Wave greeting + particles + toast without leaving Garden!)
  if (heroRoot.visible && raycaster.intersectObject(heroRoot, true).length > 0) {
    triggerHeroWave();
    return;
  }

  // 3. Check 3D Fox tap (Pet!)
  if (foxRoot.visible && raycaster.intersectObject(foxRoot, true).length > 0) {
    triggerPetFox();
    if (window.AndroidGarden?.onCareInteraction) window.AndroidGarden.onCareInteraction();
    return;
  }

  // 3. Check 3D Habit Plants tap
  const plantHits = raycaster.intersectObjects(plantsGroup.children, true);
  if (plantHits.length > 0) {
    let obj = plantHits[0].object;
    while (obj && obj.parent !== plantsGroup) obj = obj.parent;
    if (obj && obj.userData?.habitId != null) {
      const hid = obj.userData.habitId;
      state.selectedHabitId = hid;
      rebuildHabitPlants();
      if (window.AndroidGarden?.onSelectHabit) window.AndroidGarden.onSelectHabit(String(hid));
      return;
    }
  }

  // 4. Check Frog tap
  if (frogGroup.visible && raycaster.intersectObject(frogGroup, true).length > 0) {
    triggerFrogJump();
    if (window.AndroidGarden?.onCareInteraction) window.AndroidGarden.onCareInteraction();
    showToast('🐸 ¡Croac! La rana salta de nenúfar');
    return;
  }

  // 5. Check Stone Lantern toggle
  if (raycaster.intersectObject(lanternGroup, true).length > 0) {
    const currentlyLit = lanternManualLit !== null ? lanternManualLit : (state.backdrop === 'NIGHT' || state.backdrop === 'SUNSET');
    lanternManualLit = !currentlyLit;
    applyAtmosphere();
    showToast(lanternManualLit ? '🏮 Linterna Tōrō encendida' : '🏮 Linterna apagada');
    return;
  }

  // 6. Check Pond Water tap -> ripple + koi converge!
  const pondHits = raycaster.intersectObject(pondWater, false);
  if (pondHits.length > 0) {
    const pt = pondHits[0].point;
    triggerFeedKoi(pt.x, pt.z);
    if (window.AndroidGarden?.onCareInteraction) window.AndroidGarden.onCareInteraction();
    return;
  }

  // 7. Check Ground tap -> call 3D Fox right over!
  const groundHits = raycaster.intersectObject(islandTop, false);
  if (groundHits.length > 0 && foxRoot.visible) {
    const pt = groundHits[0].point;
    directFoxTo(pt.x, pt.z, false);
    showToast(`🦊 ${state.companionName} corre hacia ahí`);
  }
});

function triggerPetFox() {
  foxAI.mode = 'HAPPY';
  foxAI.happyTimer = 1.85;
  foxAI.happyPhase = 0;
  foxAI.nav.path = [];
  foxAI.reservedNodeIdx = -1;
  foxAI.happyBaseYaw = Math.atan2(camera.position.x - foxRoot.position.x, camera.position.z - foxRoot.position.z);
  foxAI.faceTargetYaw = foxAI.happyBaseYaw;
  fadeFoxAction('Survey', 0.15);
  spawnBurst(foxRoot.position.x, foxRoot.position.y + 0.65, foxRoot.position.z, 0xff7aa2, 10, 'heart');
  showToast(`💖 ${state.companionName} salta feliz contigo`);
  // Warm companion reaction: if Hero is idle nearby, Hero turns and waves gently!
  if (
    heroRoot.visible &&
    heroAI.mode === 'IDLE' &&
    Math.hypot(heroRoot.position.x - foxRoot.position.x, heroRoot.position.z - foxRoot.position.z) < 3.0
  ) {
    triggerHeroWave(false, foxRoot.position);
  }
}

function triggerBreeze() {
  spawnBurst(-2.4, 2.5, -1.5, state.season === 'AUTUMN' ? 0xe86b35 : state.season === 'WINTER' ? 0xffffff : 0xffb7ce, 16, 'sparkle');
  if (foxRoot.visible && foxAI.mode === 'IDLE') triggerPetFox();
  if (heroRoot.visible && heroAI.mode === 'IDLE') {
    heroAI.timer = Math.max(heroAI.timer, 2.2);
    heroAI.faceTargetYaw = Math.atan2(-2.4 - heroRoot.position.x, -1.5 - heroRoot.position.z);
  }
  showToast('🌸 Brisa serena recorre tu santuario 3D');
}

// ── External Kotlin Bridge API ─────────────────────────────────────────────────
window.updateGardenState = function (jsonStr) {
  try {
    const next = typeof jsonStr === 'string' ? JSON.parse(jsonStr) : jsonStr;
    const structChanged = next.structure !== state.structure;
    Object.assign(state, next);
    if (structChanged) rebuildStructure();
    rebuildHabitPlants();
    applyAtmosphere();
  } catch (e) {
    console.error('updateGardenState error:', e);
  }
};

window.triggerGardenAction = function (action, habitId) {
  if (action === 'FEED_KOI') {
    triggerFeedKoi(0.0, -0.35);
  } else if (action === 'PET_COMPANION') {
    triggerPetFox();
  } else if (action === 'BREEZE_CHIME') {
    triggerBreeze();
  } else if (action === 'COLLECT_GIFT') {
    spawnBurst(dailyGiftGroup.position.x, dailyGiftGroup.position.y, dailyGiftGroup.position.z, 0xffe57f, 14, 'sparkle');
    state.dailyGiftAvailable = false;
    dailyGiftGroup.visible = false;
    showToast('✨ ¡Regalo diario recogido! +12 vínculo');
  } else if (action === 'WATER_PLANT' && habitId != null) {
    const node = plantNodes.get(Number(habitId));
    if (node) {
      node.userData.bounce = 1.0;
      spawnBurst(node.position.x, node.position.y + 0.25, node.position.z, 0x7fd8ff, 12, 'drop');
      spawnBurst(node.position.x, node.position.y + 0.45, node.position.z, 0xffe57f, 8, 'sparkle');
      if (foxRoot.visible) directFoxTo(node.position.x * 0.78, node.position.z - 0.65, true);
      if (heroRoot.visible) triggerHeroCelebrate(node.position);
    }
  } else if (action === 'RESET_CAMERA') {
    camera.position.set(0.25, 4.75, 10.65);
    controls.target.set(0.0, 0.90, -0.35);
  }
};

window.disposeGardenScene = function () {
  try {
    heroAvatarCtrl?.dispose();
    heroAvatarCtrl = null;
  } catch (_) {}
};

// ── Main 60fps Animation Loop ──────────────────────────────────────────────────
const clock = new THREE.Clock();
let simTime = 0;

function animate() {
  requestAnimationFrame(animate);
  const dt = Math.min(clock.getDelta(), 0.05);
  simTime += dt;

  skyUniforms.uTime.value = simTime;
  waterUniforms.uTime.value = simTime;
  waterfallUniforms.uTime.value = simTime;
  waterUniforms.uRippleAge.value = Math.min(10.0, waterUniforms.uRippleAge.value + dt);
  waterfallSplashMeshes.forEach((w) => {
    const cyc = (simTime * 0.95 + w.phase) % 1.0;
    const sc = 0.65 + cyc * 1.35;
    w.mesh.scale.set(sc, sc, 1);
    w.mesh.material.opacity = (1.0 - cyc) * 0.68;
  });

  // 1. Update 3D Skeletal Animated Fox AI & Living 3D Hero AI via deadlock-free garden_nav.js
  if (socialCooldown > 0) socialCooldown = Math.max(0, socialCooldown - dt);
  const dynObstacles = getDynamicObstacles();

  // Spontaneous cozy Hero <-> Fox greeting when passing close on the front promenade
  if (
    shouldTriggerSocialGreeting({
      heroVisible: heroRoot.visible && Boolean(heroAvatarCtrl),
      foxVisible: foxRoot.visible,
      heroPos: heroRoot.position,
      foxPos: foxRoot.position,
      heroMode: heroAI.mode,
      foxMode: foxAI.mode,
      socialCooldown,
    })
  ) {
    triggerHeroFoxGreeting();
  }

  const smoothTurnTo = (obj, yaw, rate) => {
    const q = new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(0, 1, 0), yaw);
    obj.quaternion.slerp(q, Math.min(1, dt * rate));
  };

  if (foxMixer) foxMixer.update(dt);
  if (foxRoot.visible) {
    if (foxAI.mode === 'HAPPY' || foxAI.mode === 'SOCIAL') {
      const isSocial = foxAI.mode === 'SOCIAL';
      foxAI.happyTimer -= dt;
      foxAI.happyPhase += dt * (isSocial ? 5.8 : 7.0);
      const baseY = foxGroundHeight(foxRoot.position.x, foxRoot.position.z);
      const hopH = isSocial ? 0.16 : 0.26;
      foxRoot.position.y = baseY + Math.abs(Math.sin(foxAI.happyPhase)) * hopH;
      const swayYaw = foxAI.happyBaseYaw + Math.sin(foxAI.happyPhase * 0.7) * (isSocial ? 0.18 : 0.26);
      smoothTurnTo(foxRoot, swayYaw, 6.5);
      if (foxAI.happyTimer <= 0) {
        foxAI.mode = 'IDLE';
        foxAI.timer = isSocial ? 0.45 : 3.2;
        foxAI.faceTargetYaw = null;
        foxRoot.position.y = baseY;
      }
    } else if (foxAI.mode === 'WALK' || foxAI.mode === 'RUN') {
      foxAI.nav.x = foxRoot.position.x;
      foxAI.nav.z = foxRoot.position.z;
      const finalWp = foxAI.nav.path[foxAI.nav.path.length - 1];
      const totalRem = finalWp ? Math.hypot(finalWp.x - foxAI.nav.x, finalWp.z - foxAI.nav.z) : 0;
      if (foxAI.mode === 'RUN' && totalRem < 1.15) {
        foxAI.mode = 'WALK';
        fadeFoxAction('Walk', 0.24);
      }
      const speed = foxAI.mode === 'RUN' ? 2.10 : 1.05;
      const res = stepAgentMotion(foxAI.nav, dt, {
        speed,
        dynamicObstacles: dynObstacles,
        otherPos: heroRoot.visible ? { x: heroRoot.position.x, z: heroRoot.position.z } : null,
        arriveRadius: 0.22,
      });
      foxRoot.position.set(res.x, foxGroundHeight(res.x, res.z), res.z);
      if (res.desiredYaw !== null) {
        smoothTurnTo(foxRoot, res.desiredYaw, 7.2);
      }
      if (res.arrived || res.stalled) {
        foxAI.nodeIdx = nearestPromenadeNode(res.x, res.z, dynObstacles);
        foxAI.reservedNodeIdx = -1;
        foxAI.mode = 'IDLE';
        foxAI.timer = res.stalled ? 1.8 + Math.random() * 1.2 : 3.6 + Math.random() * 2.4;
        fadeFoxAction('Survey', 0.30);
      }
    } else {
      foxAI.timer -= dt;
      foxRoot.position.y = foxGroundHeight(foxRoot.position.x, foxRoot.position.z);
      if (foxAI.faceTargetYaw !== null) {
        smoothTurnTo(foxRoot, foxAI.faceTargetYaw, 5.0);
      }
      if (foxAI.timer <= 0) {
        const otherPos = heroRoot.visible ? { x: heroRoot.position.x, z: heroRoot.position.z } : null;
        const nextIdx = pickScenicNode(foxRoot.position, otherPos, foxAI.nodeIdx, {
          dynamicObstacles: dynObstacles,
          reservedNodeIdx: heroAI.reservedNodeIdx,
          divergeFromPos: foxAI.pendingDiverge ? otherPos : null,
        });
        foxAI.pendingDiverge = false;
        directFoxToPromenadeNode(nextIdx);
      }
    }
  }

  // 1b. Update Living 3D Hero Avatar AI & Skeletal Animation (Fault-Isolated!)
  if (heroRoot.visible && heroAvatarCtrl) {
    try {
      heroAvatarCtrl.update(dt);
      if (heroAI.mode === 'EMOTE' || heroAI.mode === 'SOCIAL') {
        const isSocial = heroAI.mode === 'SOCIAL';
        heroAI.emoteTimer -= dt;
        heroRoot.position.y = foxGroundHeight(heroRoot.position.x, heroRoot.position.z);
        if (heroAI.faceTargetYaw !== null) {
          smoothTurnTo(heroRoot, heroAI.faceTargetYaw, 7.0);
        }
        if (heroAI.emoteTimer <= 0) {
          heroAI.mode = 'IDLE';
          heroAI.timer = isSocial ? 0.65 : 4.0 + Math.random() * 2.4;
          heroAI.faceTargetYaw = null;
          heroAvatarCtrl.setMode('IDLE');
        }
      } else if (heroAI.mode === 'WALK') {
        heroAI.nav.x = heroRoot.position.x;
        heroAI.nav.z = heroRoot.position.z;
        const res = stepAgentMotion(heroAI.nav, dt, {
          speed: 0.78,
          dynamicObstacles: dynObstacles,
          otherPos: foxRoot.visible ? { x: foxRoot.position.x, z: foxRoot.position.z } : null,
          arriveRadius: 0.22,
        });
        heroRoot.position.set(res.x, foxGroundHeight(res.x, res.z), res.z);
        if (res.desiredYaw !== null) {
          smoothTurnTo(heroRoot, res.desiredYaw, 6.0);
        }
        if (res.arrived || res.stalled) {
          heroAI.nodeIdx = nearestPromenadeNode(res.x, res.z, dynObstacles);
          heroAI.reservedNodeIdx = -1;
          heroAI.mode = 'IDLE';
          heroAI.timer = res.stalled ? 2.0 + Math.random() * 1.4 : 4.2 + Math.random() * 2.8;
          heroAvatarCtrl.setMode('IDLE');
        }
      } else {
        heroAI.timer -= dt;
        heroRoot.position.y = foxGroundHeight(heroRoot.position.x, heroRoot.position.z);
        if (heroAI.faceTargetYaw !== null) {
          smoothTurnTo(heroRoot, heroAI.faceTargetYaw, 4.8);
        }
        if (heroAI.timer <= 0) {
          const otherPos = foxRoot.visible ? { x: foxRoot.position.x, z: foxRoot.position.z } : null;
          const nextIdx = pickScenicNode(heroRoot.position, otherPos, heroAI.nodeIdx, {
            dynamicObstacles: dynObstacles,
            reservedNodeIdx: foxAI.reservedNodeIdx,
            divergeFromPos: heroAI.pendingDiverge ? otherPos : null,
          });
          heroAI.pendingDiverge = false;
          directHeroToPromenadeNode(nextIdx);
        }
      }
    } catch (err) {
      heroInitFailed = true;
      heroRoot.visible = false;
      console.error('Hero 3D update error (isolated):', err);
    }
  }

  // 2. Update 3D Articulated Koi Fish
  if (feedTimer > 0) {
    feedTimer -= dt;
    if (feedTimer <= 0) feedTarget = null;
  }
  koiAgents.forEach((k, idx) => {
    if (!k.mesh.visible) return;
    k.kickTimer -= dt;
    if (k.kickTimer <= 0) {
      k.kicking = !k.kicking;
      k.kickTimer = k.kicking ? 0.8 + (idx % 3) * 0.2 : 1.3 + (idx % 4) * 0.2;
    }
    let tx = k.tx;
    let tz = k.tz;
    if (feedTarget) {
      const a = simTime * 1.4 + idx * 1.2;
      tx = feedTarget.x + Math.cos(a) * 0.35;
      tz = feedTarget.y + Math.sin(a) * 0.25;
    }
    const dx = tx - k.x;
    const dz = tz - k.z;
    const dist = Math.hypot(dx, dz);
    if (!feedTarget && dist < 0.35) {
      const a = Math.random() * Math.PI * 2;
      const r = 0.35 + Math.random() * 0.48;
      k.tx = POND_CX + Math.cos(a) * POND_RX * r;
      k.tz = POND_CZ + Math.sin(a) * POND_RZ * r;
    }
    const desired = Math.atan2(dx, dz);
    let diff = desired - k.heading;
    while (diff > Math.PI) diff -= Math.PI * 2;
    while (diff < -Math.PI) diff += Math.PI * 2;
    const turn = THREE.MathUtils.clamp(diff, -2.4 * dt, 2.4 * dt);
    k.heading += turn;
    const targetSpd = feedTarget ? 1.15 : k.kicking ? 0.85 : 0.42;
    k.speed += (targetSpd - k.speed) * Math.min(1, dt * 3.5);
    k.x += Math.sin(k.heading) * k.speed * dt;
    k.z += Math.cos(k.heading) * k.speed * dt;
    // Keep safely inside pond ellipse
    const pn = pondDistNorm(k.x, k.z);
    if (pn > 0.84) {
      k.x = POND_CX + ((k.x - POND_CX) / pn) * 0.84;
      k.z = POND_CZ + ((k.z - POND_CZ) / pn) * 0.84;
    }
    k.phase += dt * (k.kicking || feedTarget ? 12.0 : 5.5);
    k.mesh.position.set(k.x, -0.15 + Math.sin(simTime * 1.8 + idx) * 0.02, k.z);
    k.mesh.rotation.y = k.heading;
    if (k.shadow) {
      k.shadow.position.set(k.x + 0.08, Math.max(-0.56, terrainHeight(k.x, k.z) + 0.03), k.z + 0.06);
      k.shadow.rotation.y = k.heading;
    }
    const swish = Math.sin(k.phase) * (k.kicking ? 0.36 : 0.16);
    k.mesh.userData.midPivot.rotation.y = swish * 0.55 - turn * 3.2;
    k.mesh.userData.tailPivot.rotation.y = swish * 1.15 - turn * 5.0;
  });

  // 3. Update 3-Phase 3D Pond Frog + Lily Pad Dips
  if (frogGroup.visible) {
    frogState.padDip[0] = Math.max(0, frogState.padDip[0] - dt * 2.5);
    frogState.padDip[1] = Math.max(0, frogState.padDip[1] - dt * 2.5);
    lilyPads.forEach((pad, idx) => {
      pad.position.y = -0.02 + Math.sin(simTime * 2.0 + idx * 2.1) * 0.012 - Math.sin(frogState.padDip[idx] * Math.PI) * 0.06;
    });
    if (frogState.phase === 'IDLE') {
      frogState.timer -= dt;
      const pPos = lilyPads[frogState.padIdx].position;
      frogGroup.position.set(pPos.x, pPos.y + 0.02, pPos.z);
      frogGroup.scale.set(1, 1 + Math.sin(simTime * 3.2) * 0.04, 1);
      if (frogState.timer <= 0) triggerFrogJump();
    } else if (frogState.phase === 'CROUCH') {
      frogState.p += dt / 0.18;
      const c = Math.sin(Math.min(1, frogState.p) * Math.PI);
      frogGroup.scale.set(1 + c * 0.22, 1 - c * 0.30, 1 + c * 0.22);
      frogState.padDip[frogState.padIdx] = Math.max(frogState.padDip[frogState.padIdx], c * 0.6);
      if (frogState.p >= 1) {
        frogState.phase = 'AIR';
        frogState.p = 0;
        waterUniforms.uRippleCenter.value.set(frogState.from.x, frogState.from.z);
        waterUniforms.uRippleAge.value = 0;
      }
    } else if (frogState.phase === 'AIR') {
      frogState.p += dt / 0.68;
      const t = Math.min(1, frogState.p);
      const x = THREE.MathUtils.lerp(frogState.from.x, frogState.to.x, t);
      const z = THREE.MathUtils.lerp(frogState.from.z, frogState.to.z, t);
      const y = -0.01 + Math.sin(t * Math.PI) * 0.95;
      frogGroup.position.set(x, y, z);
      frogGroup.rotation.y = Math.atan2(frogState.to.x - frogState.from.x, frogState.to.z - frogState.from.z);
      frogGroup.scale.set(0.92, 1.16, 1.15);
      if (frogState.p >= 1) {
        frogState.padIdx = frogState.padIdx === 0 ? 1 : 0;
        frogState.phase = 'LAND';
        frogState.p = 0;
        frogState.padDip[frogState.padIdx] = 1.0;
        waterUniforms.uRippleCenter.value.set(frogState.to.x, frogState.to.z);
        waterUniforms.uRippleAge.value = 0;
      }
    } else if (frogState.phase === 'LAND') {
      frogState.p += dt / 0.26;
      const c = Math.sin(Math.min(1, frogState.p) * Math.PI);
      const pPos = lilyPads[frogState.padIdx].position;
      frogGroup.position.set(pPos.x, pPos.y + 0.02, pPos.z);
      frogGroup.scale.set(1 + c * 0.2, 1 - c * 0.25, 1 + c * 0.2);
      if (frogState.p >= 1) {
        frogState.phase = 'IDLE';
        frogState.timer = 7.5 + Math.random() * 4.0;
      }
    }
  }

  // 4. Optional Swimming Ducklings
  if (ducklingsGroup.visible) {
    ducks.forEach((d, idx) => {
      const a = simTime * 0.45 - idx * 0.42;
      const x = POND_CX + Math.cos(a) * 1.45;
      const z = POND_CZ + Math.sin(a) * 0.92;
      d.position.set(x, -0.02 + Math.sin(simTime * 4.5 + idx) * 0.02, z);
      d.rotation.y = Math.atan2(-Math.sin(a) * 1.45, Math.cos(a) * 0.92);
    });
  }

  // 5. Shishi-odoshi bamboo rocker cycle, bamboo wind sway, plant watering bounce
  if (shishiArmPivot) {
    const cyc = (simTime % 6.0) / 6.0;
    shishiArmPivot.rotation.z = cyc < 0.72 ? -0.15 * (cyc / 0.72) : cyc < 0.85 ? -0.15 - Math.sin(((cyc - 0.72) / 0.13) * Math.PI) * 0.55 : 0;
  }
  const wind = Math.sin(simTime * 1.1) * 0.045 + Math.sin(simTime * 0.43) * 0.03;
  bambooStalks.forEach(({ group, baseLeanZ, phase }) => {
    group.rotation.z = (baseLeanZ || 0) + wind + Math.sin(simTime * 1.4 + phase) * 0.025;
  });
  grassTufts.forEach(({ group, phase }) => {
    group.rotation.z = wind * 1.4 + Math.sin(simTime * 2.0 + phase) * 0.04;
  });
  // Soft camera-facing leaf cards with gentle breeze roll (ZERO edge-on cardboard from ANY 360° angle!)
  billboardFoliage.forEach(({ mesh, roll, phase }) => {
    mesh.quaternion.copy(camera.quaternion);
    mesh.rotateZ(roll + Math.sin(simTime * 1.8 + phase) * 0.06 + wind * 0.8);
  });
  plantNodes.forEach((node) => {
    node.rotation.z = wind * 0.85;
    if (node.userData.bounce > 0) {
      node.userData.bounce = Math.max(0, node.userData.bounce - dt * 1.8);
      const b = Math.sin(node.userData.bounce * Math.PI * 3) * node.userData.bounce * 0.18;
      node.scale.set(1 - b * 0.4, 1 + b, 1 - b * 0.4);
    } else {
      node.scale.set(1, 1, 1);
    }
  });

  // 6. Floating Lantern, Lotuses, Butterflies, Daily Gift, Petals, Fireflies & Burst FX
  floatingLantern.position.y = -0.015 + Math.sin(simTime * 1.8) * 0.02;
  floatingLantern.rotation.y = Math.sin(simTime * 0.5) * 0.25;
  lotuses.forEach((l, i) => (l.position.y = -0.015 + Math.sin(simTime * 1.6 + i * 1.8) * 0.012));

  if (dailyGiftGroup.visible) {
    dailyGiftGroup.position.y = terrainHeight(-2.25, 1.85) + 0.36 + Math.sin(simTime * 2.8) * 0.09;
    dailyGiftGroup.rotation.y = simTime * 1.2;
  }

  butterflies.forEach((b) => {
    if (!b.mesh.visible) return;
    b.angle += dt * b.speed;
    const x = Math.cos(b.angle) * b.rad;
    const z = Math.sin(b.angle * 1.5) * (b.rad * 0.72);
    const y = b.baseY + Math.sin(b.angle * 2.2) * 0.32;
    const nx = Math.cos(b.angle + 0.05) * b.rad;
    const nz = Math.sin((b.angle + 0.05) * 1.5) * (b.rad * 0.72);
    b.mesh.position.set(x, y, z);
    b.mesh.rotation.y = Math.atan2(nx - x, nz - z);
    const flap = Math.sin(simTime * 16 + b.angle) * 0.95;
    b.mesh.userData.leftPivot.rotation.z = flap;
    b.mesh.userData.rightPivot.rotation.z = -flap;
  });

  petalMeshes.forEach((p) => {
    p.mesh.position.y -= dt * p.speed;
    p.mesh.position.x += Math.sin(simTime * 1.3 + p.seed) * dt * 0.35 + wind * 2.2 * dt;
    p.mesh.rotation.x += dt * 1.4;
    p.mesh.rotation.y += dt * 1.1;
    if (p.mesh.position.y < -0.1) {
      p.mesh.position.set((Math.random() - 0.5) * 10, 4.6 + Math.random() * 1.6, (Math.random() - 0.5) * 9);
    }
  });

  if (fireflyGroup.visible) {
    fireflies.forEach((f) => {
      const a = simTime * 0.45 + f.a;
      f.mesh.position.set(Math.cos(a) * f.r, f.y + Math.sin(simTime * 2.0 + f.a) * 0.22, Math.sin(a * 1.3) * f.r);
      const s = 0.55 + 0.55 * Math.sin(simTime * 4.0 + f.a);
      f.mesh.scale.setScalar(s);
    });
  }

  for (let i = fxParticles.length - 1; i >= 0; i--) {
    const p = fxParticles[i];
    p.life += dt;
    if (p.life >= p.maxLife) {
      fxGroup.remove(p.mesh);
      fxParticles.splice(i, 1);
      continue;
    }
    p.mesh.position.x += p.vx * dt;
    p.mesh.position.y += p.vy * dt;
    p.mesh.position.z += p.vz * dt;
    if (p.kind !== 'drop') p.vy -= dt * 0.65;
    p.mesh.material.opacity = 1 - p.life / p.maxLife;
    p.mesh.rotation.y += dt * 3;
  }

  if (lanternLight && lanternLight.intensity > 0.1) {
    lanternLight.intensity = (state.backdrop === 'NIGHT' ? 3.1 : 1.7) + Math.sin(simTime * 9.5) * 0.25;
  }

  cloudAnchors.forEach((c) => {
    c.angle += dt * c.speed;
    c.mesh.position.set(Math.cos(c.angle) * c.dist, c.y + Math.sin(simTime * 0.35 + c.dist) * 0.18, Math.sin(c.angle) * c.dist);
  });

  controls.update();
  renderer.render(scene, camera);
}

function syncViewportSize() {
  const w = container.clientWidth || window.innerWidth || 360;
  const h = Math.max(1, container.clientHeight || window.innerHeight || 360);
  const aspect = w / h;
  camera.aspect = aspect;
  camera.fov = aspect < 0.78 ? 56 : 40;
  if (hintEl && aspect < 0.78) hintEl.style.display = 'none';
  camera.updateProjectionMatrix();
  renderer.setSize(w, h, false);
}
window.addEventListener('resize', syncViewportSize);
if (typeof ResizeObserver !== 'undefined') {
  new ResizeObserver(syncViewportSize).observe(container);
}

// Initialize default scene immediately so first frame is never blank!
rebuildStructure();
applyAtmosphere();
syncViewportSize();
console.log('GARDEN3D_BOOT size=' + initW + 'x' + initH + ' webgl2=' + renderer.capabilities.isWebGL2);
animate();
if (window.AndroidGarden?.onSceneReady) window.AndroidGarden.onSceneReady();

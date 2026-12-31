import * as THREE from 'three';

function mulberry32(seed) {
  let a = seed >>> 0;
  return function () {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function makeCanvas(w, h) {
  const c = document.createElement('canvas');
  c.width = w;
  c.height = h;
  return c;
}

function finalizeTexture(canvas, { srgb = true, repeat = [1, 1], wrap = THREE.RepeatWrapping, anisotropy = 4 } = {}) {
  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = srgb ? THREE.SRGBColorSpace : THREE.NoColorSpace;
  tex.wrapS = wrap;
  tex.wrapT = wrap;
  tex.repeat.set(repeat[0], repeat[1]);
  tex.anisotropy = anisotropy;
  tex.needsUpdate = true;
  return tex;
}

// ── Soft Studio Ghibli Gouache Cel-Shading Gradient Ramp ───────────────────────
// Rich warm cream highlight -> vibrant sunlit midtone -> soft cool teal-sage shadow
export function createGhibliToonRamp() {
  const c = makeCanvas(128, 1);
  const ctx = c.getContext('2d');
  const g = ctx.createLinearGradient(0, 0, 128, 0);
  g.addColorStop(0.00, '#6e8394');
  g.addColorStop(0.24, '#7d93a1');
  g.addColorStop(0.38, '#b2c4bc');
  g.addColorStop(0.60, '#d8e3d6');
  g.addColorStop(0.76, '#f6f7ee');
  g.addColorStop(1.00, '#ffffff');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 128, 1);

  const tex = new THREE.CanvasTexture(c);
  tex.minFilter = THREE.LinearFilter;
  tex.magFilter = THREE.LinearFilter;
  tex.generateMipmaps = false;
  tex.needsUpdate = true;
  return tex;
}

const sharedInkOutlineMats = new Map();

export function getSharedInkMaterial(inkColor = 0x4a3d32) {
  if (!sharedInkOutlineMats.has(inkColor)) {
    const mat = new THREE.MeshBasicMaterial({ color: inkColor, side: THREE.BackSide });
    mat.userData.sharedMaterial = true;
    sharedInkOutlineMats.set(inkColor, mat);
  }
  return sharedInkOutlineMats.get(inkColor);
}

export function addGhibliOutline(mesh, thickness = 1.045, inkColor = 0x4a3d32) {
  const hull = new THREE.Mesh(mesh.geometry, getSharedInkMaterial(inkColor));
  hull.scale.setScalar(thickness);
  hull.renderOrder = -1;
  hull.userData.isGhibliOutline = true;
  hull.userData.sharedGeometry = true;
  mesh.add(hull);
  return mesh;
}

export function disposeObjectTree(root, extraMaterials = null) {
  if (!root && !extraMaterials) return;
  const geometries = new Set();
  const materials = new Set();
  const textures = new Set();

  if (root) {
    root.traverse((obj) => {
      if (obj.geometry && !obj.userData?.sharedGeometry && !(obj.userData?.isGhibliOutline && !obj.userData?.ownsGeometry)) {
        geometries.add(obj.geometry);
      }
      if (obj.material) {
        const list = Array.isArray(obj.material) ? obj.material : [obj.material];
        for (const mat of list) {
          if (mat && !mat.userData?.sharedMaterial) {
            materials.add(mat);
          }
        }
      }
    });
  }

  if (extraMaterials) {
    for (const mat of extraMaterials) {
      if (mat && !mat.userData?.sharedMaterial) {
        materials.add(mat);
      }
    }
  }

  for (const mat of materials) {
    if (mat.map && !mat.map.userData?.sharedTexture) {
      textures.add(mat.map);
    }
  }

  for (const geom of geometries) geom.dispose();
  for (const tex of textures) tex.dispose();
  for (const mat of materials) mat.dispose();
}

// ── Ultra-Subtle Cold-Press Watercolor Paper Grain Overlay ─────────────────────
export function createWatercolorPaperDataUrl() {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(1988);

  ctx.fillStyle = '#fdfaf2';
  ctx.fillRect(0, 0, size, size);

  for (let i = 0; i < 2200; i++) {
    const x = rand() * size;
    const y = rand() * size;
    ctx.fillStyle = rand() > 0.45 ? 'rgba(128, 114, 92, 0.07)' : 'rgba(255, 253, 246, 0.12)';
    ctx.fillRect(x, y, 1 + rand() * 2.2, 1 + rand() * 2.0);
  }
  return c.toDataURL('image/png');
}

// ── Soft Watercolor Ground-Contact AO Shadow Disc (grounds EVERY prop naturally!) ─
export function createContactShadowTexture() {
  const size = 128;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const g = ctx.createRadialGradient(64, 64, 6, 64, 64, 60);
  g.addColorStop(0.0, 'rgba(26, 54, 42, 0.56)');
  g.addColorStop(0.45, 'rgba(34, 66, 48, 0.32)');
  g.addColorStop(0.78, 'rgba(42, 74, 52, 0.10)');
  g.addColorStop(1.0, 'rgba(42, 74, 52, 0.0)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, size, size);
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}

// ── Feathered Ethereal Golden Komorebi Sunbeam Gradient Texture (zero hard edges!) ─
export function createSunbeamTexture() {
  const c = makeCanvas(128, 256);
  const ctx = c.getContext('2d');
  // Horizontal soft bell fade (0 at left/right edges, bright at center)
  const gx = ctx.createLinearGradient(0, 0, 128, 0);
  gx.addColorStop(0.0, 'rgba(255, 248, 214, 0)');
  gx.addColorStop(0.32, 'rgba(255, 248, 214, 0.55)');
  gx.addColorStop(0.50, 'rgba(255, 250, 224, 0.85)');
  gx.addColorStop(0.68, 'rgba(255, 248, 214, 0.55)');
  gx.addColorStop(1.0, 'rgba(255, 248, 214, 0)');
  ctx.fillStyle = gx;
  ctx.fillRect(0, 0, 128, 256);

  // Vertical destination-in mask fading smoothly to 0 at BOTH top and bottom!
  ctx.globalCompositeOperation = 'destination-in';
  const gy = ctx.createLinearGradient(0, 0, 0, 256);
  gy.addColorStop(0.0, 'rgba(255,255,255,0)');
  gy.addColorStop(0.28, 'rgba(255,255,255,0.85)');
  gy.addColorStop(0.62, 'rgba(255,255,255,0.60)');
  gy.addColorStop(1.0, 'rgba(255,255,255,0)');
  ctx.fillStyle = gy;
  ctx.fillRect(0, 0, 128, 256);
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}
export function createGhibliLeafClusterTexture(kind = 'OAK') {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(
    kind === 'SAKURA' ? 711 : kind === 'AUTUMN' ? 722 : kind === 'WINTER' ? 733 : kind === 'SHRUB' ? 744 : 755
  );

  // Palettes: [deep inner shadow, rich midtone, warm sunlit tip, delicate outline tint]
  const pal = kind === 'SAKURA'
    ? ['#dc89a8', '#f5aec8', '#ffd8e8', '#fff6fa', 'rgba(155, 76, 102, 0.32)']
    : kind === 'AUTUMN'
      ? ['#9c311c', '#d45528', '#ef9134', '#fad15c', 'rgba(104, 34, 18, 0.32)']
      : kind === 'WINTER'
        ? ['#9cb9ce', '#c9dfec', '#e9f4fa', '#ffffff', 'rgba(116, 146, 168, 0.28)']
        : kind === 'SHRUB'
          ? ['#39693d', '#558e49', '#7fb657', '#b4d872', 'rgba(38, 72, 42, 0.34)']
          : ['#3e7540', '#609e4a', '#91c458', '#c6e276', 'rgba(44, 78, 42, 0.30)'];

  // Paint 34 lush overlapping leaf/petal strokes radiating into a fluffy painterly cloud silhouette
  const count = kind === 'SAKURA' ? 28 : 38;
  for (let i = 0; i < count; i++) {
    const a = (i / count) * Math.PI * 2 + (rand() - 0.5) * 0.4;
    const d = (i < 9 ? rand() * 34 : 26 + rand() * 68);
    const x = 128 + Math.cos(a) * d;
    const y = 128 + Math.sin(a) * d;
    // Vertical light gradient: top leaves sunlit cream/bright, bottom leaves rich cool shade!
    const heightBias = 1.0 - (y / size);
    const colIdx = heightBias > 0.68 ? 3 : heightBias > 0.45 ? 2 : heightBias > 0.24 ? 1 : 0;

    if (kind === 'SAKURA') {
      // Genuine cute 5-petal Ghibli cherry blossoms clustered together!
      const br = 13 + rand() * 11;
      ctx.fillStyle = pal[colIdx];
      ctx.strokeStyle = pal[4];
      ctx.lineWidth = 1.3;
      for (let p = 0; p < 5; p++) {
        const pa = (p / 5) * Math.PI * 2 + i * 0.5;
        ctx.beginPath();
        ctx.arc(x + Math.cos(pa) * br * 0.62, y + Math.sin(pa) * br * 0.62, br * 0.52, 0, Math.PI * 2);
        ctx.fill();
        ctx.stroke();
      }
      ctx.fillStyle = colIdx >= 2 ? '#e888a6' : '#c96484';
      ctx.beginPath();
      ctx.arc(x, y, br * 0.28, 0, Math.PI * 2);
      ctx.fill();
    } else {
      // Soft hand-painted gouache leaf tufts!
      const rx = 18 + rand() * 15;
      const ry = 12 + rand() * 10;
      ctx.save();
      ctx.translate(x, y);
      ctx.rotate(a + (rand() - 0.5) * 0.7);
      ctx.fillStyle = pal[colIdx];
      ctx.strokeStyle = pal[4];
      ctx.lineWidth = 1.2;
      ctx.beginPath();
      ctx.moveTo(-rx, 0);
      ctx.quadraticCurveTo(0, -ry * 1.15, rx, 0);
      ctx.quadraticCurveTo(0, ry * 1.15, -rx, 0);
      ctx.fill();
      ctx.stroke();
      ctx.restore();
    }
  }
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}

// ── Authentic Hand-Painted Japanese Bamboo Leaf Fan Card Texture ───────────────
export function createBambooLeafFanTexture() {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(808);

  // Paint delicate arching slender bamboo leaves fanning from bottom-center stem
  const leaves = [
    [-0.78, 125, '#5b9648'], [-0.48, 152, '#76b354'], [-0.18, 168, '#95c962'],
    [0.14, 166, '#a8d46c'], [0.46, 150, '#7cb856'], [0.76, 122, '#5c9448'],
    [-0.32, 130, '#8cc25c'], [0.30, 132, '#86be58'],
  ];
  leaves.forEach(([ang, len, col]) => {
    ctx.save();
    ctx.translate(128, 224);
    ctx.rotate(ang);
    ctx.fillStyle = col;
    ctx.strokeStyle = 'rgba(42, 74, 38, 0.36)';
    ctx.lineWidth = 1.5;
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.quadraticCurveTo(-18, -len * 0.45, 0, -len);
    ctx.quadraticCurveTo(18, -len * 0.45, 0, 0);
    ctx.fill();
    ctx.stroke();
    // Delicate center vein
    ctx.strokeStyle = 'rgba(218, 240, 164, 0.50)';
    ctx.lineWidth = 1.1;
    ctx.beginPath();
    ctx.moveTo(0, -6);
    ctx.lineTo(0, -len * 0.85);
    ctx.stroke();
    ctx.restore();
  });
  void rand;
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}

// ── 1. Rich Sun-Dappled Ghibli Meadow + Raked Zen Sand + Jade Pond Floor ───────
export function createIslandTextures(season, islandRadius, pondCfg) {
  const size = 1024;
  const colCanvas = makeCanvas(size, size);
  const ctx = colCanvas.getContext('2d');
  const rand = mulberry32(season === 'AUTUMN' ? 1041 : season === 'WINTER' ? 2089 : season === 'SUMMER' ? 3011 : 4073);

  // Richer, warmer Miyazaki color harmony (deep cool moss shadows + warm sunlit golden-chartreuse!)
  const pal = season === 'AUTUMN'
    ? { base: '#9e8e44', sun: '#cfb55c', mid: '#807c3c', shade: '#4c5c34', dark: '#364528', sand: '#ece3cd', petal: ['#d95432', '#ea8f38', '#f5c758'] }
    : season === 'WINTER'
      ? { base: '#dceaf2', sun: '#f8fcff', mid: '#c4dae8', shade: '#8eaec4', dark: '#6c8ea8', sand: '#edf4f8', petal: ['#ffffff', '#dcebf5', '#c8dfee'] }
      : season === 'SUMMER'
        ? { base: '#75a64c', sun: '#aed064', mid: '#588c44', shade: '#39683e', dark: '#294f32', sand: '#ede3cc', petal: ['#fff4b0', '#ffffff', '#ffd4e2'] }
        : { base: '#7eaa52', sun: '#b5d46e', mid: '#619249', shade: '#3f6e44', dark: '#2c5436', sand: '#eee6d4', petal: ['#ffc6da', '#ffe1ec', '#fff5bd'] };

  ctx.fillStyle = pal.base;
  ctx.fillRect(0, 0, size, size);

  // Broad, silky wet-on-wet watercolor washes (sunlit golden meadows & cool emerald canopy shade!)
  for (let i = 0; i < 220; i++) {
    const x = rand() * size;
    const y = rand() * size;
    const r = 45 + rand() * 115;
    const g = ctx.createRadialGradient(x, y, 0, x, y, r);
    const p = rand();
    const tint = p < 0.45 ? pal.sun : p < 0.78 ? pal.mid : pal.shade;
    g.addColorStop(0, tint);
    g.addColorStop(0.32, tint);
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.save();
    ctx.translate(x, y);
    ctx.rotate(rand() * Math.PI);
    ctx.scale(1.5, 0.72);
    ctx.globalAlpha = 0.16 + rand() * 0.14;
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.arc(0, 0, r, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
  ctx.globalAlpha = 1;

  const toPx = (wx, wz) => [
    ((wx / (islandRadius * 2)) + 0.5) * size,
    ((wz / (islandRadius * 2)) + 0.5) * size,
  ];
  const scalePx = size / (islandRadius * 2);

  // Soft painterly canopy shadow pools cast under Sakura, Back Oak, and Bamboo groves (instant Ghibli depth!)
  [
    [-3.1, -1.9, 2.2, 1.7], [2.4, -3.2, 1.8, 1.4], [3.9, -2.0, 1.6, 1.4], [-4.4, 0.3, 1.4, 1.2],
  ].forEach(([sx, sz, rx, rz]) => {
    const [cx, cy] = toPx(sx, sz);
    const g = ctx.createRadialGradient(cx, cy, 4, cx, cy, rx * scalePx);
    g.addColorStop(0, pal.dark);
    g.addColorStop(0.55, pal.shade);
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.save();
    ctx.translate(cx, cy);
    ctx.scale(1, rz / rx);
    ctx.globalAlpha = 0.36;
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.arc(0, 0, rx * scalePx, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  });
  ctx.globalAlpha = 1;

  // Delicate clustered watercolor grass blades (subtle tonal green — ZERO white confetti!)
  for (let i = 0; i < 420; i++) {
    const gx = rand() * size;
    const gy = rand() * size;
    ctx.strokeStyle = rand() > 0.45 ? pal.shade : pal.dark;
    ctx.globalAlpha = 0.24;
    ctx.lineWidth = 1.4;
    for (let b = -1; b <= 1; b++) {
      const h = 6 + rand() * 7;
      ctx.beginPath();
      ctx.moveTo(gx + b * 2.5, gy);
      ctx.quadraticCurveTo(gx + b * 4.5, gy - h * 0.6, gx + b * 6.5, gy - h);
      ctx.stroke();
    }
  }
  ctx.globalAlpha = 1;

  // Warm sunlit sandy footpath curving softly along the front stepping stones
  const trailPts = [[-2.1, 2.35], [-1.1, 2.65], [-0.05, 2.75], [0.95, 2.55], [2.05, 2.15], [2.95, 1.45]];
  ctx.save();
  ctx.strokeStyle = season === 'WINTER' ? 'rgba(206,222,234,0.45)' : 'rgba(222, 206, 164, 0.50)';
  ctx.lineWidth = 48;
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  ctx.beginPath();
  trailPts.forEach(([wx, wz], idx) => {
    const [px, py] = toPx(wx, wz);
    if (idx === 0) ctx.moveTo(px, py);
    else ctx.lineTo(px, py);
  });
  ctx.stroke();
  ctx.restore();

  // ── Authentic Karesansui Raked Zen Gravel Garden ──
  const [zx, zy] = toPx(1.35, 2.05);
  const zrx = 1.54 * scalePx;
  const zry = 0.98 * scalePx;
  ctx.save();
  ctx.beginPath();
  ctx.ellipse(zx, zy, zrx, zry, -0.06, 0, Math.PI * 2);
  ctx.clip();

  const sandGrad = ctx.createRadialGradient(zx, zy, zrx * 0.1, zx, zy, zrx * 1.05);
  sandGrad.addColorStop(0, pal.sand);
  sandGrad.addColorStop(0.84, '#dcd1bc');
  sandGrad.addColorStop(1, pal.base);
  ctx.fillStyle = sandGrad;
  ctx.fillRect(zx - zrx - 4, zy - zry - 4, zrx * 2 + 8, zry * 2 + 8);

  for (let i = 0; i < 800; i++) {
    ctx.fillStyle = rand() > 0.5 ? 'rgba(255,253,245,0.45)' : 'rgba(130,118,100,0.22)';
    ctx.fillRect(zx + (rand() - 0.5) * zrx * 2, zy + (rand() - 0.5) * zry * 2, 2, 2);
  }
  for (let ring = 1; ring <= 10; ring++) {
    const frac = ring / 10.5;
    ctx.strokeStyle = 'rgba(116, 108, 96, 0.44)';
    ctx.lineWidth = 2.4;
    ctx.beginPath();
    ctx.ellipse(zx, zy, zrx * frac, zry * frac, -0.06, 0, Math.PI * 2);
    ctx.stroke();
    ctx.strokeStyle = 'rgba(255, 253, 246, 0.65)';
    ctx.lineWidth = 1.3;
    ctx.beginPath();
    ctx.ellipse(zx, zy - 1.5, zrx * frac, zry * frac, -0.06, 0, Math.PI * 2);
    ctx.stroke();
  }
  ctx.restore();

  // ── Deep Jade-Turquoise Pond Bed + Watercolor River Pebbles ──
  const [px0, py0] = toPx(pondCfg.cx, pondCfg.cz);
  const prx = pondCfg.rx * scalePx;
  const pry = pondCfg.rz * scalePx;

  // Lush deep mossy bank transition right around pond edge!
  const rimGrad = ctx.createRadialGradient(px0, py0, prx * 0.80, px0, py0, prx * 1.26);
  rimGrad.addColorStop(0, 'rgba(38, 86, 82, 0.92)');
  rimGrad.addColorStop(0.50, season === 'WINTER' ? 'rgba(160, 198, 214, 0.55)' : 'rgba(56, 104, 62, 0.62)');
  rimGrad.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = rimGrad;
  ctx.beginPath();
  ctx.ellipse(px0, py0, prx * 1.26, pry * 1.26, 0, 0, Math.PI * 2);
  ctx.fill();

  ctx.save();
  ctx.beginPath();
  ctx.ellipse(px0, py0, prx * 1.02, pry * 1.02, 0, 0, Math.PI * 2);
  ctx.clip();

  const bedGrad = ctx.createRadialGradient(px0, py0, prx * 0.08, px0, py0, prx * 1.05);
  bedGrad.addColorStop(0, '#2a6f75');
  bedGrad.addColorStop(0.55, '#4b9794');
  bedGrad.addColorStop(0.86, '#70af9d');
  bedGrad.addColorStop(1, '#8ea980');
  ctx.fillStyle = bedGrad;
  ctx.fillRect(px0 - prx - 6, py0 - pry - 6, prx * 2 + 12, pry * 2 + 12);

  const pebbleCols = ['#4d8a86', '#6fa296', '#3b7576', '#84ae9a', '#5f948c'];
  for (let i = 0; i < 240; i++) {
    const a = rand() * Math.PI * 2;
    const d = Math.sqrt(rand()) * 0.95;
    const gx = px0 + Math.cos(a) * prx * d;
    const gy = py0 + Math.sin(a) * pry * d;
    ctx.fillStyle = pebbleCols[Math.floor(rand() * pebbleCols.length)];
    ctx.globalAlpha = 0.42 + d * 0.30;
    ctx.beginPath();
    ctx.ellipse(gx, gy, 5 + rand() * 8, 3.5 + rand() * 5, rand() * Math.PI, 0, Math.PI * 2);
    ctx.fill();
  }
  ctx.restore();
  ctx.globalAlpha = 1;

  // Delicate small fallen sakura petals / maple leaves near the trees
  for (let i = 0; i < 85; i++) {
    const a = rand() * Math.PI * 2;
    const d = (0.42 + rand() * 0.50) * islandRadius;
    const wx = Math.cos(a) * d;
    const wz = Math.sin(a) * d;
    if (Math.hypot((wx - pondCfg.cx) / pondCfg.rx, (wz - pondCfg.cz) / pondCfg.rz) < 1.08) continue;
    const [lx, ly] = toPx(wx, wz);
    ctx.fillStyle = pal.petal[Math.floor(rand() * pal.petal.length)];
    ctx.globalAlpha = 0.68;
    ctx.beginPath();
    ctx.ellipse(lx, ly, 2.5 + rand() * 2.2, 1.5 + rand() * 1.4, rand() * Math.PI, 0, Math.PI * 2);
    ctx.fill();
  }
  ctx.globalAlpha = 1;

  const map = finalizeTexture(colCanvas, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
  map.flipY = false;
  return { map };
}

// ── 2. Warm Hand-Painted Buff-Granite & Lush Mossy Cap Stone ───────────────────
export function createStoneTextures(seed = 101, mossy = true) {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(seed);

  // Warm cream-buff stone top shading into cool blue-grey stone shadow base!
  const baseG = ctx.createLinearGradient(0, 0, 0, size);
  baseG.addColorStop(0.0, '#dfd8c7');
  baseG.addColorStop(0.48, '#bfb9aa');
  baseG.addColorStop(0.82, '#8c928c');
  baseG.addColorStop(1.0, '#6e7672');
  ctx.fillStyle = baseG;
  ctx.fillRect(0, 0, size, size);

  for (let i = 0; i < 65; i++) {
    const x = rand() * size;
    const y = rand() * size;
    const r = 14 + rand() * 34;
    const g = ctx.createRadialGradient(x, y, 2, x, y, r);
    g.addColorStop(0, rand() > 0.45 ? 'rgba(240, 234, 218, 0.30)' : 'rgba(104, 112, 108, 0.25)');
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.arc(x, y, r, 0, Math.PI * 2);
    ctx.fill();
  }
  for (let i = 0; i < 500; i++) {
    ctx.fillStyle = rand() > 0.5 ? 'rgba(66, 60, 52, 0.20)' : 'rgba(255, 252, 244, 0.26)';
    ctx.fillRect(rand() * size, rand() * size, 2, 2);
  }
  if (mossy) {
    // Organic lush olive-moss caps hugging the top third of boulders
    for (let i = 0; i < 24; i++) {
      const x = rand() * size;
      const y = rand() * size * 0.42;
      const r = 16 + rand() * 28;
      const g = ctx.createRadialGradient(x, y, 2, x, y, r);
      g.addColorStop(0, 'rgba(102, 148, 66, 0.88)');
      g.addColorStop(0.55, 'rgba(128, 168, 82, 0.52)');
      g.addColorStop(1, 'rgba(102, 148, 66, 0)');
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(x, y, r, 0, Math.PI * 2);
      ctx.fill();
    }
  }
  return { map: finalizeTexture(c, { srgb: true }) };
}

// ── 3. Hand-Painted Artisanal Japanese Stoneware / Terracotta Planter Texture ──
export function createCeramicPotTexture() {
  const c = makeCanvas(128, 128);
  const ctx = c.getContext('2d');
  const rand = mulberry32(612);
  // Warm matte handcrafted ceramic stoneware (muted warm glaze, no harsh bright white!)
  const g = ctx.createLinearGradient(0, 0, 0, 128);
  g.addColorStop(0.0, '#cdbba4');
  g.addColorStop(0.18, '#b89476');
  g.addColorStop(0.55, '#a67a5c');
  g.addColorStop(0.88, '#8a624a');
  g.addColorStop(1.0, '#6c4d3a');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 128, 128);
  // Delicate kiln-glaze speckles & subtle moss kiss near the pot base
  for (let i = 0; i < 240; i++) {
    ctx.fillStyle = rand() > 0.5 ? 'rgba(64, 44, 32, 0.16)' : 'rgba(244, 234, 214, 0.18)';
    ctx.fillRect(rand() * 128, rand() * 128, 2, 2);
  }
  ctx.fillStyle = 'rgba(84, 62, 46, 0.30)';
  ctx.fillRect(0, 20, 128, 3);
  for (let i = 0; i < 12; i++) {
    const x = rand() * 128;
    ctx.fillStyle = 'rgba(98, 138, 68, 0.32)';
    ctx.beginPath(); ctx.ellipse(x, 118, 9 + rand() * 8, 6 + rand() * 6, 0, 0, Math.PI * 2); ctx.fill();
  }
  return finalizeTexture(c, { srgb: true });
}

// ── 4. Cedar Wood & Coral-Vermilion Bridge Lacquer ─────────────────────────────
export function createWoodTextures(baseHex = '#b3865c', grainHex = '#744e30', lacquer = false) {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(lacquer ? 777 : 555);

  ctx.fillStyle = baseHex;
  ctx.fillRect(0, 0, size, size);

  for (let i = 0; i < 140; i++) {
    const y = rand() * size;
    ctx.strokeStyle = grainHex;
    ctx.globalAlpha = lacquer ? 0.14 : 0.24;
    ctx.lineWidth = 1.2 + rand() * 2.2;
    ctx.beginPath();
    ctx.moveTo(0, y);
    const wave = (rand() - 0.5) * 8;
    ctx.bezierCurveTo(size * 0.33, y + wave, size * 0.66, y - wave, size, y);
    ctx.stroke();
  }
  ctx.globalAlpha = 1;

  if (!lacquer) {
    for (let py = 64; py < size; py += 64) {
      ctx.fillStyle = 'rgba(64, 42, 28, 0.50)';
      ctx.fillRect(0, py, size, 2.5);
    }
  } else {
    const g = ctx.createLinearGradient(0, 0, 0, size);
    g.addColorStop(0, 'rgba(255, 228, 210, 0.28)');
    g.addColorStop(0.55, 'rgba(255, 200, 180, 0.0)');
    g.addColorStop(1, 'rgba(92, 24, 20, 0.24)');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, size, size);
  }
  return { map: finalizeTexture(c, { srgb: true }) };
}

// ── 5. Gnarled Cherry Bark Texture ─────────────────────────────────────────────
export function createBarkTextures() {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(909);

  ctx.fillStyle = '#6f5244';
  ctx.fillRect(0, 0, size, size);

  for (let i = 0; i < 140; i++) {
    const x = rand() * size;
    ctx.strokeStyle = rand() > 0.45 ? '#4c3428' : '#8d6d5a';
    ctx.globalAlpha = 0.35;
    ctx.lineWidth = 2 + rand() * 3.5;
    ctx.beginPath();
    ctx.moveTo(x, 0);
    ctx.bezierCurveTo(x + (rand() - 0.5) * 14, size * 0.4, x + (rand() - 0.5) * 14, size * 0.7, x, size);
    ctx.stroke();
  }
  ctx.globalAlpha = 0.42;
  for (let i = 0; i < 80; i++) {
    ctx.fillStyle = '#422c22';
    ctx.fillRect(rand() * size, rand() * size, 10 + rand() * 14, 1.8);
  }
  ctx.globalAlpha = 1;
  return { map: finalizeTexture(c, { srgb: true, repeat: [2, 3] }) };
}

// ── 6. Warm Watercolor Terracotta Floating-Island Cliff Texture ────────────────
export function createCliffTextures() {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(818);

  const g = ctx.createLinearGradient(0, 0, 0, size);
  g.addColorStop(0, '#7ea656');
  g.addColorStop(0.16, '#c2a282');
  g.addColorStop(0.50, '#a8876a');
  g.addColorStop(0.80, '#8d6e55');
  g.addColorStop(1, '#745945');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, size, size);

  for (let i = 0; i < 45; i++) {
    const y = 26 + rand() * (size - 34);
    ctx.strokeStyle = rand() > 0.5 ? 'rgba(78, 56, 40, 0.25)' : 'rgba(232, 212, 184, 0.26)';
    ctx.lineWidth = 2 + rand() * 4;
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.bezierCurveTo(size * 0.3, y + (rand() - 0.5) * 12, size * 0.7, y + (rand() - 0.5) * 12, size, y);
    ctx.stroke();
  }
  for (let i = 0; i < 36; i++) {
    const x = rand() * size;
    const h = 18 + rand() * 36;
    ctx.fillStyle = 'rgba(110, 156, 76, 0.76)';
    ctx.beginPath();
    ctx.ellipse(x, h * 0.36, 7 + rand() * 8, h * 0.54, 0, 0, Math.PI * 2);
    ctx.fill();
  }
  return { map: finalizeTexture(c, { srgb: true, repeat: [4, 1] }) };
}

// ── 7. Watercolor Bamboo Culm Texture ──────────────────────────────────────────
export function createBambooTexture() {
  const c = makeCanvas(128, 256);
  const ctx = c.getContext('2d');

  const g = ctx.createLinearGradient(0, 0, 128, 0);
  g.addColorStop(0, '#5d9148');
  g.addColorStop(0.5, '#8ebc64');
  g.addColorStop(1, '#5d9148');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 128, 256);

  for (let y = 32; y < 256; y += 64) {
    ctx.fillStyle = 'rgba(54, 82, 42, 0.52)';
    ctx.fillRect(0, y, 128, 3);
    ctx.fillStyle = 'rgba(232, 245, 188, 0.75)';
    ctx.fillRect(0, y + 3, 128, 3);
  }
  return finalizeTexture(c, { srgb: true });
}

// ── 8. Hand-Painted Watercolor Japanese Koi Skins ──────────────────────────────
export function createKoiTexture(variant = 0) {
  const c = makeCanvas(128, 128);
  const ctx = c.getContext('2d');

  if (variant === 0) {
    ctx.fillStyle = '#fffcf5';
    ctx.fillRect(0, 0, 128, 128);
    ctx.fillStyle = '#f24b28';
    ctx.beginPath(); ctx.ellipse(64, 34, 38, 24, 0.1, 0, Math.PI * 2); ctx.fill();
    ctx.beginPath(); ctx.ellipse(58, 86, 32, 22, -0.2, 0, Math.PI * 2); ctx.fill();
  } else if (variant === 1) {
    ctx.fillStyle = '#fffaf2';
    ctx.fillRect(0, 0, 128, 128);
    ctx.fillStyle = '#f76e2a';
    ctx.beginPath(); ctx.ellipse(64, 42, 36, 25, 0, 0, Math.PI * 2); ctx.fill();
    ctx.fillStyle = '#2d3038';
    ctx.beginPath(); ctx.ellipse(42, 78, 14, 11, 0.3, 0, Math.PI * 2); ctx.fill();
    ctx.beginPath(); ctx.ellipse(82, 56, 11, 9, -0.2, 0, Math.PI * 2); ctx.fill();
  } else if (variant === 2) {
    const g = ctx.createLinearGradient(0, 0, 128, 128);
    g.addColorStop(0, '#fff29c');
    g.addColorStop(0.5, '#ffca42');
    g.addColorStop(1, '#f29b26');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, 128, 128);
  } else {
    ctx.fillStyle = '#ff7336';
    ctx.fillRect(0, 0, 128, 128);
    ctx.fillStyle = '#fff9ee';
    ctx.beginPath(); ctx.ellipse(64, 96, 34, 20, 0, 0, Math.PI * 2); ctx.fill();
  }

  ctx.strokeStyle = 'rgba(255,255,255,0.28)';
  ctx.lineWidth = 1;
  for (let row = 8; row < 124; row += 12) {
    for (let col = (row % 24 === 8 ? 6 : 14); col < 124; col += 16) {
      ctx.beginPath();
      ctx.arc(col, row, 7, 0.15 * Math.PI, 0.85 * Math.PI);
      ctx.stroke();
    }
  }
  ctx.fillStyle = '#2d2622';
  ctx.beginPath(); ctx.arc(38, 18, 3.2, 0, Math.PI * 2); ctx.fill();
  ctx.beginPath(); ctx.arc(90, 18, 3.2, 0, Math.PI * 2); ctx.fill();
  return finalizeTexture(c, { srgb: true });
}

// ── 9. Hand-Painted Ghibli Watercolor Butterfly Wings (Monarch & Blue Morpho) ──
export function createButterflyWingTexture(kind = 'MONARCH') {
  const c = makeCanvas(128, 128);
  const ctx = c.getContext('2d');
  const isBlue = kind === 'MORPHO';
  const mainCol = isBlue ? '#4db8f0' : kind === 'YELLOW' ? '#f7c948' : '#f28b30';
  const hiCol = isBlue ? '#a6e4ff' : kind === 'YELLOW' ? '#fff09c' : '#ffc168';
  const edgeCol = isBlue ? '#1c3b5e' : '#3a2418';

  // Upper & lower rounded butterfly wing silhouette (right wing, mirrored for left!)
  ctx.fillStyle = mainCol;
  ctx.strokeStyle = edgeCol;
  ctx.lineWidth = 5;
  ctx.beginPath();
  ctx.moveTo(10, 62);
  ctx.bezierCurveTo(22, 14, 96, 8, 114, 38);
  ctx.bezierCurveTo(120, 56, 94, 68, 72, 70);
  ctx.bezierCurveTo(98, 78, 96, 114, 58, 114);
  ctx.bezierCurveTo(30, 114, 16, 88, 10, 62);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  // Soft sunlit inner watercolor gradient
  ctx.fillStyle = hiCol;
  ctx.globalAlpha = 0.65;
  ctx.beginPath(); ctx.ellipse(54, 42, 26, 14, -0.25, 0, Math.PI * 2); ctx.fill();
  ctx.beginPath(); ctx.ellipse(52, 88, 18, 11, 0.2, 0, Math.PI * 2); ctx.fill();
  ctx.globalAlpha = 1;

  // Delicate veins & tiny white edge dots
  ctx.strokeStyle = edgeCol;
  ctx.lineWidth = 2;
  [[14, 60, 92, 34], [14, 60, 86, 56], [14, 64, 72, 92]].forEach(([x1, y1, x2, y2]) => {
    ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke();
  });
  ctx.fillStyle = '#fffdf6';
  [[104, 34], [104, 48], [86, 90], [72, 104]].forEach(([dx, dy]) => {
    ctx.beginPath(); ctx.arc(dx, dy, 3.2, 0, Math.PI * 2); ctx.fill();
  });
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}

// ── 10. Hand-Painted Watercolor Lily Pad Texture (Radial Veins + Dewdrop!) ────
export function createLilyPadTexture() {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const cx = 128, cy = 128, r = 114;

  // Heart-notched lily pad silhouette
  ctx.save();
  ctx.beginPath();
  ctx.moveTo(cx, cy);
  ctx.arc(cx, cy, r, 0.22, Math.PI * 2 - 0.22);
  ctx.closePath();
  ctx.clip();

  const g = ctx.createRadialGradient(cx - 12, cy - 12, 8, cx, cy, r);
  g.addColorStop(0.0, '#96cc68');
  g.addColorStop(0.55, '#68a650');
  g.addColorStop(0.90, '#498242');
  g.addColorStop(1.0, '#366634');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, size, size);

  // Delicate radial watercolor veins
  for (let i = 0; i < 16; i++) {
    const a = 0.35 + (i / 16) * (Math.PI * 2 - 0.70);
    ctx.strokeStyle = 'rgba(182, 224, 128, 0.42)';
    ctx.lineWidth = 2.2;
    ctx.beginPath();
    ctx.moveTo(cx, cy);
    ctx.quadraticCurveTo(
      cx + Math.cos(a + 0.08) * r * 0.55,
      cy + Math.sin(a + 0.08) * r * 0.55,
      cx + Math.cos(a) * r * 0.94,
      cy + Math.sin(a) * r * 0.94
    );
    ctx.stroke();
  }
  // Tiny glistening watercolor dewdrop
  ctx.fillStyle = 'rgba(235, 252, 255, 0.75)';
  ctx.beginPath(); ctx.ellipse(cx - 38, cy + 28, 9, 7, 0.3, 0, Math.PI * 2); ctx.fill();
  ctx.fillStyle = '#ffffff';
  ctx.beginPath(); ctx.arc(cx - 41, cy + 25, 2.8, 0, Math.PI * 2); ctx.fill();
  ctx.restore();

  // Soft sepia-green hand-inked outer rim
  ctx.strokeStyle = 'rgba(42, 74, 38, 0.55)';
  ctx.lineWidth = 3;
  ctx.beginPath();
  ctx.moveTo(cx, cy);
  ctx.arc(cx, cy, r - 1.5, 0.22, Math.PI * 2 - 0.22);
  ctx.closePath();
  ctx.stroke();
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}

// ── 11. Hand-Painted Wild Grass, Clover & Tiny Daisy Sprig Card Texture ────────
export function createGrassCloverTuftTexture() {
  const c = makeCanvas(256, 256);
  const ctx = c.getContext('2d');
  const blades = [
    [-0.55, 118, '#4e8842'], [-0.36, 152, '#68a34c'], [-0.16, 174, '#88be58'],
    [0.04, 182, '#9ed064'], [0.22, 160, '#72ad50'], [0.42, 136, '#589246'],
    [0.60, 108, '#467c3e'], [-0.26, 128, '#7ab554'], [0.32, 120, '#8ec25c'],
  ];
  blades.forEach(([ang, len, col]) => {
    ctx.save();
    ctx.translate(128, 246);
    ctx.rotate(ang);
    ctx.fillStyle = col;
    ctx.strokeStyle = 'rgba(38, 66, 36, 0.35)';
    ctx.lineWidth = 1.4;
    ctx.beginPath();
    ctx.moveTo(-8, 0);
    ctx.quadraticCurveTo(-12, -len * 0.55, 4, -len);
    ctx.quadraticCurveTo(10, -len * 0.45, 8, 0);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();
    ctx.restore();
  });
  // Cute tiny white-and-gold wildflowers nestled among the blades!
  [[94, 136, '#fffdf2'], [162, 148, '#fff7c4'], [134, 118, '#ffe0ec']].forEach(([fx, fy, col]) => {
    ctx.fillStyle = col;
    for (let p = 0; p < 5; p++) {
      const a = (p / 5) * Math.PI * 2;
      ctx.beginPath();
      ctx.arc(fx + Math.cos(a) * 6.5, fy + Math.sin(a) * 6.5, 4.8, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.fillStyle = '#f2be42';
    ctx.beginPath(); ctx.arc(fx, fy, 3.6, 0, Math.PI * 2); ctx.fill();
  });
  return finalizeTexture(c, { srgb: true, wrap: THREE.ClampToEdgeWrapping });
}

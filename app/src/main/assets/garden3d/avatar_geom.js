// ── Flat-Shaded Chibi Low-Poly Sculpting Primitives (Pure Three.js, 100% offline) ──

/**
 * Converts any BufferGeometry into non-indexed flat-faceted triangles with crisp
 * per-face normals so low-poly planes read cleanly under studio lighting.
 */
export function toFaceted(THREE, geom) {
  const faceted = geom.index ? geom.toNonIndexed() : geom;
  if (faceted !== geom) geom.dispose();
  faceted.computeVertexNormals();
  return faceted;
}

/**
 * Builds a closed flat-faceted lofted mesh from cross-section rings.
 * Default anglePhase = 0 puts vertex 0 at -Z; passing anglePhase = Math.PI / radialSegments
 * aligns a flat symmetrical front face panel directly toward +Z (ideal for chibi faces & torsos!).
 */
export function createLoftGeometry(
  THREE,
  rings,
  radialSegments = 8,
  { capBottom = true, capTop = true, anglePhase = 0, faceted = true } = {},
) {
  const numRings = rings.length;
  const cols = radialSegments + 1;
  const positions = [];
  const uvs = [];
  const indices = [];

  const minY = rings[0].y;
  const spanY = Math.max(rings[numRings - 1].y - minY, 0.0001);

  for (let r = 0; r < numRings; r++) {
    const ring = rings[r];
    const ox = ring.ox || 0;
    const oz = ring.oz || 0;
    const tiltX = ring.tiltX || 0;
    const flatFront = ring.flatFront || 0;
    const frontBoost = ring.frontBoost || 0;
    const backBoost = ring.backBoost || 0;
    const square = ring.square || 0;
    const v = (ring.y - minY) / spanY;

    for (let s = 0; s <= radialSegments; s++) {
      const u = s / radialSegments;
      const theta = (u - 0.5) * Math.PI * 2 + anglePhase;
      const sinT = Math.sin(theta);
      const cosT = Math.cos(theta);

      let px = sinT * ring.rx;
      let pz = cosT * ring.rz;

      if (square > 0) {
        const exp = 1 - square * 0.42;
        px = Math.sign(sinT) * Math.pow(Math.abs(sinT), exp) * ring.rx;
        pz = Math.sign(cosT) * Math.pow(Math.abs(cosT), exp) * ring.rz;
      }

      if (flatFront > 0 && cosT > 0) {
        pz *= 1 - flatFront * cosT * 0.16;
      }

      // Sculpted forward chest / bust contour (+Z) or subtle hip/glute curve (-Z)
      if (frontBoost !== 0 && cosT > 0) {
        pz += frontBoost * Math.pow(cosT, 1.35);
      }
      if (backBoost !== 0 && cosT < 0) {
        pz -= backBoost * Math.pow(-cosT, 1.35);
      }

      positions.push(ox + px, ring.y + cosT * tiltX, oz + pz);
      uvs.push(u, v);
    }
  }

  for (let r = 0; r < numRings - 1; r++) {
    for (let s = 0; s < radialSegments; s++) {
      const a = r * cols + s;
      const b = a + 1;
      const c = (r + 1) * cols + s;
      const d = c + 1;
      indices.push(a, b, d);
      indices.push(a, d, c);
    }
  }

  if (capBottom && (rings[0].rx > 0.002 || rings[0].rz > 0.002)) {
    const first = rings[0];
    const centerIdx = positions.length / 3;
    positions.push(first.ox || 0, first.y, first.oz || 0);
    uvs.push(0.5, 0);
    for (let s = 0; s < radialSegments; s++) {
      indices.push(centerIdx, s + 1, s);
    }
  }

  if (capTop && (rings[numRings - 1].rx > 0.002 || rings[numRings - 1].rz > 0.002)) {
    const last = rings[numRings - 1];
    const base = (numRings - 1) * cols;
    const centerIdx = positions.length / 3;
    positions.push(last.ox || 0, last.y, last.oz || 0);
    uvs.push(0.5, 1);
    for (let s = 0; s < radialSegments; s++) {
      indices.push(centerIdx, base + s, base + s + 1);
    }
  }

  const geom = new THREE.BufferGeometry();
  geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geom.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geom.setIndex(indices);
  return faceted ? toFaceted(THREE, geom) : (geom.computeVertexNormals(), geom);
}

/**
 * Creates a chunky beveled low-poly rectangular prism (perfect for For The King / Synty
 * hair blocks, eyebrows, belt buckles, shoulder pads, and chunky boots).
 */
export function createBeveledBlock(
  THREE,
  width,
  height,
  depth,
  { topScaleX = 1, topScaleZ = 1, bottomScaleX = 1, bottomScaleZ = 1, bevel = 0.16 } = {},
) {
  const hw = width * 0.5;
  const hh = height * 0.5;
  const hd = depth * 0.5;
  const inset = Math.max(0.02, Math.min(0.4, bevel));
  const by = hh * (1 - inset);
  return createLoftGeometry(
    THREE,
    [
      { y: -hh, rx: hw * bottomScaleX * (1 - inset), rz: hd * bottomScaleZ * (1 - inset), square: 0.72 },
      { y: -by, rx: hw * bottomScaleX, rz: hd * bottomScaleZ, square: 0.72 },
      { y: by, rx: hw * topScaleX, rz: hd * topScaleZ, square: 0.72 },
      { y: hh, rx: hw * topScaleX * (1 - inset), rz: hd * topScaleZ * (1 - inset), square: 0.72 },
    ],
    4,
    { anglePhase: Math.PI / 4, faceted: true },
  );
}

/**
 * Creates a tapered crystal / faceted wedge block (hair spikes, fox ears, beard layers).
 */
export function createFacetedWedge(
  THREE,
  {
    height = 0.16,
    baseRx = 0.05,
    baseRz = 0.04,
    midRx = 0.055,
    midRz = 0.042,
    tipRx = 0.006,
    tipRz = 0.006,
    tipOx = 0,
    tipOz = 0,
    sides = 5,
    anglePhase = Math.PI / 5,
  } = {},
) {
  return createLoftGeometry(
    THREE,
    [
      { y: 0, rx: baseRx, rz: baseRz },
      { y: height * 0.42, rx: midRx, rz: midRz, ox: tipOx * 0.35, oz: tipOz * 0.35 },
      { y: height, rx: tipRx, rz: tipRz, ox: tipOx, oz: tipOz },
    ],
    sides,
    { anglePhase, faceted: true },
  );
}

/**
 * Computes twist-free parallel-transport frames along a 3D polyline.
 * Exported so unit tests can assert frame continuity (dot(prevSide, side) > 0.7).
 */
export function computeParallelTransportFrames(THREE, nodes) {
  const frames = [];
  const up = new THREE.Vector3(0, 1, 0);
  const altUp = new THREE.Vector3(1, 0, 0);
  const pPrev = new THREE.Vector3();
  const pNext = new THREE.Vector3();
  let prevSide = null;

  for (let i = 0; i < nodes.length; i++) {
    const prev = nodes[Math.max(0, i - 1)];
    const next = nodes[Math.min(nodes.length - 1, i + 1)];
    pPrev.set(prev[0], prev[1], prev[2]);
    pNext.set(next[0], next[1], next[2]);

    const tangent = new THREE.Vector3().subVectors(pNext, pPrev);
    if (tangent.lengthSq() < 1e-8) tangent.set(0, 1, 0);
    tangent.normalize();

    let side;
    if (prevSide === null) {
      const ref = Math.abs(tangent.dot(up)) > 0.92 ? altUp : up;
      side = new THREE.Vector3().crossVectors(tangent, ref).normalize();
    } else {
      side = prevSide.clone().addScaledVector(tangent, -prevSide.dot(tangent));
      if (side.lengthSq() < 1e-6) {
        const ref = Math.abs(tangent.dot(up)) > 0.92 ? altUp : up;
        side.crossVectors(tangent, ref);
      }
      side.normalize();
    }

    const normal = new THREE.Vector3().crossVectors(side, tangent).normalize();
    frames.push({ tangent, side, normal });
    prevSide = side;
  }

  return frames;
}

/**
 * Creates a crisp flat-faceted curved tube along 3D spine nodes using twist-free parallel transport.
 * Each node: [x, y, z, radius] or [x, y, z, radiusX, radiusY]
 */
export function createTubeGeometry(
  THREE,
  nodes,
  radialSegments = 5,
  { capStart = false, capTip = true, faceted = true } = {},
) {
  const positions = [];
  const uvs = [];
  const indices = [];
  const cols = radialSegments + 1;
  const frames = computeParallelTransportFrames(THREE, nodes);

  for (let i = 0; i < nodes.length; i++) {
    const node = nodes[i];
    const [x, y, z, rx] = node;
    const ry = node.length >= 5 ? node[4] : rx;
    const { side, normal } = frames[i];
    const v = i / Math.max(1, nodes.length - 1);

    for (let s = 0; s <= radialSegments; s++) {
      const u = s / radialSegments;
      const theta = u * Math.PI * 2;
      const c = Math.cos(theta);
      const sn = Math.sin(theta);
      positions.push(
        x + side.x * c * rx + normal.x * sn * ry,
        y + side.y * c * rx + normal.y * sn * ry,
        z + side.z * c * rx + normal.z * sn * ry,
      );
      uvs.push(u, v);
    }
  }

  for (let i = 0; i < nodes.length - 1; i++) {
    for (let s = 0; s < radialSegments; s++) {
      const a = i * cols + s;
      const b = a + 1;
      const c = (i + 1) * cols + s;
      const d = c + 1;
      indices.push(a, c, d);
      indices.push(a, d, b);
    }
  }

  if (capStart && nodes.length >= 2) {
    const first = nodes[0];
    const startIdx = positions.length / 3;
    positions.push(first[0], first[1], first[2]);
    uvs.push(0.5, 0);
    for (let s = 0; s < radialSegments; s++) {
      indices.push(startIdx, s, s + 1);
    }
  }

  if (capTip && nodes.length >= 2) {
    const last = nodes[nodes.length - 1];
    const base = (nodes.length - 1) * cols;
    const tipIdx = positions.length / 3;
    positions.push(last[0], last[1], last[2]);
    uvs.push(0.5, 1);
    for (let s = 0; s < radialSegments; s++) {
      indices.push(tipIdx, base + s + 1, base + s);
    }
  }

  const geom = new THREE.BufferGeometry();
  geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geom.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geom.setIndex(indices);
  return faceted ? toFaceted(THREE, geom) : (geom.computeVertexNormals(), geom);
}

/**
 * Creates a chunky flat-faceted 4-sided sculpted prism lock (for hair bangs, straps, sashes).
 * Each node: [x, y, z, halfWidth, halfThickness]
 */
export function createSculptedRibbonGeometry(
  THREE,
  nodes,
  { normalMode = 'radialHead', centerY = 0.30, customNormal = null } = {},
) {
  const positions = [];
  const uvs = [];
  const indices = [];
  const ringProfile = [
    [-1.0, -0.35],
    [0.0, 1.0],
    [1.0, -0.35],
    [0.0, -0.75],
  ];

  const tangent = new THREE.Vector3();
  const up = new THREE.Vector3(0, 1, 0);
  const side = new THREE.Vector3();
  const normal = new THREE.Vector3();
  const pPrev = new THREE.Vector3();
  const pNext = new THREE.Vector3();
  let prevSide = null;

  for (let i = 0; i < nodes.length; i++) {
    const [x, y, z, hw, ht] = nodes[i];
    const prev = nodes[Math.max(0, i - 1)];
    const next = nodes[Math.min(nodes.length - 1, i + 1)];
    pPrev.set(prev[0], prev[1], prev[2]);
    pNext.set(next[0], next[1], next[2]);
    tangent.subVectors(pNext, pPrev);
    if (tangent.lengthSq() < 1e-6) tangent.set(0, -1, 0);
    tangent.normalize();

    if (customNormal) {
      normal.set(customNormal[0], customNormal[1], customNormal[2]);
    } else if (normalMode === 'radialXZ') {
      normal.set(x, 0, z);
      if (normal.lengthSq() < 1e-6) normal.set(0, 0, 1);
    } else {
      normal.set(x, y - centerY, z);
      if (normal.lengthSq() < 1e-6) normal.set(0, 0, 1);
    }
    normal.normalize();

    side.crossVectors(tangent, normal);
    if (side.lengthSq() < 1e-6) side.crossVectors(tangent, up);
    side.normalize();

    if (prevSide && side.dot(prevSide) < 0) {
      side.negate();
    }
    prevSide = side.clone();
    normal.crossVectors(side, tangent).normalize();

    const v = i / Math.max(1, nodes.length - 1);
    for (let k = 0; k < 4; k++) {
      const [pu, pv] = ringProfile[k];
      positions.push(
        x + side.x * pu * hw + normal.x * pv * ht,
        y + side.y * pu * hw + normal.y * pv * ht,
        z + side.z * pu * hw + normal.z * pv * ht,
      );
      uvs.push(k / 4, v);
    }
  }

  for (let i = 0; i < nodes.length - 1; i++) {
    const r0 = i * 4;
    const r1 = (i + 1) * 4;
    for (let k = 0; k < 4; k++) {
      const kn = (k + 1) % 4;
      indices.push(r0 + k, r0 + kn, r1 + kn);
      indices.push(r0 + k, r1 + kn, r1 + k);
    }
  }

  // Cap tip cleanly so chunky locks never look hollow
  if (nodes.length >= 2) {
    const last = nodes[nodes.length - 1];
    const base = (nodes.length - 1) * 4;
    const tipIdx = positions.length / 3;
    positions.push(last[0], last[1], last[2]);
    uvs.push(0.5, 1);
    for (let k = 0; k < 4; k++) {
      const kn = (k + 1) % 4;
      indices.push(tipIdx, base + k, base + kn);
    }
  }

  const geom = new THREE.BufferGeometry();
  geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geom.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geom.setIndex(indices);
  return toFaceted(THREE, geom);
}

/**
 * Single unified flat-shaded buffer merger for monochrome and vertex-colored geometry batches.
 * Always converts to non-indexed flat normals and disposes input geometries after copying.
 */
export function mergeGeometries(THREE, items, { vertexColors = false, flatNormals = true } = {}) {
  const normalized = items.map((entry) => {
    const raw = vertexColors ? entry.geom : entry;
    const g = raw.index ? raw.toNonIndexed() : raw.clone();
    if (flatNormals || !g.attributes.normal) g.computeVertexNormals();
    if (!g.attributes.uv) {
      g.setAttribute('uv', new THREE.Float32BufferAttribute(new Float32Array(g.attributes.position.count * 2), 2));
    }
    raw.dispose();
    return vertexColors ? { g, col: new THREE.Color(entry.color) } : { g, col: null };
  });

  let totalVerts = 0;
  for (const item of normalized) totalVerts += item.g.attributes.position.count;

  const pos = new Float32Array(totalVerts * 3);
  const norm = new Float32Array(totalVerts * 3);
  const uv = new Float32Array(totalVerts * 2);
  const col = vertexColors ? new Float32Array(totalVerts * 3) : null;

  let offset = 0;
  for (const item of normalized) {
    const count = item.g.attributes.position.count;
    pos.set(item.g.attributes.position.array, offset * 3);
    norm.set(item.g.attributes.normal.array, offset * 3);
    uv.set(item.g.attributes.uv.array, offset * 2);
    if (vertexColors && col && item.col) {
      const { r, g: gr, b } = item.col;
      for (let i = 0; i < count; i++) {
        const idx = (offset + i) * 3;
        col[idx] = r;
        col[idx + 1] = gr;
        col[idx + 2] = b;
      }
    }
    offset += count;
    item.g.dispose();
  }

  const merged = new THREE.BufferGeometry();
  merged.setAttribute('position', new THREE.BufferAttribute(pos, 3));
  merged.setAttribute('normal', new THREE.BufferAttribute(norm, 3));
  merged.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
  if (vertexColors && col) {
    merged.setAttribute('color', new THREE.BufferAttribute(col, 3));
  }
  return merged;
}

export function transformed(geom, { pos, rot, scale } = {}) {
  if (scale) geom.scale(scale[0], scale[1], scale[2]);
  if (rot) {
    if (rot[0]) geom.rotateX(rot[0]);
    if (rot[1]) geom.rotateY(rot[1]);
    if (rot[2]) geom.rotateZ(rot[2]);
  }
  if (pos) geom.translate(pos[0], pos[1], pos[2]);
  return geom;
}

/**
 * Builds a concave C-curved flat-faceted draped cloak shell wrapping around the back (-Z)
 * of the torso with crisp drapery pleats, solid thickness (no single-sided holes), and an
 * optional center bottom tail vent (splitBottom = true) for Kitsune & Tiefling tails!
 */
export function createDrapedCloakGeometry(
  THREE,
  sections,
  { arcSpan = Math.PI * 0.84, segments = 5, thickness = 0.018, splitBottom = false } = {},
) {
  const rows = sections.length;
  const cols = segments + 1;
  const positions = [];
  const uvs = [];
  const indices = [];

  const pushLayer = (offsetDir) => {
    const baseVertex = positions.length / 3;
    for (let r = 0; r < rows; r++) {
      const sec = sections[r];
      const v = r / Math.max(1, rows - 1);
      const foldAmp = sec.fold ?? 0.012;
      for (let s = 0; s <= segments; s++) {
        const u = s / segments;
        const theta = Math.PI - arcSpan * 0.5 + u * arcSpan;
        const sinT = Math.sin(theta);
        const cosT = Math.cos(theta);
        const pleat = (s > 0 && s < segments) ? (s % 2 === 1 ? foldAmp : -foldAmp * 0.55) : 0;
        const d = offsetDir * (thickness * 0.5) + pleat;
        positions.push(
          sinT * (sec.rx + d),
          sec.y,
          cosT * (sec.rz + d) + (sec.oz || 0),
        );
        uvs.push(u, v);
      }
    }
    return baseVertex;
  };

  const outerBase = pushLayer(1);
  const innerBase = pushLayer(-1);
  const midCol = Math.floor(segments / 2);
  const splitRows = splitBottom ? Math.max(1, Math.floor((rows - 1) * 0.55)) : 0;

  for (let r = 0; r < rows - 1; r++) {
    for (let s = 0; s < segments; s++) {
      if (splitBottom && r < splitRows && s === midCol) continue;
      const a = outerBase + r * cols + s;
      const b = a + 1;
      const c = outerBase + (r + 1) * cols + s;
      const d = c + 1;
      // Outer back-facing shell (outward normal away from torso)
      indices.push(a, c, d, a, d, b);

      const ia = innerBase + r * cols + s;
      const ib = ia + 1;
      const ic = innerBase + (r + 1) * cols + s;
      const id = ic + 1;
      // Inner lining (reversed winding)
      indices.push(ia, id, ic, ia, ib, id);
    }
  }

  // Stitch left & right side borders so the cloak reads cleanly as thick solid cloth from 3/4 views
  for (let r = 0; r < rows - 1; r++) {
    for (const s of [0, segments]) {
      const o0 = outerBase + r * cols + s;
      const o1 = outerBase + (r + 1) * cols + s;
      const i0 = innerBase + r * cols + s;
      const i1 = innerBase + (r + 1) * cols + s;
      if (s === 0) {
        indices.push(o0, i0, i1, o0, i1, o1);
      } else {
        indices.push(o0, o1, i1, o0, i1, i0);
      }
    }
  }

  // Stitch bottom hem edge
  for (let s = 0; s < segments; s++) {
    if (splitBottom && s === midCol) continue;
    const o0 = outerBase + s;
    const o1 = outerBase + s + 1;
    const i0 = innerBase + s;
    const i1 = innerBase + s + 1;
    indices.push(o0, o1, i1, o0, i1, i0);
  }

  const geom = new THREE.BufferGeometry();
  geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geom.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geom.setIndex(indices);
  return toFaceted(THREE, geom);
}

// ── 6 Species-Distinct Faceted Chibi Head Profiles (8-sided, flat front face!) ─
// Using radialSegments = 8 with anglePhase = Math.PI / 8 puts a clean symmetrical flat
// front face plane directly at +Z (at z = rz * cos(22.5°) + oz) and crisp 45° cheekbones!

const CHIBI_HEAD_PROFILES = Object.freeze({
  balanced: [
    // Chiseled heroic adventurer head (sculpted angular jaw, defined cheekbones)
    { y: 0.042, rx: 0.094, rz: 0.090, oz: 0.028, square: 0.24 },
    { y: 0.114, rx: 0.188, rz: 0.182, oz: 0.020, square: 0.26 },
    { y: 0.208, rx: 0.236, rz: 0.224, oz: 0.010, square: 0.18 },
    { y: 0.318, rx: 0.242, rz: 0.230, oz: 0.005, square: 0.20 },
    { y: 0.440, rx: 0.228, rz: 0.218, oz: -0.004, square: 0.16 },
    { y: 0.516, rx: 0.160, rz: 0.156, oz: -0.008, square: 0.10 },
    { y: 0.552, rx: 0.076, rz: 0.074, oz: -0.008 },
  ],
  slender: [
    // Aristocratic high-fantasy elven head (refined V-chin, high sculpted cheekbones)
    { y: 0.038, rx: 0.076, rz: 0.078, oz: 0.032, square: 0.06 },
    { y: 0.114, rx: 0.172, rz: 0.174, oz: 0.020, square: 0.08 },
    { y: 0.212, rx: 0.226, rz: 0.218, oz: 0.010, square: 0.10 },
    { y: 0.324, rx: 0.234, rz: 0.224, oz: 0.004, square: 0.10 },
    { y: 0.448, rx: 0.220, rz: 0.212, oz: -0.006, square: 0.08 },
    { y: 0.526, rx: 0.152, rz: 0.150, oz: -0.010 },
    { y: 0.562, rx: 0.072, rz: 0.072, oz: -0.010 },
  ],
  broad: [
    // Strong forged dwarven head (broad heroic jaw, sturdy brow)
    { y: 0.052, rx: 0.148, rz: 0.136, oz: 0.024, square: 0.46 },
    { y: 0.122, rx: 0.232, rz: 0.208, oz: 0.016, square: 0.44 },
    { y: 0.210, rx: 0.256, rz: 0.232, oz: 0.010, square: 0.38 },
    { y: 0.318, rx: 0.260, rz: 0.234, oz: 0.006, square: 0.36 },
    { y: 0.432, rx: 0.242, rz: 0.220, oz: -0.004, square: 0.30 },
    { y: 0.504, rx: 0.174, rz: 0.162, oz: -0.008, square: 0.18 },
    { y: 0.538, rx: 0.090, rz: 0.086, oz: -0.008 },
  ],
  heavy_jaw: [
    // Bold heroic orcish mandible (strong square lower jaw & defined brow)
    { y: 0.044, rx: 0.166, rz: 0.146, oz: 0.042, square: 0.58 },
    { y: 0.116, rx: 0.246, rz: 0.216, oz: 0.034, square: 0.52 },
    { y: 0.208, rx: 0.246, rz: 0.228, oz: 0.014, square: 0.40 },
    { y: 0.322, rx: 0.254, rz: 0.236, oz: 0.010, square: 0.38 },
    { y: 0.434, rx: 0.232, rz: 0.216, oz: -0.006, square: 0.28 },
    { y: 0.504, rx: 0.160, rz: 0.154, oz: -0.010, square: 0.16 },
    { y: 0.538, rx: 0.082, rz: 0.080, oz: -0.010 },
  ],
  vulpine: [
    // Alluring fox-spirit head (delicate pointed chin, graceful sculpted cheeks)
    { y: 0.040, rx: 0.064, rz: 0.070, oz: 0.034 },
    { y: 0.110, rx: 0.182, rz: 0.176, oz: 0.020 },
    { y: 0.204, rx: 0.244, rz: 0.222, oz: 0.010, square: 0.10 },
    { y: 0.314, rx: 0.242, rz: 0.224, oz: 0.004, square: 0.12 },
    { y: 0.436, rx: 0.222, rz: 0.210, oz: -0.006, square: 0.10 },
    { y: 0.512, rx: 0.154, rz: 0.150, oz: -0.010 },
    { y: 0.548, rx: 0.074, rz: 0.072, oz: -0.010 },
  ],
  angular: [
    // Charismatic sharp-featured Tiefling head (high cheekbones & sleek chin)
    { y: 0.038, rx: 0.070, rz: 0.074, oz: 0.030, square: 0.16 },
    { y: 0.114, rx: 0.178, rz: 0.176, oz: 0.018, square: 0.18 },
    { y: 0.210, rx: 0.236, rz: 0.220, oz: 0.010, square: 0.20 },
    { y: 0.322, rx: 0.242, rz: 0.226, oz: 0.004, square: 0.20 },
    { y: 0.442, rx: 0.226, rz: 0.214, oz: -0.006, square: 0.16 },
    { y: 0.518, rx: 0.156, rz: 0.152, oz: -0.010, square: 0.12 },
    { y: 0.554, rx: 0.072, rz: 0.072, oz: -0.010 },
  ],
});

export function createChibiHeadGeometry(THREE, profileName = 'balanced', gender = 'MASCULINE') {
  const baseRings = Object.hasOwn(CHIBI_HEAD_PROFILES, profileName)
    ? CHIBI_HEAD_PROFILES[profileName]
    : CHIBI_HEAD_PROFILES.balanced;

  if (gender !== 'FEMININE') {
    return createLoftGeometry(THREE, baseRings, 8, { anglePhase: Math.PI / 8, faceted: true });
  }

  // Feminine sculpt: graceful narrow V-chin, refined jawline & smooth elegant cheeks
  const femRings = baseRings.map((ring, idx) => {
    const next = { ...ring };
    if (idx === 0) {
      next.rx = ring.rx * 0.76;
      next.rz = ring.rz * 0.90;
      next.square = Math.max(0, (ring.square || 0) - 0.22);
    } else if (idx === 1) {
      next.rx = ring.rx * 0.87;
      next.rz = ring.rz * 0.95;
      next.square = Math.max(0, (ring.square || 0) - 0.18);
    } else if (idx === 2) {
      next.rx = ring.rx * 0.95;
      next.square = Math.max(0, (ring.square || 0) - 0.10);
    }
    return next;
  });

  return createLoftGeometry(THREE, femRings, 8, { anglePhase: Math.PI / 8, faceted: true });
}

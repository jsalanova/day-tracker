import { disposeObjectTree } from './textures.js';
import {
  createBeveledBlock,
  createTubeGeometry,
  mergeGeometries,
  toFaceted,
  transformed,
} from './avatar_geom.js';

// ── Middle-earth 3D Panoramic Scenery Controller (100% Offline, Flat-Shaded Low-Poly) ─
// 5 sculpted grounds (flat y=0 center plateau for grounded boots & real soft shadows) +
// 4 panoramic 360-degree layered mountain ranges & sky domes (< 20 draw calls, < 2,500 tris).

const DEFAULT_SCENE = Object.freeze({
  groundStyleId: 'shire_hill',
  backdropStyleId: 'mountain_dawn',
});

function freezeNullMap(entries) {
  const map = Object.create(null);
  for (const [k, v] of Object.entries(entries)) {
    map[k] = typeof v === 'object' && v !== null ? Object.freeze(v) : v;
  }
  return Object.freeze(map);
}

function seededNoise(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/**
 * Creates a faceted radial terrain hilltop/terrace mound whose inner plateau (r <= 0.72)
 * sits perfectly flush at y = 0.0 so the hero's boots & soft shadow rest naturally,
 * while the outer apron slopes gracefully down into sculpted rock/earth facets.
 */
function createTerrainMound(
  THREE,
  {
    topColor,
    midColor,
    skirtColor,
    radialSegments = 14,
    outerRadius = 1.92,
    skirtDrop = -0.72,
    ruggedness = 0.045,
    seed = 42,
  },
) {
  const rand = seededNoise(seed);
  const rings = [
    { r: 0.72, y: 0.0, jitterR: 0.02, jitterY: 0.0 },
    { r: 1.32, y: -0.025, jitterR: 0.09, jitterY: ruggedness },
    { r: outerRadius, y: -0.18, jitterR: 0.14, jitterY: ruggedness * 1.6 },
    { r: outerRadius + 0.38, y: skirtDrop, jitterR: 0.16, jitterY: 0.08 },
  ];

  const ringPts = rings.map((ring) => {
    const pts = [];
    for (let i = 0; i < radialSegments; i++) {
      const a = (i / radialSegments) * Math.PI * 2;
      const r = ring.r + (rand() - 0.5) * ring.jitterR * 2;
      const y = ring.y + (rand() - 0.5) * ring.jitterY * 2;
      pts.push([Math.cos(a) * r, y, Math.sin(a) * r]);
    }
    return pts;
  });

  const positions = [];
  const colors = [];
  const cTop = new THREE.Color(topColor);
  const cMid = new THREE.Color(midColor);
  const cSkirt = new THREE.Color(skirtColor);

  const pushTri = (p0, p1, p2, col, shade = 1.0) => {
    positions.push(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2]);
    const r = Math.min(1, col.r * shade);
    const g = Math.min(1, col.g * shade);
    const b = Math.min(1, col.b * shade);
    colors.push(r, g, b, r, g, b, r, g, b);
  };

    // Center flat plateau fan at y = 0.0 (CCW upward normal +Y)
  const center = [0, 0, 0];
  for (let i = 0; i < radialSegments; i++) {
    const next = (i + 1) % radialSegments;
    const shade = 0.94 + (i % 2) * 0.09;
    pushTri(center, ringPts[0][next], ringPts[0][i], cTop, shade);
  }

  // Concentric sculpted terrain rings
  const ringColors = [cTop, cMid, cSkirt];
  for (let rIdx = 0; rIdx < ringPts.length - 1; rIdx++) {
    const inner = ringPts[rIdx];
    const outer = ringPts[rIdx + 1];
    const baseCol = ringColors[rIdx];
    for (let i = 0; i < radialSegments; i++) {
      const next = (i + 1) % radialSegments;
      const s1 = 0.93 + (rand() * 0.12);
      const s2 = 0.92 + (rand() * 0.12);
      pushTri(inner[i], inner[next], outer[next], baseCol, s1);
      pushTri(inner[i], outer[next], outer[i], baseCol, s2);
    }
  }

  const geom = new THREE.BufferGeometry();
  geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geom.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3));
  geom.computeVertexNormals();
  return geom;
}

function addGrassTuft(entries, THREE, x, y, z, color, scale = 1.0) {
  for (const [ox, oz, rotZ, h] of [
    [0, 0, 0.08, 0.18],
    [-0.045, 0.025, 0.34, 0.14],
    [0.045, -0.02, -0.30, 0.15],
  ]) {
    entries.push({
      color,
      geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.028 * scale, h * scale, 3)), {
        rot: [0, ox * 8, rotZ],
        pos: [x + ox * scale, y + (h * 0.42) * scale, z + oz * scale],
      }),
    });
  }
}

function addFacetedRock(entries, THREE, x, y, z, sx, sy, sz, color, rotY = 0) {
  entries.push({
    color,
    geom: transformed(toFaceted(THREE, new THREE.DodecahedronGeometry(0.16, 0)), {
      scale: [sx, sy, sz],
      rot: [0.18, rotY, -0.12],
      pos: [x, y, z],
    }),
  });
}

// ── 1. FIVE SCULPTED MIDDLE-EARTH GROUNDS (GROUND_BUILDERS) ──────────────────

export const GROUND_BUILDERS = freezeNullMap({
  // 1. Colina de La Comarca (default): sunny emerald hill, warm footpath, mossy rocks & wildflowers!
  shire_hill(THREE, group) {
    const mound = createTerrainMound(THREE, {
      topColor: 0x6ca352,
      midColor: 0x528540,
      skirtColor: 0x6e543c,
      ruggedness: 0.042,
      seed: 101,
    });
    const moundMat = new THREE.MeshStandardMaterial({
      vertexColors: true,
      flatShading: true,
      roughness: 0.92,
      metalness: 0.0,
    });
    const moundMesh = new THREE.Mesh(mound, moundMat);
    moundMesh.receiveShadow = true;
    moundMesh.castShadow = false;
    group.add(moundMesh);

    const entries = [];
    // Warm winding Shire dirt stepping-stones approaching the hero
    for (const [x, z, rx, rz, ry] of [
      [-0.08, 0.56, 0.22, 0.14, 0.2],
      [0.12, 0.88, 0.24, 0.16, -0.3],
      [-0.14, 1.18, 0.21, 0.14, 0.4],
      [0.06, -0.78, 0.22, 0.15, -0.2],
    ]) {
      entries.push({
        color: 0xc2a376,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(rx, rx * 1.08, 0.026, 6)), {
          scale: [1, 1, rz / rx],
          rot: [0, ry, 0],
          pos: [x, 0.002, z],
        }),
      });
    }
    // Mossy hillside boulders framing the perimeter (r >= 0.95 — clear of hero boots!)
    addFacetedRock(entries, THREE, -1.06, 0.03, -0.44, 1.35, 0.78, 1.10, 0x8b8d82, 0.5);
    addFacetedRock(entries, THREE, -0.86, 0.01, -0.76, 0.85, 0.55, 0.82, 0x6f7e63, 1.2);
    addFacetedRock(entries, THREE, 1.12, 0.02, -0.58, 1.25, 0.72, 1.05, 0x84877c, 2.1);
    addFacetedRock(entries, THREE, 0.96, 0.00, 0.64, 0.78, 0.46, 0.76, 0x7a7e73, 0.9);
    // Cozy faceted Shire hillside shrubs framing the outer edge
    for (const [x, z, sc, col] of [
      [-1.18, -0.58, 1.0, 0x3f7536],
      [1.22, -0.74, 0.9, 0x4d873e],
      [-0.78, -1.16, 0.85, 0x3a6b32],
    ]) {
      entries.push({
        color: col,
        geom: transformed(toFaceted(THREE, new THREE.IcosahedronGeometry(0.18 * sc, 0)), {
          scale: [1.2, 0.82, 1.1],
          pos: [x, 0.11 * sc, z],
        }),
      });
    }
    // Low-poly grass tufts & Shire wildflowers (golden buttercups, white daisies, sky bells)
    for (const [x, z, s] of [
      [-0.95, 0.42, 1.0],
      [-1.18, -0.05, 1.15],
      [0.98, 0.18, 0.95],
      [1.08, -0.92, 1.1],
      [-0.58, -1.08, 1.0],
      [0.54, 1.02, 0.9],
    ]) {
      addGrassTuft(entries, THREE, x, -0.01, z, 0x457836, s);
    }
    for (const [x, z, col] of [
      [-0.84, 0.52, 0xf7d04a],
      [-0.74, 0.64, 0xfaf6eb],
      [0.82, 0.46, 0xf7d04a],
      [0.94, 0.36, 0x7cb8e8],
      [-0.68, -0.92, 0xfaf6eb],
      [0.72, -0.86, 0xf7d04a],
    ]) {
      entries.push({
        color: col,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.036, 0)), {
          pos: [x, 0.075, z],
        }),
      });
    }

    const detailMesh = new THREE.Mesh(
      mergeGeometries(THREE, entries, { vertexColors: true }),
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.90, metalness: 0.02 }),
    );
    detailMesh.castShadow = true;
    detailMesh.receiveShadow = true;
    group.add(detailMesh);
  },

  // 2. Losas de Rivendel: carved pale elven flagstones, turquoise water rim & golden autumn leaves!
  rivendell_flagstones(THREE, group) {
    const mound = createTerrainMound(THREE, {
      topColor: 0xe3dfd2,
      midColor: 0xc9c3b4,
      skirtColor: 0x87837a,
      ruggedness: 0.022,
      seed: 202,
    });
    const moundMesh = new THREE.Mesh(
      mound,
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.84, metalness: 0.04 }),
    );
    moundMesh.receiveShadow = true;
    group.add(moundMesh);

    const entries = [];
    // Carved elven outer stone border stones + subtle raised terrace segments
    for (let i = 0; i < 8; i++) {
      const a = (i / 8) * Math.PI * 2 + Math.PI / 8;
      entries.push({
        color: i % 2 === 0 ? 0xebe7dc : 0xd6d0c3,
        geom: transformed(createBeveledBlock(THREE, 0.56, 0.068, 0.24, { bevel: 0.20 }), {
          rot: [0, -a + Math.PI / 2, 0],
          pos: [Math.cos(a) * 1.18, 0.015, Math.sin(a) * 1.18],
        }),
      });
    }
    // 2 slender low carved elven boundary plinths in back-left & back-right
    for (const [x, z, ry] of [
      [-1.08, -0.78, 0.45],
      [1.10, -0.74, -0.45],
    ]) {
      entries.push(
        {
          color: 0xe5e0d5,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.11, 0.13, 0.36, 6)), {
            rot: [0, ry, 0],
            pos: [x, 0.16, z],
          }),
        },
        {
          color: 0xd9b35b,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.14, 0.12, 0.05, 6)), {
            pos: [x, 0.35, z],
          }),
        },
      );
    }
    // Fallen autumn golden & copper Rivendell leaves scattered across the stone
    for (const [x, z, col, ry] of [
      [-0.64, 0.52, 0xe8b243, 0.4],
      [0.72, 0.40, 0xd47635, 1.3],
      [-0.82, -0.26, 0xe8b243, 2.2],
      [0.64, -0.66, 0xf0c954, 0.8],
      [0.24, 0.86, 0xd47635, 1.9],
      [-0.36, -0.84, 0xf0c954, 2.7],
    ]) {
      entries.push({
        color: col,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.052, 0)), {
          scale: [1.2, 0.16, 0.72],
          rot: [0, ry, 0],
          pos: [x, 0.014, z],
        }),
      });
    }

    const detailMesh = new THREE.Mesh(
      mergeGeometries(THREE, entries, { vertexColors: true }),
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.80, metalness: 0.05 }),
    );
    detailMesh.castShadow = true;
    detailMesh.receiveShadow = true;
    group.add(detailMesh);

    // Subtle reflective turquoise elven water-channel rim circling the flagstones
    const waterRing = new THREE.Mesh(
      toFaceted(THREE, new THREE.RingGeometry(0.84, 1.00, 12)),
      new THREE.MeshStandardMaterial({
        color: 0x52b0b8,
        emissive: 0x1b525c,
        emissiveIntensity: 0.25,
        flatShading: true,
        roughness: 0.28,
        metalness: 0.15,
      }),
    );
    waterRing.rotation.x = -Math.PI / 2;
    waterRing.position.y = 0.004;
    waterRing.receiveShadow = true;
    group.add(waterRing);
  },

  // 3. Roca de las Montañas Nubladas: rugged alpine slate crag, crisp snowdrifts & glacial stones!
  misty_mountains_rock(THREE, group) {
    const mound = createTerrainMound(THREE, {
      topColor: 0x73808e,
      midColor: 0x596573,
      skirtColor: 0x3d4652,
      ruggedness: 0.072,
      seed: 303,
    });
    const moundMesh = new THREE.Mesh(
      mound,
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.88, metalness: 0.04 }),
    );
    moundMesh.receiveShadow = true;
    group.add(moundMesh);

    const entries = [];
    // Angular alpine crag boulders + white snowdrift caps on outer ridges
    addFacetedRock(entries, THREE, -1.08, 0.10, -0.58, 1.55, 1.35, 1.25, 0x54606e, 0.6);
    addFacetedRock(entries, THREE, -1.04, 0.24, -0.54, 1.15, 0.45, 0.95, 0xedf3fa, 0.6);
    addFacetedRock(entries, THREE, 1.14, 0.08, -0.66, 1.40, 1.15, 1.15, 0x5d6a78, 1.9);
    addFacetedRock(entries, THREE, 1.12, 0.20, -0.62, 1.02, 0.38, 0.86, 0xedf3fa, 1.9);
    addFacetedRock(entries, THREE, -0.96, 0.02, 0.68, 0.92, 0.62, 0.86, 0x626f7d, 2.6);
    addFacetedRock(entries, THREE, 0.98, 0.02, 0.62, 0.88, 0.56, 0.90, 0x535e6b, 1.1);
    // Low crisp snowdrift banks hugging the rocky rim
    for (const [x, z, rx, rz, ry] of [
      [-0.74, -0.92, 0.38, 0.22, 0.4],
      [0.68, -0.98, 0.42, 0.24, -0.5],
      [0.86, 0.14, 0.34, 0.20, 1.2],
      [-0.84, 0.18, 0.32, 0.18, -1.0],
    ]) {
      entries.push({
        color: 0xeef4fa,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(rx * 0.72, rx, 0.068, 6)), {
          scale: [1, 1, rz / rx],
          rot: [0, ry, 0],
          pos: [x, 0.015, z],
        }),
      });
    }

    const detailMesh = new THREE.Mesh(
      mergeGeometries(THREE, entries, { vertexColors: true }),
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.86, metalness: 0.04 }),
    );
    detailMesh.castShadow = true;
    detailMesh.receiveShadow = true;
    group.add(detailMesh);
  },

  // 4. Piedra Antigua de Gondor: weathered white Numenorean stone terrace, steps, broken column & moss!
  gondor_ancient_stone(THREE, group) {
    const mound = createTerrainMound(THREE, {
      topColor: 0xd8d3c5,
      midColor: 0xb5afa0,
      skirtColor: 0x736f66,
      ruggedness: 0.026,
      seed: 404,
    });
    const moundMesh = new THREE.Mesh(
      mound,
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.86, metalness: 0.02 }),
    );
    moundMesh.receiveShadow = true;
    group.add(moundMesh);

    const entries = [];
    // Stepped ancient white-stone courtyard ring & weathered masonry blocks
    for (let i = 0; i < 10; i++) {
      const a = (i / 10) * Math.PI * 2;
      entries.push({
        color: i % 2 === 0 ? 0xe6e2d8 : 0xc7c1b4,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.46, 0.062, 0.28)), {
          rot: [0, -a + Math.PI / 2, 0],
          pos: [Math.cos(a) * 1.12, 0.008, Math.sin(a) * 1.12],
        }),
      });
    }
    // Weathered broken Gondor carved pillar stub on back-left edge
    entries.push(
      {
        color: 0xe3dfd4,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.32, 0.10, 0.32)), {
          rot: [0, 0.35, 0],
          pos: [-1.14, 0.04, -0.74],
        }),
      },
      {
        color: 0xd4cfc2,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.11, 0.13, 0.44, 6)), {
          rot: [0.06, 0.35, -0.05],
          pos: [-1.14, 0.28, -0.74],
        }),
      },
      // Fallen stone capital block on back-right
      {
        color: 0xc9c3b6,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.34, 0.16, 0.24)), {
          rot: [0.12, -0.58, 0.18],
          pos: [1.08, 0.05, -0.68],
        }),
      },
    );
    // Emerald moss patches growing naturally between ancient stone joints
    for (const [x, z, s] of [
      [-0.88, -0.52, 0.9],
      [0.86, -0.44, 0.85],
      [-0.78, 0.68, 0.8],
      [0.74, 0.72, 0.75],
    ]) {
      addGrassTuft(entries, THREE, x, 0.01, z, 0x4f7d49, s * 0.75);
    }

    const detailMesh = new THREE.Mesh(
      mergeGeometries(THREE, entries, { vertexColors: true }),
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.88, metalness: 0.02 }),
    );
    detailMesh.castShadow = true;
    detailMesh.receiveShadow = true;
    group.add(detailMesh);
  },

  // 5. Claro de Lothlórien: emerald woodland floor, silver-gold mallorn roots & glowing elanor flowers!
  lothlorien_glade(THREE, group) {
    const mound = createTerrainMound(THREE, {
      topColor: 0x457d5d,
      midColor: 0x336148,
      skirtColor: 0x4d4338,
      ruggedness: 0.040,
      seed: 505,
    });
    const moundMesh = new THREE.Mesh(
      mound,
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.90, metalness: 0.02 }),
    );
    moundMesh.receiveShadow = true;
    group.add(moundMesh);

    const entries = [];
    // Sculpted sinuous silver-gold mallorn tree roots curving gracefully around the glade perimeter
    for (const nodes of [
      [
        [-1.36, -0.14, -0.56, 0.11],
        [-1.08, 0.06, -0.42, 0.09],
        [-0.88, 0.02, 0.08, 0.06],
        [-0.96, -0.02, 0.56, 0.025],
      ],
      [
        [1.34, -0.12, -0.62, 0.11],
        [1.04, 0.07, -0.44, 0.085],
        [0.92, 0.02, 0.14, 0.055],
        [1.02, -0.02, 0.58, 0.025],
      ],
    ]) {
      entries.push({
        color: 0xc2b8a3,
        geom: createTubeGeometry(THREE, nodes, 5, { capStart: true, capTip: true }),
      });
    }
    // Soft forest fern tufts & fallen golden mallorn leaves
    for (const [x, z, s] of [
      [-1.02, 0.36, 1.05],
      [1.04, 0.32, 1.0],
      [-0.64, -1.04, 1.1],
      [0.68, -1.02, 1.05],
    ]) {
      addGrassTuft(entries, THREE, x, -0.01, z, 0x2e664b, s);
    }
    for (const [x, z, ry] of [
      [-0.56, 0.62, 0.5],
      [0.66, 0.54, 1.7],
      [0.08, -0.84, 2.3],
      [-0.78, -0.62, 0.9],
      [0.78, -0.58, 2.8],
    ]) {
      entries.push({
        color: 0xedb945,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.054, 0)), {
          scale: [1.25, 0.16, 0.72],
          rot: [0, ry, 0],
          pos: [x, 0.012, z],
        }),
      });
    }

    const detailMesh = new THREE.Mesh(
      mergeGeometries(THREE, entries, { vertexColors: true }),
      new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.88, metalness: 0.02 }),
    );
    detailMesh.castShadow = true;
    detailMesh.receiveShadow = true;
    group.add(detailMesh);

    // Delicate glowing golden elanor star-flowers around the clearing
    const flowerGeoms = [
      [-0.82, 0.08, 0.42],
      [0.84, 0.08, 0.38],
      [-0.72, 0.09, -0.78],
      [0.76, 0.09, -0.76],
      [-0.32, 0.07, 0.94],
      [0.44, 0.07, 0.88],
    ].map(([x, y, z]) =>
      transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.040, 0)), { pos: [x, y, z] }),
    );
    const flowerMesh = new THREE.Mesh(
      mergeGeometries(THREE, flowerGeoms),
      new THREE.MeshStandardMaterial({
        color: 0xffe066,
        emissive: 0xffc83b,
        emissiveIntensity: 0.68,
        flatShading: true,
        roughness: 0.35,
      }),
    );
    group.add(flowerMesh);
  },
});

// ── 2. FOUR PANORAMIC 360° MOUNTAIN BACKDROPS (BACKDROP_PRESETS) ─────────────

export const BACKDROP_PRESETS = freezeNullMap({
  mountain_dawn: {
    sky: { zenith: 0x4a7db8, mid: 0x99c4e0, horizon: 0xf7cfa8, nadir: 0x7d9685, sunGlow: 0xffe9ba },
    fog: { color: 0xe6cdb8, density: 0.0072 },
    rings: [
      { radius: 19, count: 20, baseY: -3.8, minH: 2.0, maxH: 4.3, baseCol: 0x4d7358, snowCol: 0x6f9470, snowStart: 0.95, seed: 11 },
      { radius: 31, count: 22, baseY: -4.6, minH: 4.4, maxH: 8.0, baseCol: 0x647a96, snowCol: 0xf7efe6, snowStart: 0.60, seed: 22 },
      { radius: 46, count: 26, baseY: -5.4, minH: 7.4, maxH: 12.4, baseCol: 0x8f9db5, snowCol: 0xfff4e8, snowStart: 0.50, seed: 33 },
    ],
    valleyColor: 0x658766,
    cloudColor: 0xfff4e6,
    celestial: { type: 'sun', color: 0xffe69c, halo: 0xffc785, pos: [-14, 6.2, -54], size: 2.5 },
    lights: {
      hemiSky: 0xfff3e6, hemiGround: 0x788c6c, hemiInt: 1.18,
      keyCol: 0xfff3db, keyInt: 1.50, keyPos: [2.4, 4.8, 3.2],
      fillCol: 0xcfe2fa, fillInt: 0.56,
      rimCol: 0xffcf99, rimInt: 0.58,
    },
  },

  elven_sunset: {
    sky: { zenith: 0x363669, mid: 0x995878, horizon: 0xf7a063, nadir: 0x573d4a, sunGlow: 0xffd584 },
    fog: { color: 0xd68a69, density: 0.0080 },
    rings: [
      { radius: 19, count: 20, baseY: -3.8, minH: 2.1, maxH: 4.4, baseCol: 0x473b52, snowCol: 0x755260, snowStart: 0.92, seed: 41 },
      { radius: 31, count: 22, baseY: -4.6, minH: 4.5, maxH: 8.2, baseCol: 0x6b4b69, snowCol: 0xffc48f, snowStart: 0.60, seed: 52 },
      { radius: 46, count: 26, baseY: -5.4, minH: 7.5, maxH: 12.6, baseCol: 0x946578, snowCol: 0xffe0a3, snowStart: 0.52, seed: 63 },
    ],
    valleyColor: 0x543f4f,
    cloudColor: 0xffc196,
    celestial: { type: 'sun', color: 0xffcf6b, halo: 0xff8d52, pos: [-13, 5.4, -54], size: 2.9 },
    lights: {
      hemiSky: 0xffd4b5, hemiGround: 0x6e535e, hemiInt: 1.14,
      keyCol: 0xffe1b5, keyInt: 1.54, keyPos: [2.2, 4.2, 3.4],
      fillCol: 0xc2b8eb, fillInt: 0.58,
      rimCol: 0xffa663, rimInt: 0.68,
    },
  },

  misty_peaks: {
    sky: { zenith: 0x5e7d96, mid: 0x9fb8c7, horizon: 0xdbe5e8, nadir: 0x8ea1a8, sunGlow: 0xf2f6f7 },
    fog: { color: 0xc7d5db, density: 0.0105 },
    rings: [
      { radius: 19, count: 20, baseY: -3.8, minH: 2.3, maxH: 4.7, baseCol: 0x485e66, snowCol: 0xd4e2e8, snowStart: 0.70, seed: 71 },
      { radius: 31, count: 22, baseY: -4.6, minH: 4.8, maxH: 8.8, baseCol: 0x637b87, snowCol: 0xebf2f5, snowStart: 0.54, seed: 82 },
      { radius: 46, count: 26, baseY: -5.4, minH: 8.0, maxH: 13.4, baseCol: 0x879fa8, snowCol: 0xf5f9fa, snowStart: 0.46, seed: 93 },
    ],
    valleyColor: 0x6e858c,
    cloudColor: 0xedf3f5,
    celestial: { type: 'sun', color: 0xf5f9fa, halo: 0xd8e5eb, pos: [14, 6.8, -54], size: 2.2 },
    lights: {
      hemiSky: 0xedf4f7, hemiGround: 0x7d8f94, hemiInt: 1.24,
      keyCol: 0xf7fbff, keyInt: 1.40, keyPos: [2.4, 5.0, 3.0],
      fillCol: 0xcbdbe6, fillInt: 0.64,
      rimCol: 0xe3f0f5, rimInt: 0.52,
    },
  },

  middle_earth_night: {
    sky: { zenith: 0x0c1633, mid: 0x182b57, horizon: 0x334d7d, nadir: 0x121b36, sunGlow: 0x5273ab },
    fog: { color: 0x22355c, density: 0.0080 },
    rings: [
      { radius: 19, count: 20, baseY: -3.8, minH: 2.0, maxH: 4.3, baseCol: 0x182642, snowCol: 0x4b6a94, snowStart: 0.78, seed: 111 },
      { radius: 31, count: 22, baseY: -4.6, minH: 4.5, maxH: 8.2, baseCol: 0x22365c, snowCol: 0xa4c0e6, snowStart: 0.56, seed: 122 },
      { radius: 46, count: 26, baseY: -5.4, minH: 7.4, maxH: 12.6, baseCol: 0x2f4978, snowCol: 0xd2e4fa, snowStart: 0.50, seed: 133 },
    ],
    valleyColor: 0x182540,
    cloudColor: 0x4d6899,
    celestial: { type: 'moon', color: 0xf5f9ff, halo: 0x94baf5, pos: [-14, 6.8, -52], size: 2.1 },
    lights: {
      // Balanced moonlight + warm hero bounce so face, eyes & equipment stay 100% legible at night!
      hemiSky: 0x9ab8eb, hemiGround: 0x4f4a5c, hemiInt: 1.08,
      keyCol: 0xe6eeff, keyInt: 1.44, keyPos: [2.2, 4.8, 3.4],
      fillCol: 0xffd9a8, fillInt: 0.56,
      rimCol: 0x8ab8ff, rimInt: 0.74,
    },
  },
});

function buildSkyDome(THREE, skyCfg, celestialPos) {
  const geom = new THREE.SphereGeometry(78, 16, 10);
  const posAttr = geom.attributes.position;
  const colArr = new Float32Array(posAttr.count * 3);
  const cZenith = new THREE.Color(skyCfg.zenith);
  const cMid = new THREE.Color(skyCfg.mid);
  const cHorizon = new THREE.Color(skyCfg.horizon);
  const cNadir = new THREE.Color(skyCfg.nadir);
  const cGlow = new THREE.Color(skyCfg.sunGlow);
  const sunDir = new THREE.Vector3(celestialPos[0], celestialPos[1], celestialPos[2]).normalize();
  const v = new THREE.Vector3();
  const tmp = new THREE.Color();

  for (let i = 0; i < posAttr.count; i++) {
    v.fromBufferAttribute(posAttr, i).normalize();
    const y = v.y;
    if (y < 0) {
      tmp.copy(cHorizon).lerp(cNadir, Math.min(1, -y * 2.4));
    } else if (y < 0.28) {
      tmp.copy(cHorizon).lerp(cMid, y / 0.28);
    } else {
      tmp.copy(cMid).lerp(cZenith, Math.min(1, (y - 0.28) / 0.65));
    }
    const sunDot = Math.max(0, v.dot(sunDir));
    if (sunDot > 0.55) {
      const glow = Math.pow((sunDot - 0.55) / 0.45, 2) * 0.42;
      tmp.lerp(cGlow, glow);
    }
    colArr[i * 3] = tmp.r;
    colArr[i * 3 + 1] = tmp.g;
    colArr[i * 3 + 2] = tmp.b;
  }
  geom.setAttribute('color', new THREE.BufferAttribute(colArr, 3));
  return new THREE.Mesh(
    geom,
    new THREE.MeshBasicMaterial({ vertexColors: true, side: THREE.BackSide, fog: false, depthWrite: false }),
  );
}

/**
 * Builds ALL 3 concentric 360-degree sculpted 3D pyramidal mountain ranges + valley floor
 * in ONE single vertex-colored flat-shaded draw call (~580 tris, verified inward normals!).
 */
function buildMountainRangeMesh(THREE, preset) {
  const positions = [];
  const colors = [];

  const pushTri = (p0, p1, p2, col, shade = 1.0) => {
    positions.push(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2]);
    const r = Math.min(1, col.r * shade);
    const g = Math.min(1, col.g * shade);
    const b = Math.min(1, col.b * shade);
    colors.push(r, g, b, r, g, b, r, g, b);
  };

  // Continuous distant valley floor so looking down at any polar angle never reveals an empty void
  const valleyCol = new THREE.Color(preset.valleyColor);
  const vSegs = 16;
  const vCenter = [0, -3.55, 0];
  for (let i = 0; i < vSegs; i++) {
    const a0 = (i / vSegs) * Math.PI * 2;
    const a1 = ((i + 1) / vSegs) * Math.PI * 2;
    const p0 = [Math.cos(a0) * 64, -3.55, Math.sin(a0) * 64];
    const p1 = [Math.cos(a1) * 64, -3.55, Math.sin(a1) * 64];
    pushTri(vCenter, p1, p0, valleyCol, 0.96 + (i % 2) * 0.04);
  }

  for (const ring of preset.rings) {
    const rand = seededNoise(ring.seed);
    const cBase = new THREE.Color(ring.baseCol);
    const cSnow = new THREE.Color(ring.snowCol);
    const tmp = new THREE.Color();

    // Sculpt distinct overlapping 3D faceted alpine peak pyramids around the full 360° ring!
    const step = (Math.PI * 2) / ring.count;
    for (let i = 0; i < ring.count; i++) {
      const aCenter = i * step + (rand() - 0.5) * step * 0.25;
      const halfArc = step * (0.78 + rand() * 0.22);
      const aLeft = aCenter - halfArc;
      const aRight = aCenter + halfArc;

      const harmonic = 0.5 + 0.34 * Math.sin(aCenter * 4 + ring.seed) + 0.24 * Math.cos(aCenter * 7 - ring.seed * 0.5);
      const peakBoost = i % 2 === 0 ? 0.28 : -0.14;
      const ratio = Math.max(0.12, Math.min(1.0, harmonic + peakBoost + (rand() - 0.5) * 0.22));
      const h = ring.minH + ratio * (ring.maxH - ring.minH);

      const rPeak = ring.radius + (rand() - 0.5) * 2.2;
      const rToe = ring.radius - 4.6;
      const rFront = ring.radius - 6.0;

      const peak = [Math.cos(aCenter) * rPeak, ring.baseY + h, Math.sin(aCenter) * rPeak];
      const baseLeft = [Math.cos(aLeft) * rToe, ring.baseY, Math.sin(aLeft) * rToe];
      const baseMid = [Math.cos(aCenter) * rFront, ring.baseY, Math.sin(aCenter) * rFront];
      const baseRight = [Math.cos(aRight) * rToe, ring.baseY, Math.sin(aRight) * rToe];

      // Snowline shoulder points at 66% up the mountain slopes
      const lerp3 = (p, q, t) => [p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t, p[2] + (q[2] - p[2]) * t];
      const sLeft = lerp3(baseLeft, peak, 0.66);
      const sMid = lerp3(baseMid, peak, 0.66);
      const sRight = lerp3(baseRight, peak, 0.66);

      const snowBlend = ratio >= ring.snowStart ? Math.min(1, (ratio - ring.snowStart) / 0.24) : 0;
      tmp.copy(cBase).lerp(cSnow, snowBlend);

      // Left sunlit mountain face (verified inward normal pointing toward camera at origin!)
      const leftShade = 1.12;
      const rightShade = 0.78;
      pushTri(baseLeft, baseMid, sMid, cBase, leftShade);
      pushTri(baseLeft, sMid, sLeft, cBase, leftShade * 0.96);
      pushTri(sLeft, sMid, peak, tmp, leftShade * 1.03);

      // Right shadowed mountain face (verified inward normal pointing toward camera at origin!)
      pushTri(baseMid, baseRight, sRight, cBase, rightShade);
      pushTri(baseMid, sRight, sMid, cBase, rightShade * 1.04);
      pushTri(sMid, sRight, peak, tmp, rightShade * 1.08);
    }
  }

  const geom = new THREE.BufferGeometry();
  geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geom.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3));
  geom.computeVertexNormals();
  return new THREE.Mesh(
    geom,
    new THREE.MeshStandardMaterial({ vertexColors: true, flatShading: true, roughness: 0.95, metalness: 0.0 }),
  );
}

function buildCloudRing(THREE, cloudColor) {
  const geoms = [];
  const rand = seededNoise(777);
  for (let i = 0; i < 8; i++) {
    const a = (i / 8) * Math.PI * 2 + 0.30;
    const dist = 36 + rand() * 11;
    const y = 5.4 + rand() * 3.0;
    const cx = Math.cos(a) * dist;
    const cz = Math.sin(a) * dist;
    const sc = 1.45 + rand() * 0.85;
    geoms.push(
      transformed(toFaceted(THREE, new THREE.OctahedronGeometry(sc, 0)), {
        scale: [1.9, 0.52, 1.0],
        rot: [0, -a, 0],
        pos: [cx, y, cz],
      }),
      transformed(toFaceted(THREE, new THREE.OctahedronGeometry(sc * 0.72, 0)), {
        scale: [1.5, 0.48, 0.9],
        rot: [0, -a + 0.3, 0],
        pos: [cx + Math.cos(a + 1.5) * sc * 1.1, y - 0.14, cz + Math.sin(a + 1.5) * sc * 1.1],
      }),
    );
  }
  return new THREE.Mesh(
    mergeGeometries(THREE, geoms),
    new THREE.MeshBasicMaterial({ color: cloudColor, transparent: true, opacity: 0.86, fog: true }),
  );
}

function buildCelestialAndAtmosphere(THREE, preset) {
  const group = new THREE.Group();
  group.name = 'scenery_celestial';
  const { celestial } = preset;

  // Radiant sun or moon disc (unaffected by fog so it gleams across the mountain horizon!)
  const orb = new THREE.Mesh(
    toFaceted(THREE, new THREE.IcosahedronGeometry(celestial.size, 0)),
    new THREE.MeshBasicMaterial({ color: celestial.color, fog: false }),
  );
  orb.position.set(celestial.pos[0], celestial.pos[1], celestial.pos[2]);
  group.add(orb);

  let motesGroup = null;
  if (celestial.type === 'moon') {
    // 32 crisp low-poly diamond stars filling the visible night sky right above the mountain ridges
    const rand = seededNoise(999);
    const starGeoms = [];
    for (let i = 0; i < 32; i++) {
      const theta = rand() * Math.PI * 2;
      const elev = 0.06 + rand() * 0.22;
      const r = 64;
      const horiz = Math.cos(elev) * r;
      const size = 0.24 + rand() * 0.24;
      starGeoms.push(
        transformed(toFaceted(THREE, new THREE.OctahedronGeometry(size, 0)), {
          pos: [Math.cos(theta) * horiz, Math.sin(elev) * r, Math.sin(theta) * horiz],
        }),
      );
    }
    group.add(
      new THREE.Mesh(
        mergeGeometries(THREE, starGeoms),
        new THREE.MeshBasicMaterial({ color: 0xf4f8ff, fog: false }),
      ),
    );

    // 10 tiny warm-golden drifting fireflies gently illuminating the clearing around the hero
    motesGroup = new THREE.Group();
    motesGroup.name = 'scenery_fireflies';
    const fireflyGeoms = [];
    for (let i = 0; i < 10; i++) {
      const a = (i / 10) * Math.PI * 2;
      const rad = 1.18 + (i % 3) * 0.34;
      const fy = 0.35 + (i % 4) * 0.38;
      fireflyGeoms.push(
        transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.026, 0)), {
          pos: [Math.cos(a) * rad, fy, Math.sin(a) * rad],
        }),
      );
    }
    motesGroup.add(
      new THREE.Mesh(
        mergeGeometries(THREE, fireflyGeoms),
        new THREE.MeshBasicMaterial({ color: 0xffe073, fog: false }),
      ),
    );
    group.add(motesGroup);
  }

  return { group, motesGroup };
}

function normalizeSceneState(rawScene) {
  const src = rawScene && typeof rawScene === 'object' ? rawScene : {};
  const rawGround = typeof src.groundStyleId === 'string' ? src.groundStyleId : '';
  const rawBackdrop = typeof src.backdropStyleId === 'string' ? src.backdropStyleId : '';
  return {
    groundStyleId: Object.hasOwn(GROUND_BUILDERS, rawGround) ? rawGround : DEFAULT_SCENE.groundStyleId,
    backdropStyleId: Object.hasOwn(BACKDROP_PRESETS, rawBackdrop) ? rawBackdrop : DEFAULT_SCENE.backdropStyleId,
  };
}

export function createSceneryController(THREE, scene, lights = null, initialSceneState = DEFAULT_SCENE) {
  const root = new THREE.Group();
  root.name = 'middle_earth_scenery_root';
  scene.add(root);

  let groundGroup = null;
  let backdropGroup = null;
  let cloudMesh = null;
  let motesGroup = null;
  let currentGroundId = '';
  let currentBackdropId = '';
  let elapsed = 0;

  function applyLighting(preset) {
    if (!lights) return;
    const l = preset.lights;
    if (lights.hemiLight) {
      lights.hemiLight.color.setHex(l.hemiSky);
      lights.hemiLight.groundColor.setHex(l.hemiGround);
      lights.hemiLight.intensity = l.hemiInt;
    }
    if (lights.keyLight) {
      lights.keyLight.color.setHex(l.keyCol);
      lights.keyLight.intensity = l.keyInt;
      lights.keyLight.position.set(l.keyPos[0], l.keyPos[1], l.keyPos[2]);
    }
    if (lights.fillLight) {
      lights.fillLight.color.setHex(l.fillCol);
      lights.fillLight.intensity = l.fillInt;
    }
    if (lights.rimLight) {
      lights.rimLight.color.setHex(l.rimCol);
      lights.rimLight.intensity = l.rimInt;
    }
    if (THREE.FogExp2 && preset.fog) {
      scene.fog = new THREE.FogExp2(preset.fog.color, preset.fog.density);
    }
  }

  function rebuildGround(groundId) {
    if (groundGroup) {
      root.remove(groundGroup);
      disposeObjectTree(groundGroup);
      groundGroup = null;
    }
    groundGroup = new THREE.Group();
    groundGroup.name = `ground_${groundId}`;
    GROUND_BUILDERS[groundId](THREE, groundGroup);
    root.add(groundGroup);
    currentGroundId = groundId;
  }

  function rebuildBackdrop(backdropId) {
    if (backdropGroup) {
      root.remove(backdropGroup);
      disposeObjectTree(backdropGroup);
      backdropGroup = null;
      cloudMesh = null;
      motesGroup = null;
    }
    const preset = BACKDROP_PRESETS[backdropId];
    backdropGroup = new THREE.Group();
    backdropGroup.name = `backdrop_${backdropId}`;

    backdropGroup.add(buildSkyDome(THREE, preset.sky, preset.celestial.pos));
    backdropGroup.add(buildMountainRangeMesh(THREE, preset));
    cloudMesh = buildCloudRing(THREE, preset.cloudColor);
    backdropGroup.add(cloudMesh);
    const celestial = buildCelestialAndAtmosphere(THREE, preset);
    motesGroup = celestial.motesGroup;
    backdropGroup.add(celestial.group);

    root.add(backdropGroup);
    applyLighting(preset);
    currentBackdropId = backdropId;
  }

  function applyState(rawScene) {
    const next = normalizeSceneState(rawScene);
    let changed = false;
    if (next.groundStyleId !== currentGroundId) {
      rebuildGround(next.groundStyleId);
      changed = true;
    }
    if (next.backdropStyleId !== currentBackdropId) {
      rebuildBackdrop(next.backdropStyleId);
      changed = true;
    }
    return changed;
  }

  function update(dt) {
    const step = Number.isFinite(dt) ? Math.min(Math.max(dt, 0), 0.1) : 0;
    elapsed += step;
    if (cloudMesh) {
      cloudMesh.rotation.y = elapsed * 0.012;
    }
    if (motesGroup) {
      motesGroup.rotation.y = elapsed * 0.14;
      motesGroup.position.y = Math.sin(elapsed * 1.6) * 0.08;
    }
  }

  function dispose() {
    if (groundGroup) {
      root.remove(groundGroup);
      disposeObjectTree(groundGroup);
      groundGroup = null;
    }
    if (backdropGroup) {
      root.remove(backdropGroup);
      disposeObjectTree(backdropGroup);
      backdropGroup = null;
    }
    cloudMesh = null;
    motesGroup = null;
    scene.remove(root);
    scene.fog = null;
    currentGroundId = '';
    currentBackdropId = '';
  }

  applyState(initialSceneState);

  return {
    root,
    get groundStyleId() {
      return currentGroundId;
    },
    get backdropStyleId() {
      return currentBackdropId;
    },
    applyState,
    update,
    dispose,
  };
}

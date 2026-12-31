import {
  createBeveledBlock,
  createFacetedWedge,
  createLoftGeometry,
  createTubeGeometry,
  mergeGeometries,
  toFaceted,
  transformed,
} from './avatar_geom.js';

// ── Declarative OCP Registries (null-prototype maps prevent prototype lookups) ─

function freezeNullMap(entries) {
  const map = Object.create(null);
  for (const [k, v] of Object.entries(entries)) {
    map[k] = typeof v === 'object' && v !== null ? Object.freeze(v) : v;
  }
  return Object.freeze(map);
}

// Stylized heroic low-poly species profiles (~4.0-4.4 heads tall, Dwarf ~3.3, grounded at y = 0!)
export const RACE_PROFILES = freezeNullMap({
  HUMAN: {
    id: 'HUMAN',
    bodyScale: [1.0, 1.0, 1.0],
    headScale: [0.76, 0.78, 0.76],
    headProfile: 'balanced',
    torsoProfile: 'balanced',
    faceStyle: 'human',
    noseStyle: 'standard',
    pelvisY: 0.76,
    legOffsetX: 0.098,
    armOffsetX: 0.248,
    leftArmZ: -0.19,
    rightArmZ: 0.19,
    leftArmX: 0.06,
    rightArmX: -0.05,
    headY: 0.502,
    eyeY: 0.248,
    faceZ: 0.214,
    eyeColor: '#6E4B32',
    earStyle: 'round',
    headFeature: null,
    tailStyle: null,
    hasHorns: false,
  },
  ELF: {
    id: 'ELF',
    bodyScale: [0.91, 1.07, 0.92],
    headScale: [0.79, 0.76, 0.78],
    headProfile: 'slender',
    torsoProfile: 'slender',
    faceStyle: 'elf',
    noseStyle: 'slender',
    pelvisY: 0.76,
    legOffsetX: 0.092,
    armOffsetX: 0.228,
    leftArmZ: -0.17,
    rightArmZ: 0.17,
    leftArmX: 0.04,
    rightArmX: -0.04,
    headY: 0.510,
    eyeY: 0.256,
    faceZ: 0.210,
    eyeColor: '#2E9B7B',
    earStyle: 'elf',
    headFeature: 'elf_leaf_brooch',
    tailStyle: null,
    hasHorns: false,
  },
  DWARF: {
    id: 'DWARF',
    bodyScale: [1.14, 0.84, 1.12],
    headScale: [0.74, 0.88, 0.75],
    headProfile: 'broad',
    torsoProfile: 'barrel',
    faceStyle: 'dwarf',
    noseStyle: 'broad',
    pelvisY: 0.76,
    legOffsetX: 0.114,
    armOffsetX: 0.264,
    leftArmZ: -0.22,
    rightArmZ: 0.22,
    leftArmX: 0.07,
    rightArmX: -0.06,
    headY: 0.494,
    eyeY: 0.258,
    faceZ: 0.222,
    eyeColor: '#E39426',
    earStyle: 'round_sturdy',
    headFeature: null,
    tailStyle: null,
    hasHorns: false,
  },
  ORC: {
    id: 'ORC',
    bodyScale: [1.16, 1.07, 1.14],
    headScale: [0.72, 0.76, 0.73],
    headProfile: 'heavy_jaw',
    torsoProfile: 'heroic_v',
    faceStyle: 'orc',
    noseStyle: 'broad_flat',
    pelvisY: 0.76,
    legOffsetX: 0.112,
    armOffsetX: 0.292,
    leftArmZ: -0.24,
    rightArmZ: 0.24,
    leftArmX: 0.08,
    rightArmX: -0.07,
    headY: 0.502,
    eyeY: 0.256,
    faceZ: 0.224,
    eyeColor: '#E39426',
    earStyle: 'orc',
    headFeature: 'orc_tusks',
    tailStyle: null,
    hasHorns: false,
  },
  KITSUNE: {
    id: 'KITSUNE',
    bodyScale: [0.93, 1.01, 0.93],
    headScale: [0.79, 0.78, 0.78],
    headProfile: 'vulpine',
    torsoProfile: 'slender',
    faceStyle: 'kitsune',
    noseStyle: 'delicate',
    pelvisY: 0.76,
    legOffsetX: 0.092,
    armOffsetX: 0.230,
    leftArmZ: -0.18,
    rightArmZ: 0.18,
    leftArmX: 0.06,
    rightArmX: -0.05,
    headY: 0.506,
    eyeY: 0.248,
    faceZ: 0.214,
    eyeColor: '#E39426',
    earStyle: 'none',
    headFeature: 'kitsune_ears',
    tailStyle: 'kitsune',
    hasHorns: false,
  },
  TIEFLING: {
    id: 'TIEFLING',
    bodyScale: [0.96, 1.05, 0.95],
    headScale: [0.77, 0.76, 0.77],
    headProfile: 'angular',
    torsoProfile: 'balanced',
    faceStyle: 'tiefling',
    noseStyle: 'slender',
    pelvisY: 0.76,
    legOffsetX: 0.096,
    armOffsetX: 0.244,
    leftArmZ: -0.19,
    rightArmZ: 0.19,
    leftArmX: 0.06,
    rightArmX: -0.05,
    headY: 0.508,
    eyeY: 0.252,
    faceZ: 0.212,
    eyeColor: '#F7C644',
    earStyle: 'pointed_small',
    headFeature: 'tiefling_horns',
    tailStyle: 'tiefling',
    hasHorns: true,
  },
});

// ── Minimalist Expressive 3D Geometric Face Builders ──────────────────────────

function pushFeminineLash(entries, THREE, side, eyeX, eyeTopY, z) {
  // Sleek expressive winged outer eyelashes blinking smoothly inside rig.eyesPivot
  entries.push({
    color: 0x1b1614,
    geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.036, 0.013, 0.012)), {
      rot: [0, 0, side * 0.36],
      pos: [side * (eyeX + 0.028), eyeTopY, z + 0.008],
    }),
  });
}

function pushFeminineCheekBlush(entries, THREE, skinColor, side, eyeY, z) {
  const blush = new THREE.Color(skinColor).lerp(new THREE.Color(0xe36b78), 0.28);
  entries.push({
    color: blush,
    geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.034, 0.016, 0.008)), {
      rot: [0, side * 0.35, -side * 0.08],
      pos: [side * 0.106, eyeY - 0.044, z - 0.012],
    }),
  });
}

export const FACE_BUILDERS = freezeNullMap({
  human(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const isFem = state.gender === 'FEMININE';
    const eyeEntries = [];
    const browEntries = [];

    for (const side of [-1, 1]) {
      eyeEntries.push(
        {
          color: 0x221d1a,
          geom: transformed(
            createBeveledBlock(THREE, isFem ? 0.062 : 0.054, isFem ? 0.064 : 0.056, 0.022, { bevel: 0.28 }),
            { rot: [0, 0, isFem ? side * 0.10 : 0], pos: [side * 0.072, 0.0, z + 0.004] },
          ),
        },
        // 3D colored iris facet (takes user's chosen eyeColor!)
        {
          color: pal.eye,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(isFem ? 0.036 : 0.032, isFem ? 0.038 : 0.034, 0.010)), {
            rot: [0, 0, isFem ? side * 0.08 : 0],
            pos: [side * 0.072, -0.004, z + 0.012],
          }),
        },
        {
          color: 0xffffff,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.016, 0.016, 0.008)), {
            pos: [side * 0.072 + 0.010, 0.015, z + 0.016],
          }),
        },
      );
      if (isFem) {
        pushFeminineLash(eyeEntries, THREE, side, 0.076, 0.028, z);
        pushFeminineCheekBlush(browEntries, THREE, pal.skin, side, raceProfile.eyeY, z);
      }

      browEntries.push({
        color: pal.hair,
        geom: transformed(
          createBeveledBlock(THREE, isFem ? 0.072 : 0.070, isFem ? 0.015 : 0.024, 0.020, { bevel: 0.22 }),
          {
            rot: [0, 0, isFem ? side * 0.14 : -side * 0.10],
            pos: [side * 0.074, raceProfile.eyeY + 0.062, z + 0.005],
          },
        ),
      });
    }

    rig.eyesPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, eyeEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, browEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
  },

  elf(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const isFem = state.gender === 'FEMININE';
    const eyeEntries = [];
    const browEntries = [];

    for (const side of [-1, 1]) {
      eyeEntries.push(
        {
          color: 0x1e2524,
          geom: transformed(
            createBeveledBlock(THREE, 0.062, isFem ? 0.054 : 0.050, 0.020, { bevel: 0.26 }),
            { rot: [0, 0, side * 0.14], pos: [side * 0.070, 0.0, z + 0.004] },
          ),
        },
        {
          color: pal.eye,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.036, 0.034, 0.010)), {
            rot: [0, 0, side * 0.10],
            pos: [side * 0.068, -0.002, z + 0.012],
          }),
        },
        {
          color: 0xffffff,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.014, 0.014, 0.008)), {
            pos: [side * 0.068 + 0.009, 0.010, z + 0.016],
          }),
        },
      );
      if (isFem) {
        pushFeminineLash(eyeEntries, THREE, side, 0.076, 0.025, z);
        pushFeminineCheekBlush(browEntries, THREE, pal.skin, side, raceProfile.eyeY, z);
      }

      browEntries.push({
        color: pal.hair,
        geom: transformed(
          createBeveledBlock(THREE, 0.076, isFem ? 0.013 : 0.016, 0.018, { bevel: 0.24 }),
          { rot: [0, 0, side * (isFem ? 0.20 : 0.16)], pos: [side * 0.074, raceProfile.eyeY + 0.058, z + 0.004] },
        ),
      });
    }

    rig.eyesPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, eyeEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, browEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
  },

  dwarf(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const isFem = state.gender === 'FEMININE';
    const eyeEntries = [];
    const browEntries = [];

    for (const side of [-1, 1]) {
      eyeEntries.push(
        {
          color: 0x221b15,
          geom: transformed(
            createBeveledBlock(THREE, 0.048, isFem ? 0.054 : 0.048, 0.022, { bevel: 0.28 }),
            { pos: [side * 0.078, 0.0, z + 0.004] },
          ),
        },
        {
          color: pal.eye,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.028, 0.030, 0.010)), {
            pos: [side * 0.078, -0.004, z + 0.012],
          }),
        },
        {
          color: 0xffffff,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.013, 0.013, 0.008)), {
            pos: [side * 0.078 + 0.008, 0.010, z + 0.016],
          }),
        },
      );
      if (isFem) pushFeminineLash(eyeEntries, THREE, side, 0.078, 0.022, z);

      // Bold bushy brows on Masculine Dwarf, expressive sculpted arched brows on Feminine Dwarf
      browEntries.push({
        color: pal.hair,
        geom: transformed(
          createBeveledBlock(
            THREE,
            isFem ? 0.076 : 0.094,
            isFem ? 0.024 : 0.040,
            isFem ? 0.026 : 0.044,
            { topScaleZ: 0.85, bevel: 0.22 },
          ),
          {
            rot: [0.06, -side * 0.12, isFem ? side * 0.08 : -side * 0.14],
            pos: [side * 0.080, raceProfile.eyeY + 0.056, z + (isFem ? 0.010 : 0.018)],
          },
        ),
      });
    }

    rig.eyesPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, eyeEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, browEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
  },

  orc(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const isFem = state.gender === 'FEMININE';
    const eyeEntries = [];
    const browEntries = [];
    const browSkin = new THREE.Color(pal.skin).multiplyScalar(0.86);

    for (const side of [-1, 1]) {
      eyeEntries.push(
        {
          color: 0x201914,
          geom: transformed(
            createBeveledBlock(THREE, 0.056, isFem ? 0.046 : 0.040, 0.020, { bevel: 0.22 }),
            { rot: [0, 0, -side * (isFem ? 0.08 : 0.14)], pos: [side * 0.076, 0.0, z + 0.003] },
          ),
        },
        {
          color: pal.eye,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.032, isFem ? 0.028 : 0.024, 0.010)), {
            rot: [0, 0, -side * (isFem ? 0.08 : 0.14)],
            pos: [side * 0.075, -0.002, z + 0.011],
          }),
        },
      );
      if (isFem) pushFeminineLash(eyeEntries, THREE, side, 0.078, 0.018, z);

      browEntries.push({
        color: pal.hair,
        geom: transformed(
          createBeveledBlock(THREE, isFem ? 0.078 : 0.088, isFem ? 0.024 : 0.034, isFem ? 0.026 : 0.036, { bevel: 0.20 }),
          {
            rot: [0.08, -side * 0.10, -side * (isFem ? 0.18 : 0.26)],
            pos: [side * 0.078, raceProfile.eyeY + 0.052, z + (isFem ? 0.012 : 0.016)],
          },
        ),
      });
    }
    if (!isFem) {
      browEntries.push({
        color: browSkin,
        geom: transformed(
          createBeveledBlock(THREE, 0.220, 0.034, 0.032, { bevel: 0.24 }),
          { pos: [0, raceProfile.eyeY + 0.068, z + 0.006] },
        ),
      });
    }

    rig.eyesPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, eyeEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, browEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
  },

  kitsune(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const isFem = state.gender === 'FEMININE';
    const eyeEntries = [];
    const faceEntries = [];

    for (const side of [-1, 1]) {
      eyeEntries.push(
        {
          color: 0x241918,
          geom: transformed(
            createBeveledBlock(THREE, 0.058, isFem ? 0.050 : 0.046, 0.020, { bevel: 0.26 }),
            { rot: [0, 0, side * 0.20], pos: [side * 0.072, 0.0, z + 0.004] },
          ),
        },
        {
          color: pal.eye,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.032, 0.030, 0.010)), {
            rot: [0, 0, side * 0.14],
            pos: [side * 0.069, -0.002, z + 0.012],
          }),
        },
        {
          color: 0xffffff,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.013, 0.013, 0.008)), {
            pos: [side * 0.069 + 0.008, 0.009, z + 0.016],
          }),
        },
      );
      if (isFem) {
        pushFeminineLash(eyeEntries, THREE, side, 0.078, 0.024, z);
        pushFeminineCheekBlush(faceEntries, THREE, pal.skin, side, raceProfile.eyeY, z);
      }

      faceEntries.push(
        {
          color: 0xd6422c,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.016, 0.042, 3)), {
            rot: [0, 0, -side * Math.PI * 0.42],
            pos: [side * 0.114, raceProfile.eyeY + 0.008, z - 0.004],
          }),
        },
        {
          color: pal.hair,
          geom: transformed(
            createBeveledBlock(THREE, 0.062, isFem ? 0.014 : 0.018, 0.018, { bevel: 0.24 }),
            { rot: [0, 0, side * (isFem ? 0.18 : 0.14)], pos: [side * 0.074, raceProfile.eyeY + 0.058, z + 0.005] },
          ),
        },
      );
    }

    rig.eyesPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, eyeEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, faceEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
  },

  tiefling(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const isFem = state.gender === 'FEMININE';
    const eyeParts = [];
    const lashEntries = [];
    const browEntries = [];

    for (const side of [-1, 1]) {
      eyeParts.push(
        transformed(
          createBeveledBlock(THREE, 0.062, isFem ? 0.040 : 0.036, 0.020, { topScaleX: 0.85, bevel: 0.30 }),
          { rot: [0, 0, side * 0.22], pos: [side * 0.072, 0.0, z + 0.005] },
        ),
      );
      if (isFem) pushFeminineLash(lashEntries, THREE, side, 0.076, 0.020, z);

      browEntries.push({
        color: pal.hair,
        geom: transformed(
          createBeveledBlock(THREE, 0.074, isFem ? 0.015 : 0.019, 0.018, { bevel: 0.22 }),
          { rot: [0, 0, side * (isFem ? 0.22 : 0.18)], pos: [side * 0.074, raceProfile.eyeY + 0.056, z + 0.005] },
        ),
      });
    }

    rig.eyesPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, eyeParts),
        builder.getMaterial('glowEye'),
        { castShadow: false },
      ),
    );
    if (lashEntries.length > 0) {
      rig.eyesPivot.add(
        builder.addMesh(
          mergeGeometries(THREE, lashEntries, { vertexColors: true }),
          builder.getMaterial('vertexColored'),
          { castShadow: false },
        ),
      );
    }
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, browEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
        { castShadow: false },
      ),
    );
  },
});

// ── Faceted Chibi Nose Builders ───────────────────────────────────────────────

export const NOSE_BUILDERS = freezeNullMap({
  standard(THREE, profile) {
    return transformed(toFaceted(THREE, new THREE.ConeGeometry(0.022, 0.044, 4)), {
      rot: [Math.PI * 0.44, Math.PI * 0.25, 0],
      pos: [0, profile.eyeY - 0.044, profile.faceZ + 0.010],
    });
  },
  slender(THREE, profile) {
    return transformed(toFaceted(THREE, new THREE.ConeGeometry(0.018, 0.050, 4)), {
      rot: [Math.PI * 0.42, Math.PI * 0.25, 0],
      pos: [0, profile.eyeY - 0.042, profile.faceZ + 0.012],
    });
  },
  delicate(THREE, profile) {
    return transformed(toFaceted(THREE, new THREE.ConeGeometry(0.017, 0.036, 4)), {
      rot: [Math.PI * 0.46, Math.PI * 0.25, 0],
      pos: [0, profile.eyeY - 0.044, profile.faceZ + 0.010],
    });
  },
  broad(THREE, profile, gender) {
    const s = gender === 'FEMININE' ? 0.82 : 1.0;
    return transformed(toFaceted(THREE, new THREE.IcosahedronGeometry(0.052 * s, 0)), {
      scale: [1.12, 0.90, 1.08],
      pos: [0, profile.eyeY - 0.036, profile.faceZ + 0.022 * s],
    });
  },
  broad_flat(THREE, profile, gender) {
    const s = gender === 'FEMININE' ? 0.84 : 1.0;
    return transformed(
      createBeveledBlock(THREE, 0.072 * s, 0.046 * s, 0.048 * s, { topScaleX: 0.62, topScaleZ: 0.72, bevel: 0.22 }),
      { pos: [0, profile.eyeY - 0.040, profile.faceZ + 0.014] },
    );
  },
});

// ── Faceted Chibi Ear Builders (OCP registry) ─────────────────────────────────

export const EAR_BUILDERS = freezeNullMap({
  none() {
    return [];
  },
  round(THREE) {
    const parts = [];
    for (const side of [-1, 1]) {
      parts.push(
        transformed(
          createBeveledBlock(THREE, 0.044, 0.088, 0.062, { bevel: 0.28 }),
          { rot: [0, -side * 0.18, side * 0.10], pos: [side * 0.242, 0.254, -0.008] },
        ),
      );
    }
    return parts;
  },
  round_sturdy(THREE) {
    const parts = [];
    for (const side of [-1, 1]) {
      parts.push(
        transformed(
          createBeveledBlock(THREE, 0.052, 0.098, 0.068, { bevel: 0.26 }),
          { rot: [0, -side * 0.15, side * 0.08], pos: [side * 0.260, 0.258, -0.006] },
        ),
      );
    }
    return parts;
  },
  elf(THREE, rig) {
    const parts = [];
    for (const side of [-1, 1]) {
      parts.push(
        createTubeGeometry(
          THREE,
          [
            [side * 0.214, 0.252, -0.006, 0.036, 0.022],
            [side * 0.296, 0.280, -0.038, 0.030, 0.016],
            [side * 0.382, 0.320, -0.082, 0.020, 0.010],
            [side * 0.448, 0.362, -0.122, 0.005, 0.004],
          ],
          4,
        ),
      );
    }
    rig.raceFeatures.add('elf_ears');
    return parts;
  },
  orc(THREE, rig) {
    const parts = [];
    for (const side of [-1, 1]) {
      parts.push(
        createTubeGeometry(
          THREE,
          [
            [side * 0.236, 0.252, -0.006, 0.044, 0.026],
            [side * 0.318, 0.270, -0.022, 0.034, 0.018],
            [side * 0.386, 0.304, -0.042, 0.009, 0.006],
          ],
          4,
        ),
      );
    }
    rig.raceFeatures.add('orc_ears');
    return parts;
  },
  pointed_small(THREE, rig) {
    const parts = [];
    for (const side of [-1, 1]) {
      parts.push(
        createTubeGeometry(
          THREE,
          [
            [side * 0.222, 0.252, -0.006, 0.032, 0.018],
            [side * 0.298, 0.282, -0.034, 0.024, 0.013],
            [side * 0.362, 0.320, -0.064, 0.006, 0.004],
          ],
          4,
        ),
      );
    }
    rig.raceFeatures.add('tiefling_ears');
    return parts;
  },
});

// ── Racial Head / Collar Feature Builders (OCP registry) ──────────────────────

export const HEAD_FEATURE_BUILDERS = freezeNullMap({
  elf_leaf_brooch(builder) {
    const { THREE, rig, palette: pal } = builder;
    const entries = [
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.032, 0)), {
          scale: [1.35, 0.78, 0.38],
          pos: [0, 0.432, 0.132],
        }),
      },
      {
        color: 0x3eb89a,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.017, 0)), {
          scale: [1.0, 1.0, 0.5],
          pos: [0, 0.432, 0.142],
        }),
      },
    ];
    rig.outfitGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.raceFeatures.add('elf_brooch');
  },

  orc_tusks(builder) {
    const { THREE, rig, palette: pal, raceProfile, state } = builder;
    const z = raceProfile.faceZ;
    const tuskS = state.gender === 'FEMININE' ? 0.80 : 1.0;
    const entries = [];
    for (const side of [-1, 1]) {
      entries.push({
        color: pal.ivory,
        geom: createTubeGeometry(
          THREE,
          [
            [side * 0.072, 0.106, z + 0.002, 0.025 * tuskS],
            [side * 0.082, 0.144, z + 0.024, 0.020 * tuskS],
            [side * 0.086, 0.188 * (0.94 + 0.06 * tuskS), z + 0.028, 0.006],
          ],
          4,
          { capStart: true, capTip: true },
        ),
      });
    }
    entries.push({
      color: pal.brass,
      geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.028, 0.028, 0.024, 6)), {
        rot: [0, 0, Math.PI * 0.44],
        pos: [-0.312, 0.268, -0.022],
      }),
    });
    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.raceFeatures.add('orc_tusks');
  },

  kitsune_ears(builder) {
    const { THREE, rig, palette: pal } = builder;
    const darkTip = new THREE.Color(pal.hair).multiplyScalar(0.45);
    const hasHat = Boolean(rig.headCoversCrown);
    const earsPivot = new THREE.Group();
    earsPivot.name = 'kitsune_ears_pivot';
    earsPivot.position.set(0, hasHat ? 0.492 : 0.478, 0.006);

    const earSpread = hasHat ? 0.162 : 0.132;
    const earTilt = hasHat ? 0.36 : 0.28;
    const entries = [];
    for (const side of [-1, 1]) {
      entries.push(
        {
          color: pal.hair,
          geom: transformed(
            createFacetedWedge(THREE, {
              height: 0.240,
              baseRx: 0.092,
              baseRz: 0.070,
              midRx: 0.094,
              midRz: 0.062,
              tipRx: 0.020,
              tipRz: 0.014,
              tipOz: -0.016,
              sides: 5,
            }),
            { rot: [0.10, -side * 0.20, -side * earTilt], pos: [side * earSpread, -0.024, 0.0] },
          ),
        },
        {
          color: darkTip,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.034, 0.074, 5)), {
            scale: [1.0, 1.0, 0.78],
            rot: [0.10, -side * 0.20, -side * earTilt],
            pos: [side * (earSpread + Math.sin(earTilt) * 0.235), Math.cos(earTilt) * 0.220 - 0.008, -0.006],
          }),
        },
        {
          color: pal.furCream,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.056, 0.175, 4)), {
            scale: [0.95, 1.0, 0.36],
            rot: [0.12, -side * 0.20, -side * earTilt],
            pos: [side * (earSpread + Math.sin(earTilt) * 0.095), Math.cos(earTilt) * 0.098, 0.034],
          }),
        },
        {
          color: pal.furCream,
          geom: transformed(
            toFaceted(THREE, new THREE.BoxGeometry(0.070, 0.042, 0.040)),
            { rot: [0, -side * 0.18, -side * earTilt], pos: [side * (earSpread + 0.004), 0.022, 0.040] },
          ),
        },
      );
      if (hasHat) {
        // Subtle brass ear-opening grommet resting right on top of the hat/hood brim!
        entries.push({
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.076, 0.082, 0.022, 6)), {
            rot: [0.06, 0, -side * earTilt],
            pos: [side * (earSpread + 0.008), 0.008, 0.002],
          }),
        });
      }
    }

    earsPivot.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.headPivot.add(earsPivot);
    rig.earsPivot = earsPivot;
    rig.raceFeatures.add('kitsune_ears');
  },

  tiefling_horns(builder) {
    const { THREE, rig, palette: pal } = builder;
    const entries = [];
    for (const side of [-1, 1]) {
      entries.push(
        {
          color: pal.hornRing,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.046, 0.054, 0.034, 6)), {
            rot: [-0.34, 0, -side * 0.42],
            pos: [side * 0.114, 0.474, 0.140],
          }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.050, 0.050, 0.020, 6)), {
            rot: [-0.34, 0, -side * 0.42],
            pos: [side * 0.126, 0.494, 0.130],
          }),
        },
        {
          color: pal.horn,
          geom: createTubeGeometry(
            THREE,
            [
              [side * 0.118, 0.478, 0.134, 0.044],
              [side * 0.194, 0.562, 0.078, 0.038],
              [side * 0.258, 0.642, -0.008, 0.029],
              [side * 0.284, 0.698, -0.098, 0.019],
              [side * 0.242, 0.736, -0.164, 0.006],
            ],
            5,
          ),
        },
      );
    }

    rig.faceGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.raceFeatures.add('tiefling_horns');
  },
});

// ── Faceted Racial Tail Builders (S-curved so iconic tails shine from FRONT!) ─

export const TAIL_BUILDERS = freezeNullMap({
  kitsune(builder) {
    const { THREE, rig, palette: pal } = builder;
    const tailPivot = new THREE.Group();
    tailPivot.name = 'tail_pivot';
    tailPivot.position.set(0.04, 0.04, -0.14);

    const tailGeom = mergeGeometries(
      THREE,
      [
        {
          color: pal.hair,
          geom: createTubeGeometry(
            THREE,
            [
              [0.00, 0.00, 0.00, 0.056],
              [0.14, -0.02, -0.14, 0.118],
              [0.32, 0.06, -0.18, 0.158],
              [0.44, 0.20, -0.12, 0.164],
              [0.46, 0.34, -0.06, 0.142],
            ],
            6,
            { capStart: true, capTip: false },
          ),
        },
        {
          color: pal.furCream,
          geom: createTubeGeometry(
            THREE,
            [
              [0.46, 0.33, -0.062, 0.142],
              [0.42, 0.46, -0.01, 0.106],
              [0.36, 0.56, 0.02, 0.056],
              [0.31, 0.63, 0.04, 0.012],
            ],
            6,
            { capTip: true },
          ),
        },
      ],
      { vertexColors: true },
    );

    tailPivot.add(builder.addMesh(tailGeom, builder.getMaterial('vertexColored')));
    rig.pelvisPivot.add(tailPivot);
    rig.tailPivot = tailPivot;
    rig.raceFeatures.add('kitsune_tail');
  },

  tiefling(builder) {
    const { THREE, rig, palette: pal } = builder;
    const tailPivot = new THREE.Group();
    tailPivot.name = 'tail_pivot';
    tailPivot.position.set(0.03, 0.04, -0.14);

    const tailGeom = mergeGeometries(
      THREE,
      [
        {
          color: pal.skin,
          geom: createTubeGeometry(
            THREE,
            [
              [0.00, 0.00, 0.00, 0.028],
              [0.12, -0.06, -0.13, 0.024],
              [0.27, -0.05, -0.14, 0.021],
              [0.39, 0.06, -0.08, 0.018],
              [0.42, 0.21, -0.02, 0.016],
              [0.38, 0.34, 0.02, 0.014],
            ],
            5,
            { capStart: true, capTip: false },
          ),
        },
        {
          color: pal.horn,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.068, 0)), {
            scale: [0.92, 1.38, 0.36],
            rot: [0.12, -0.22, 0.30],
            pos: [0.364, 0.398, 0.034],
          }),
        },
      ],
      { vertexColors: true },
    );

    tailPivot.add(builder.addMesh(tailGeom, builder.getMaterial('vertexColored')));
    rig.pelvisPivot.add(tailPivot);
    rig.tailPivot = tailPivot;
    rig.raceFeatures.add('tiefling_tail');
  },
});

// ── Independent Block-Sculpted Faceted Facial Hair Builders (all 6 races!) ───

export const FACIAL_HAIR_BUILDERS = freezeNullMap({
  none() {
    // Clean-shaven
  },

  stubble_goatee(builder) {
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const hair = pal.hair;
    const hairShade = new THREE.Color(hair).multiplyScalar(0.88);
    const entries = [
      {
        color: hairShade,
        geom: createLoftGeometry(
          THREE,
          [
            { y: 0.012, rx: 0.024, rz: 0.020, oz: z - 0.044, square: 0.5 },
            { y: 0.066, rx: 0.078, rz: 0.052, oz: z - 0.042, square: 0.45 },
            { y: 0.124, rx: 0.098, rz: 0.058, oz: z - 0.052, square: 0.40 },
          ],
          6,
          { anglePhase: Math.PI / 6 },
        ),
      },
      {
        color: hair,
        geom: createTubeGeometry(
          THREE,
          [
            [-0.102, 0.132, z - 0.004, 0.013],
            [-0.042, 0.156, z + 0.016, 0.022],
            [0.000, 0.160, z + 0.022, 0.024],
            [0.042, 0.156, z + 0.016, 0.022],
            [0.102, 0.132, z - 0.004, 0.013],
          ],
          4,
          { capStart: true, capTip: true },
        ),
      },
    ];
    rig.facialHairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.raceFeatures.add('facial_hair_goatee');
  },

  full_beard(builder) {
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const hair = pal.hair;
    const hairShade = new THREE.Color(hair).multiplyScalar(0.88);
    const entries = [
      {
        color: hairShade,
        geom: createLoftGeometry(
          THREE,
          [
            { y: -0.054, rx: 0.068, rz: 0.052, oz: z - 0.036, square: 0.55 },
            { y: 0.028, rx: 0.152, rz: 0.098, oz: z - 0.042, square: 0.50 },
            { y: 0.112, rx: 0.212, rz: 0.124, oz: z - 0.072, square: 0.45 },
            { y: 0.184, rx: 0.228, rz: 0.122, oz: z - 0.092, square: 0.40 },
          ],
          6,
          { anglePhase: Math.PI / 6 },
        ),
      },
      {
        color: hair,
        geom: createTubeGeometry(
          THREE,
          [
            [-0.138, 0.124, z - 0.008, 0.018],
            [-0.062, 0.156, z + 0.022, 0.030],
            [0.000, 0.162, z + 0.028, 0.032],
            [0.062, 0.156, z + 0.022, 0.030],
            [0.138, 0.124, z - 0.008, 0.018],
          ],
          4,
          { capStart: true, capTip: true },
        ),
      },
    ];
    rig.facialHairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.raceFeatures.add('facial_hair_full');
  },

  dwarf_braided(builder) {
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const z = raceProfile.faceZ;
    const hair = pal.hair;
    const hairShade = new THREE.Color(hair).multiplyScalar(0.86);
    const entries = [
      {
        color: hairShade,
        geom: createLoftGeometry(
          THREE,
          [
            { y: -0.092, rx: 0.104, rz: 0.068, oz: z - 0.018, square: 0.58 },
            { y: 0.014, rx: 0.184, rz: 0.112, oz: z - 0.034, square: 0.52 },
            { y: 0.112, rx: 0.238, rz: 0.132, oz: z - 0.068, square: 0.46 },
            { y: 0.188, rx: 0.248, rz: 0.128, oz: z - 0.090, square: 0.40 },
          ],
          6,
          { anglePhase: Math.PI / 6 },
        ),
      },
      {
        color: hair,
        geom: createTubeGeometry(
          THREE,
          [
            [-0.188, 0.114, z - 0.008, 0.018],
            [-0.104, 0.152, z + 0.026, 0.036],
            [0.000, 0.164, z + 0.038, 0.040],
            [0.104, 0.152, z + 0.026, 0.036],
            [0.188, 0.114, z - 0.008, 0.018],
          ],
          4,
          { capStart: true, capTip: true },
        ),
      },
    ];

    for (const side of [-1, 1]) {
      entries.push(
        {
          color: hair,
          geom: createTubeGeometry(
            THREE,
            [
              [side * 0.072, 0.016, z + 0.012, 0.052],
              [side * 0.090, -0.076, z + 0.030, 0.046],
              [side * 0.086, -0.164, z + 0.034, 0.038],
              [side * 0.080, -0.228, z + 0.028, 0.014],
            ],
            4,
            { capStart: false, capTip: true },
          ),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.044, 0.044, 0.034, 6)), {
            pos: [side * 0.086, -0.138, z + 0.032],
          }),
        },
      );
    }

    rig.facialHairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
    rig.raceFeatures.add('dwarf_beard');
    rig.raceFeatures.add('facial_hair_braided');
  },
});

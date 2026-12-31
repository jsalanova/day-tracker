import {
  createBeveledBlock,
  createDrapedCloakGeometry,
  createLoftGeometry,
  createSculptedRibbonGeometry,
  createTubeGeometry,
  mergeGeometries,
  toFaceted,
  transformed,
} from './avatar_geom.js';
import { getTorsoRings } from './avatar_body.js';
import { getCapRadiusScale } from './avatar_hair.js';
import { addOpenNeckV, addSleeves, backZOf, frontZOf } from './avatar_outfits.js';

// ── 30 Flat-Shaded Low-Poly 3D Equipment Builders (4 Slots: HEAD/OUTFIT/BACK/HAND) ─
// Race-scaled headgear, distinct sculpted outfits, concave C-draped tail-friendly capes,
// and palm-centered weapons with dynamic armed poses (< 25 meshes, < 2,500 tris).

function freezeNullMap(entries) {
  const map = Object.create(null);
  for (const [k, v] of Object.entries(entries)) {
    map[k] = typeof v === 'object' && v !== null ? Object.freeze(v) : v;
  }
  return Object.freeze(map);
}

function makeGlowMat(builder, hex, intensity = 0.62) {
  const { THREE } = builder;
  const mat = new THREE.MeshStandardMaterial({
    color: hex,
    emissive: hex,
    emissiveIntensity: intensity,
    flatShading: true,
    roughness: 0.34,
    metalness: 0.05,
  });
  builder.ownedMaterials.add(mat);
  return mat;
}

function clearScarfTailIfPresent(rig) {
  if (!rig.scarfTailPivot) return;
  while (rig.scarfTailPivot.children.length > 0) {
    const child = rig.scarfTailPivot.children[0];
    rig.scarfTailPivot.remove(child);
    child.traverse?.((o) => {
      if (o.geometry) o.geometry.dispose();
    });
  }
}

/**
 * Adds a concave C-curved draped fantasy cloak with shoulder clasps + collarbone cord on outfitGroup
 * and pleated cloth curtain on scarfTailPivot, automatically opening a center vent for Kitsune/Tiefling tails!
 */
function addDrapedCloak(
  builder,
  {
    width = 0.25,
    length = 0.72,
    color = 0x3b6b4f,
    trimColor = 0xe6be54,
    collarColor = null,
    claspColor = 0xe6be54,
    arcSpan = Math.PI * 0.86,
  } = {},
) {
  const { THREE, rig, raceProfile, state } = builder;
  clearScarfTailIfPresent(rig);
  const rings = getTorsoRings(raceProfile.torsoProfile, state.gender);
  const r4 = rings[4];
  const r5 = rings[5];
  const hasTail = Boolean(raceProfile.tailStyle);
  const capeRx = Math.max(width, r4.rx * 1.04);
  const f4 = frontZOf(r4);

  // Shoulder mantle / collar + twin metal clasps & chest cord anchored flush on outfitGroup
  const anchorEntries = [];
  if (collarColor !== null && !rig.hasHighCollar) {
    anchorEntries.push({
      color: collarColor,
      geom: createLoftGeometry(
        THREE,
        [
          { y: r4.y - 0.008, rx: r4.rx + 0.026, rz: r4.rz + 0.024, oz: -0.014, square: r4.square || 0.26 },
          { y: r4.y + 0.044, rx: r5.rx + 0.068, rz: r5.rz + 0.056, oz: -0.012, square: 0.24 },
          { y: r5.y + 0.010, rx: r5.rx + 0.020, rz: r5.rz + 0.018, oz: -0.004, square: 0.18 },
        ],
        6,
        { anglePhase: Math.PI / 6, capBottom: false, capTop: false },
      ),
    });
  }
  // Twin ornate shoulder clasps + subtle curved brass clasp chain across upper chest
  for (const side of [-1, 1]) {
    anchorEntries.push({
      color: claspColor,
      geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.028, 0)), {
        scale: [1.05, 1.05, 0.55],
        pos: [side * (r4.rx * 0.54), r4.y + 0.020, f4 + 0.006],
      }),
    });
  }
  anchorEntries.push({
    color: claspColor,
    geom: createTubeGeometry(
      THREE,
      [
        [-r4.rx * 0.50, r4.y + 0.018, f4 + 0.006, 0.008],
        [0, r4.y - 0.014, f4 + 0.014, 0.008],
        [r4.rx * 0.50, r4.y + 0.018, f4 + 0.006, 0.008],
      ],
      3,
      { capStart: false, capTip: false },
    ),
  });
  rig.outfitGroup.add(
    builder.addMesh(mergeGeometries(THREE, anchorEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
  );

  // Flowing concave C-curved pleated cloth curtain on scarfTailPivot (lean 4-seg/3-row low-poly pleats!)
  const cloakEntries = [
    {
      color,
      geom: createDrapedCloakGeometry(
        THREE,
        [
          { y: -length, rx: capeRx * 1.24, rz: 0.132, oz: -0.026, fold: 0.016 },
          { y: -length * 0.48, rx: capeRx * 1.08, rz: 0.114, oz: 0.010, fold: 0.013 },
          { y: 0.018, rx: capeRx * 0.88, rz: 0.096, oz: 0.068, fold: 0.005 },
        ],
        { arcSpan, segments: 4, thickness: 0.018, splitBottom: hasTail },
      ),
    },
    {
      color: trimColor,
      geom: createDrapedCloakGeometry(
        THREE,
        [
          { y: -length - 0.032, rx: capeRx * 1.26, rz: 0.135, oz: -0.030, fold: 0.016 },
          { y: -length + 0.004, rx: capeRx * 1.24, rz: 0.132, oz: -0.026, fold: 0.016 },
        ],
        { arcSpan, segments: 4, thickness: 0.020, splitBottom: hasTail },
      ),
    },
  ];
  rig.scarfTailPivot.add(
    builder.addMesh(mergeGeometries(THREE, cloakEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
  );
}

// ── 1. HEAD EQUIPMENT (8 pieces, race-scaled & framed hair integration!) ─────

const HEAD_EQUIPMENT = freezeNullMap({
  head_feather_hat: {
    hairPolicy: 'framed',
    coversCrown: true,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const lift = raceProfile.hasHorns ? 0.034 : 0.008;
      const entries = [
        // Jaunty cavalier brim tilted slightly on one side!
        {
          color: 0x4b3629,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.455 + lift, rx: 0.40 * rs, rz: 0.39 * rs, oz: -0.01, tiltX: -0.04, tiltZ: 0.045 },
              { y: 0.492 + lift, rx: 0.39 * rs, rz: 0.38 * rs, oz: -0.01, tiltX: -0.03, tiltZ: 0.040 },
            ],
            7,
          ),
        },
        {
          color: 0x5c4232,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.488 + lift, rx: 0.228 * rs, rz: 0.226 * rs, oz: -0.01 },
              { y: 0.655 + lift, rx: 0.172 * rs, rz: 0.170 * rs, ox: -0.02, oz: -0.02 },
            ],
            6,
          ),
        },
        // Leather hatband + gleaming brass front buckle
        {
          color: pal.brass,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.492 + lift, rx: 0.238 * rs, rz: 0.236 * rs, oz: -0.01 },
              { y: 0.538 + lift, rx: 0.230 * rs, rz: 0.228 * rs, oz: -0.01 },
            ],
            6,
          ),
        },
        {
          color: 0xf4d26a,
          geom: transformed(createBeveledBlock(THREE, 0.068, 0.056, 0.024, { bevel: 0.20 }), {
            pos: [0, 0.518 + lift, 0.230 * rs],
          }),
        },
        // Two-tone sweeping crimson & gold cavalier feather plume!
        {
          color: 0xc94238,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [0.185 * rs, 0.525 + lift, 0.02, 0.036, 0.014],
              [0.285 * rs, 0.680 + lift, -0.03, 0.050, 0.016],
              [0.365 * rs, 0.830 + lift, -0.10, 0.024, 0.010],
            ],
            { customNormal: [0, 0, 1] },
          ),
        },
        {
          color: 0xf2c85b,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [0.195 * rs, 0.540 + lift, 0.03, 0.022, 0.010],
              [0.260 * rs, 0.640 + lift, -0.01, 0.028, 0.010],
              [0.305 * rs, 0.720 + lift, -0.06, 0.012, 0.008],
            ],
            { customNormal: [0, 0, 1] },
          ),
        },
      ];
      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
    },
  },

  head_star_circlet: {
    hairPolicy: 'full',
    coversCrown: false,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const z = raceProfile.faceZ + 0.032;
      const entries = [
        {
          color: 0xd0daea,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.376, rx: 0.264 * rs, rz: 0.252 * rs, oz: 0.002 },
              { y: 0.416, rx: 0.262 * rs, rz: 0.250 * rs, oz: 0.002 },
            ],
            8,
            { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
          ),
        },
        // Layered sculpted silver-and-gold celestial wing prongs
        ...[-1, 1].flatMap((side) => [
          {
            color: pal.brass,
            geom: transformed(createBeveledBlock(THREE, 0.120, 0.036, 0.020, { bevel: 0.20 }), {
              rot: [0, -side * 0.28, side * 0.32],
              pos: [side * 0.080 * rs, 0.432, z - 0.006],
            }),
          },
          {
            color: 0xdbe4f2,
            geom: transformed(createBeveledBlock(THREE, 0.082, 0.024, 0.016, { bevel: 0.20 }), {
              rot: [0, -side * 0.42, side * 0.46],
              pos: [side * 0.132 * rs, 0.456, z - 0.026],
            }),
          },
        ]),
        // 8-point sculpted golden star emblem mount
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.062, 0)), {
            scale: [1.14, 1.44, 0.40],
            pos: [0, 0.446, z + 0.002],
          }),
        },
      ];
      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      const starGem = transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.044, 0)), {
        scale: [0.85, 1.32, 0.56],
        pos: [0, 0.448, z + 0.016],
      });
      rig.headPivot.add(builder.addMesh(starGem, makeGlowMat(builder, 0x4cc4ff, 0.78), { castShadow: false }));
    },
  },

  head_horned_helm: {
    hairPolicy: 'framed',
    coversCrown: true,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const steel = 0x8594a3;
      const steelDark = 0x525e6b;
      const entries = [
        // Sculpted open-face champion barbute dome scaled to race head width!
        {
          color: steel,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.376, rx: 0.278 * rs, rz: 0.266 * rs, oz: -0.014, square: 0.26 },
              { y: 0.496, rx: 0.274 * rs, rz: 0.262 * rs, oz: -0.012, square: 0.24 },
              { y: 0.586, rx: 0.214 * rs, rz: 0.206 * rs, oz: -0.010 },
              { y: 0.636, rx: 0.088 * rs, rz: 0.088 * rs, oz: -0.010 },
            ],
            8,
            { anglePhase: Math.PI / 8 },
          ),
        },
        // Gold brow band + central V-brow peak & nasal guard
        {
          color: pal.brass,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.365, rx: 0.286 * rs, rz: 0.274 * rs, oz: -0.012, square: 0.26 },
              { y: 0.402, rx: 0.284 * rs, rz: 0.272 * rs, oz: -0.012, square: 0.26 },
            ],
            8,
            { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
          ),
        },
        {
          color: steelDark,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.032, 0.095, 0.026)), {
            pos: [0, 0.342, 0.244 * rs],
          }),
        },
        // Sculpted cheek-guards framing jaw cleanly without blocking Orc tusks or beards
        ...[-1, 1].map((side) => ({
          color: steelDark,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [side * 0.258 * rs, 0.382, 0.06, 0.056, 0.018],
              [side * 0.264 * rs, 0.255, 0.09, 0.050, 0.016],
              [side * 0.218 * rs, 0.160, 0.12, 0.026, 0.012],
            ],
            { customNormal: [side, 0, 0.3] },
          ),
        })),
        // Sweeping crimson champion crest riding along top ridge
        {
          color: 0xb83232,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [0, 0.625, 0.10, 0.044, 0.058],
              [0, 0.770, -0.04, 0.048, 0.070],
              [0, 0.665, -0.22, 0.040, 0.054],
              [0, 0.475, -0.31, 0.022, 0.026],
            ],
            { customNormal: [0, 1, 0] },
          ),
        },
      ];

      // Racial horn integration: on Tieflings, wrap their REAL horns in brass collets right at dome exit!
      if (raceProfile.hasHorns) {
        for (const side of [-1, 1]) {
          entries.push({
            color: pal.brass,
            geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.052, 0.058, 0.042, 6)), {
              rot: [-0.34, 0, -side * 0.44],
              pos: [side * 0.175, 0.546, 0.094],
            }),
          });
        }
      } else {
        for (const side of [-1, 1]) {
          entries.push(
            {
              color: pal.brass,
              geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.048, 0.052, 0.028, 5)), {
                rot: [0, 0, -side * 1.12],
                pos: [side * 0.272 * rs, 0.455, 0.008],
              }),
            },
            {
              color: 0xdde3eb,
              geom: createTubeGeometry(
                THREE,
                [
                  [side * 0.270 * rs, 0.455, 0.010, 0.044],
                  [side * 0.372 * rs, 0.562, -0.022, 0.032],
                  [side * 0.412 * rs, 0.708, -0.066, 0.012],
                ],
                4,
                { capStart: false, capTip: true },
              ),
            },
          );
        }
      }

      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
    },
  },

  head_ranger_hood: {
    hairPolicy: 'framed',
    coversCrown: true,
    build(builder) {
      const { THREE, rig, raceProfile, state, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const hasBeard = state.appearance.facialHairId !== 'none';
      const hood = 0x2c5c52;
      const hoodDark = 0x1c3d36;
      const hoodRim = 0x4b8776;
      const entries = [
        // Open-front rear cowl bowl (strictly z <= +0.02 so the face is 100% open & bright!)
        {
          color: hood,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.075, rx: 0.258 * rs, rz: 0.155 * rs, oz: -0.145 * rs, square: 0.22 },
              { y: 0.280, rx: 0.286 * rs, rz: 0.185 * rs, oz: -0.135 * rs, square: 0.24 },
              { y: 0.462, rx: 0.282 * rs, rz: 0.195 * rs, oz: -0.118 * rs, square: 0.22 },
              { y: 0.585, rx: 0.196 * rs, rz: 0.175 * rs, oz: -0.112 * rs },
              { y: 0.628, rx: 0.076 * rs, rz: 0.095 * rs, oz: -0.145 * rs },
            ],
            6,
            { anglePhase: Math.PI / 6, capBottom: false },
          ),
        },
        // Sweeping arched hood roof curving forward into a sharp ranger brow peak ABOVE the bangs
        {
          color: hood,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [0, 0.560, -0.18 * rs, 0.212 * rs, 0.044],
              [0, 0.592, 0.02, 0.242 * rs, 0.044],
              [0, 0.550, 0.185 * rs, 0.212 * rs, 0.038],
              [0, 0.490, 0.278 * rs, 0.122 * rs, 0.024],
            ],
            { customNormal: [0, 1, 0] },
          ),
        },
        // Contrasting emerald trim edge on the peaked brow brim
        {
          color: hoodRim,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [-0.220 * rs, 0.518, 0.168 * rs, 0.024, 0.022],
              [0, 0.490, 0.286 * rs, 0.030, 0.024],
              [0.220 * rs, 0.518, 0.168 * rs, 0.024, 0.022],
            ],
            { customNormal: [0, 0, 1] },
          ),
        },
        // Open-front cowl cheeks framing the jawline cleanly outside hair & face
        ...[-1, 1].map((side) => ({
          color: hoodDark,
          geom: createSculptedRibbonGeometry(
            THREE,
            [
              [side * 0.226 * rs, 0.518, 0.148 * rs, 0.068, 0.026],
              [side * 0.270 * rs, 0.345, 0.072 * rs, 0.088, 0.028],
              [side * 0.236 * rs, 0.145, (hasBeard ? 0.038 : 0.082) * rs, 0.082, 0.026],
              [side * 0.162 * rs, 0.052, (hasBeard ? 0.052 : 0.122) * rs, 0.062, 0.022],
            ],
            { customNormal: [side, 0, 0.25] },
          ),
        })),
        // Pointed drooping fantasy hood tail in back!
        {
          color: hood,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.118 * rs, 0.31, 5)), {
            rot: [-Math.PI * 0.62, 0, 0],
            pos: [0, 0.522, -0.328 * rs],
          }),
        },
      ];

      // Beard clearance: keep closed neck scarf collar only when clean-shaven so Dwarf/Orc beards never clip!
      if (!hasBeard) {
        entries.push(
          {
            color: hoodRim,
            geom: createLoftGeometry(
              THREE,
              [
                { y: 0.014, rx: 0.196 * rs, rz: 0.184 * rs, oz: -0.006, square: 0.20 },
                { y: 0.092, rx: 0.186 * rs, rz: 0.174 * rs, oz: 0.002, square: 0.18 },
              ],
              6,
              { anglePhase: Math.PI / 6, capBottom: false, capTop: false },
            ),
          },
          {
            color: pal.brass,
            geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.028, 0)), {
              pos: [0, 0.066, 0.182 * rs],
            }),
          },
        );
      }

      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
    },
  },

  head_laurel_crown: {
    hairPolicy: 'full',
    coversCrown: false,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const entries = [
        // Intertwined oak-wood & bronze circlet scaled cleanly to race head width!
        {
          color: 0x6b472a,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.394, rx: 0.278 * rs, rz: 0.266 * rs, oz: -0.006 },
              { y: 0.430, rx: 0.278 * rs, rz: 0.266 * rs, oz: -0.006 },
            ],
            8,
            { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
          ),
        },
        {
          color: pal.brass,
          geom: transformed(createBeveledBlock(THREE, 0.074, 0.092, 0.028, { bottomScaleX: 0.55, bevel: 0.22 }), {
            pos: [0, 0.426, 0.268 * rs],
          }),
        },
      ];
      // 8 bold two-tone oak leaves + golden acorns alternating around the wreath
      for (let i = 0; i < 8; i++) {
        const a = (i / 8) * Math.PI * 2 + Math.PI / 8;
        const x = Math.sin(a) * 0.290 * rs;
        const z = Math.cos(a) * 0.278 * rs - 0.006;
        entries.push({
          color: i % 2 === 0 ? 0x3ea85c : 0x2c7844,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.058, 0)), {
            scale: [0.74, 1.44, 0.34],
            rot: [0.28, a, 0.26],
            pos: [x, 0.460, z],
          }),
        });
        if (i % 2 === 1) {
          entries.push({
            color: pal.brass,
            geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.024, 0)), {
              pos: [x * 0.98, 0.412, z * 0.98],
            }),
          });
        }
      }
      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
    },
  },

  head_mage_hat: {
    hairPolicy: 'framed',
    coversCrown: true,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const lift = raceProfile.hasHorns ? 0.038 : 0.015;
      const indigo = 0x333e70;
      const indigoShade = 0x252d54;
      const entries = [
        // Wide jaunty wizard brim scaled to race
        {
          color: indigo,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.458 + lift, rx: 0.46 * rs, rz: 0.45 * rs, oz: -0.01, tiltX: -0.06 },
              { y: 0.496 + lift, rx: 0.44 * rs, rz: 0.43 * rs, oz: -0.01, tiltX: -0.05 },
            ],
            6,
          ),
        },
        // Gold hatband + sculpted arcane crescent/diamond emblem
        {
          color: pal.brass,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.494 + lift, rx: 0.242 * rs, rz: 0.240 * rs, oz: -0.01 },
              { y: 0.554 + lift, rx: 0.228 * rs, rz: 0.226 * rs, oz: -0.01 },
            ],
            6,
            { capBottom: false, capTop: false },
          ),
        },
        {
          color: 0x4cc4ff,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.036, 0)), {
            scale: [0.9, 1.25, 0.5],
            pos: [0, 0.528 + lift, 0.238 * rs],
          }),
        },
        // Classic crooked crinkled fantasy wizard spire!
        {
          color: indigo,
          geom: createTubeGeometry(
            THREE,
            [
              [0.00, 0.535 + lift, -0.01, 0.222 * rs],
              [-0.01, 0.675 + lift, -0.02, 0.160 * rs],
              [0.05, 0.815 + lift, -0.06, 0.104 * rs],
              [0.15, 0.935 + lift, -0.14, 0.056 * rs],
              [0.24, 0.975 + lift, -0.22, 0.012],
            ],
            5,
            { capStart: false, capTip: true },
          ),
        },
        // Subtle fold collar ring halfway up the crooked cone
        {
          color: indigoShade,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.146 * rs, 0.168 * rs, 0.034, 5)), {
            rot: [-0.22, 0, -0.18],
            pos: [0.01, 0.705 + lift, -0.03],
          }),
        },
      ];
      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
    },
  },

  head_zen_halo: {
    hairPolicy: 'full',
    coversCrown: false,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const z = raceProfile.faceZ + 0.026;
      const entries = [
        {
          color: 0xe9dfcc,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.376, rx: 0.260 * rs, rz: 0.248 * rs, oz: -0.004 },
              { y: 0.408, rx: 0.258 * rs, rz: 0.246 * rs, oz: -0.004 },
            ],
            8,
            { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
          ),
        },
        // 3-petal blooming gold lotus crest
        ...[-1, 1].map((side) => ({
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.046, 0)), {
            scale: [0.85, 1.40, 0.38],
            rot: [0, 0, -side * 0.50],
            pos: [side * 0.054, 0.434, z],
          }),
        })),
      ];
      // Serene floating golden halo ring behind the crown!
      const haloNodes = [];
      for (let i = 0; i <= 8; i++) {
        const a = (i / 8) * Math.PI * 2;
        haloNodes.push([Math.cos(a) * 0.27, 0.50 + Math.sin(a) * 0.27, -0.22, 0.013]);
      }
      entries.push({
        color: 0xf7d66a,
        geom: createTubeGeometry(THREE, haloNodes, 3, { capStart: false, capTip: false }),
      });
      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      const lotusGem = transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.054, 0)), {
        scale: [0.84, 1.50, 0.50],
        pos: [0, 0.454, z + 0.010],
      });
      rig.headPivot.add(builder.addMesh(lotusGem, makeGlowMat(builder, 0xb87be6, 0.74), { castShadow: false }));
    },
  },

  head_royal_crown: {
    hairPolicy: 'full',
    coversCrown: false,
    build(builder) {
      const { THREE, rig, raceProfile, palette: pal } = builder;
      const rs = getCapRadiusScale(raceProfile);
      const entries = [
        // Crimson velvet royal dome inside the gold crown
        {
          color: 0x8f1d2e,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.515, rx: 0.172 * rs, rz: 0.168 * rs, oz: -0.012 },
              { y: 0.608, rx: 0.156 * rs, rz: 0.152 * rs, oz: -0.012 },
              { y: 0.648, rx: 0.072 * rs, rz: 0.072 * rs, oz: -0.012 },
            ],
            6,
          ),
        },
        // Sculpted golden sovereign crown circlet with pearl-rimmed lower molding
        {
          color: pal.brass,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.506, rx: 0.188 * rs, rz: 0.184 * rs, oz: -0.012 },
              { y: 0.586, rx: 0.212 * rs, rz: 0.206 * rs, oz: -0.012 },
            ],
            6,
            { capBottom: false, capTop: false },
          ),
        },
        // Top royal cross-orb finial
        {
          color: 0xf7d66a,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.036, 0)), {
            pos: [0, 0.678, -0.012],
          }),
        },
      ];
      // 6 bold pointed sovereign spires + ruby/emerald/sapphire jewels
      for (let i = 0; i < 6; i++) {
        const a = (i / 6) * Math.PI * 2;
        const h = i === 0 ? 0.152 : 0.112;
        entries.push({
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.044, h, 4)), {
            pos: [Math.sin(a) * 0.200 * rs, 0.584 + h * 0.44, Math.cos(a) * 0.194 * rs - 0.012],
          }),
        });
      }
      entries.push(
        {
          color: 0xe02840,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.038, 0)), {
            scale: [0.95, 1.25, 0.55],
            pos: [0, 0.556, 0.198 * rs],
          }),
        },
        ...[-1, 1].map((side) => ({
          color: 0x35b870,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.026, 0)), {
            pos: [side * 0.122 * rs, 0.554, 0.156 * rs],
          }),
        })),
      );
      rig.headPivot.add(
        builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
    },
  },
});

// ── 2. OUTFIT EQUIPMENT (7 truly distinct, character-fitted silhouettes!) ─────

function addTorsoShell(builder, mainColor, { metalness = 0.04, roughness = 0.80 } = {}) {
  const { THREE, rig, raceProfile, state } = builder;
  const torsoRings = getTorsoRings(raceProfile.torsoProfile, state.gender);
  const mat = new THREE.MeshStandardMaterial({ color: mainColor, flatShading: true, roughness, metalness });
  builder.ownedMaterials.add(mat);
  rig.outfitGroup.add(builder.addMesh(createLoftGeometry(THREE, torsoRings, 8, { anglePhase: Math.PI / 8 }), mat));
  return torsoRings;
}

function addSplitCoattails(entries, THREE, torsoRings, sideColor, backColor, hemDrop = 0.22) {
  const r0 = torsoRings[0];
  const r1 = torsoRings[1];
  const r2 = torsoRings[2];
  for (const side of [-1, 1]) {
    entries.push({
      color: sideColor,
      geom: createSculptedRibbonGeometry(
        THREE,
        [
          [side * (r1.rx * 0.88), r1.y + 0.01, -0.012, 0.082, 0.014],
          [side * (r0.rx * 0.96), r0.y - 0.02, -0.020, 0.090, 0.014],
          [side * (r0.rx * 1.00), r0.y - hemDrop, -0.026, 0.096, 0.014],
        ],
        { normalMode: 'radialXZ' },
      ),
    });
  }
  entries.push({
    color: backColor,
    geom: createSculptedRibbonGeometry(
      THREE,
      [
        [0, r2.y, backZOf(r2) - 0.006, 0.072, 0.010],
        [0, r1.y - 0.01, backZOf(r1) - 0.006, 0.096, 0.010],
        [0, r0.y - hemDrop, backZOf(r0) - 0.014, 0.128, 0.010],
      ],
      { customNormal: [0, 0, -1] },
    ),
  });
}

function addStandingHighCollar(entries, THREE, torsoRings, color) {
  const r4 = torsoRings[4];
  const r5 = torsoRings[5];
  entries.push({
    color,
    geom: createSculptedRibbonGeometry(
      THREE,
      [
        [-r5.rx - 0.032, r4.y + 0.03, -0.01, 0.028, 0.016],
        [-r5.rx - 0.056, r5.y + 0.085, -r5.rz - 0.044, 0.048, 0.016],
        [0, r5.y + 0.118, -r5.rz - 0.064, 0.056, 0.018],
        [r5.rx + 0.056, r5.y + 0.085, -r5.rz - 0.044, 0.048, 0.016],
        [r5.rx + 0.032, r4.y + 0.03, -0.01, 0.028, 0.016],
      ],
      { customNormal: [0, 0, -1] },
    ),
  });
}

const OUTFIT_EQUIPMENT = freezeNullMap({
  // 1. Abrigo del Gremio (Nvl 7): Adventurer double-breasted longcoat with lapels, bandolier & brass buttons!
  outfit_guild_coat(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const rings = addTorsoShell(builder, 0x2b4469, { roughness: 0.82 });
    const [r0, r1, r2, r3, r4] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const entries = [
      // Warm cream undershirt & crimson waistcoat glimpse inside V-lapels
      {
        color: 0xb83c34,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r4.y - 0.008, f4 + 0.004, r4.rx * 0.28, 0.008],
            [0, r3.y, f3 + 0.006, r3.rx * 0.24, 0.008],
            [0, r2.y, f2 + 0.006, r2.rx * 0.22, 0.008],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Tailored gold-edged folded coat lapels
      ...[-1, 1].map((side) => ({
        color: 0x3b5c8a,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [side * (r4.rx * 0.34), r4.y + 0.024, f4 + 0.008, 0.036, 0.012],
            [side * (r3.rx * 0.30), r3.y + 0.006, f3 + 0.010, 0.034, 0.012],
            [side * (r2.rx * 0.26), r2.y + 0.018, f2 + 0.009, 0.024, 0.010],
          ],
          { customNormal: [side * 0.2, 0, 1] },
        ),
      })),
      // Leather guild belt + brass compass buckle + side pouch
      {
        color: 0x5c3a24,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.044, rx: r2.rx + 0.018, rz: r2.rz + 0.017, oz: r2.oz || 0, square: r2.square || 0.22 },
            { y: r2.y + 0.046, rx: r2.rx + 0.017, rz: r2.rz + 0.016, oz: r2.oz || 0, square: r2.square || 0.22 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.080, 0.070, 0.026)), {
          pos: [0, r2.y, f2 + 0.016],
        }),
      },
      {
        color: 0x5c3a24,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.072, 0.096, 0.086)), {
          pos: [-r1.rx - 0.014, r1.y + 0.022, 0.024],
        }),
      },
      // Diagonal adventurer bandolier + brass guild badge
      {
        color: 0x6b442a,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [-r4.rx * 0.56, r4.y + 0.022, f4 - 0.006, 0.022, 0.010],
            [0, r3.y + 0.010, f3 + 0.013, 0.022, 0.010],
            [r2.rx * 0.78, r2.y + 0.012, f2 + 0.012, 0.022, 0.010],
          ],
          { normalMode: 'radialXZ' },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.026, 0)), {
          scale: [1, 1, 0.5],
          pos: [-r3.rx * 0.34, r3.y + 0.036, f3 + 0.020],
        }),
      },
    ];
    addSplitCoattails(entries, THREE, rings, 0x243a59, 0x243a59, 0.23);
    addOpenNeckV(entries, THREE, rings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    addSleeves(builder, 0x2b4469, pal.brass, 1.0);
  },

  // 2. Coraza de Vanguardia (FUE 18): Heavy knight plate cuirass, dual-tier pauldrons & steel hip tassets!
  outfit_vanguard_plate(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const rings = addTorsoShell(builder, 0x677585, { metalness: 0.26, roughness: 0.62 });
    const [r0, r1, r2, r3, r4, r5] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const steel = 0x9aa8b8;
    const steelLight = 0xb4c2d1;
    const steelDark = 0x4b5663;
    const crimson = 0xb83030;
    const entries = [
      // Sculpted angular V-ridge armored steel breastplate!
      {
        color: steel,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y + 0.048, rx: r2.rx + 0.018, rz: r2.rz + 0.018, oz: r2.oz || 0, square: 0.38 },
            { y: r3.y + 0.012, rx: r3.rx + 0.018, rz: r3.rz + 0.018, oz: r3.oz || 0, frontBoost: (r3.frontBoost || 0) + 0.012, square: 0.44 },
            { y: r4.y - 0.004, rx: r4.rx + 0.012, rz: r4.rz + 0.012, oz: r4.oz || 0, frontBoost: (r4.frontBoost || 0) + 0.008, square: 0.42 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      // Armored steel gorget neck guard
      {
        color: steelDark,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r4.y + 0.022, rx: r5.rx + 0.044, rz: r5.rz + 0.036, oz: 0.004, square: 0.28 },
            { y: r5.y + 0.020, rx: r5.rx + 0.016, rz: r5.rz + 0.014, square: 0.22 },
          ],
          6,
          { anglePhase: Math.PI / 6, capBottom: false, capTop: false },
        ),
      },
      // Raised sternum chevron emblem + heraldic crimson champion lower tabard!
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.052, 0.088, 4)), {
          scale: [1.0, 1.0, 0.42],
          rot: [Math.PI, Math.PI * 0.25, 0],
          pos: [0, r3.y + 0.034, f3 + 0.026],
        }),
      },
      {
        color: crimson,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r2.y + 0.006, f2 + 0.012, 0.068, 0.009],
            [0, r1.y, frontZOf(r1) + 0.010, 0.074, 0.009],
            [0, r0.y - 0.070, frontZOf(r0) + 0.010, 0.082, 0.009],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Heavy armored belt + gold champion buckle
      {
        color: steelDark,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.046, rx: r2.rx + 0.022, rz: r2.rz + 0.020, oz: r2.oz || 0, square: 0.36 },
            { y: r2.y + 0.046, rx: r2.rx + 0.020, rz: r2.rz + 0.018, oz: r2.oz || 0, square: 0.36 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.090, 0.080, 0.028)), {
          pos: [0, r2.y, f2 + 0.020],
        }),
      },
    ];
    // Dual-tier segmented steel & crimson pauldrons + steel hip tassets!
    const ps = isFem ? 0.86 : 1.0;
    for (const side of [-1, 1]) {
      entries.push(
        {
          color: steelLight,
          geom: transformed(
            createBeveledBlock(THREE, 0.178 * ps, 0.112, 0.184 * ps, { topScaleX: 0.72, topScaleZ: 0.76, bevel: 0.24 }),
            { rot: [0, 0, -side * 0.28], pos: [side * (r4.rx + 0.022), r4.y + 0.032, 0.002] },
          ),
        },
        {
          color: crimson,
          geom: transformed(
            toFaceted(THREE, new THREE.BoxGeometry(0.145 * ps, 0.048, 0.158 * ps)),
            { rot: [0, 0, -side * 0.34], pos: [side * (r4.rx + 0.056 * ps), r4.y - 0.022, 0.002] },
          ),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.026, 0)), {
            pos: [side * (r4.rx + 0.058 * ps), r4.y + 0.052, 0.044],
          }),
        },
        // Articulated steel hip tassets protecting the upper thighs
        {
          color: steel,
          geom: transformed(
            toFaceted(THREE, new THREE.BoxGeometry(0.056, 0.185, 0.148)),
            { rot: [0, 0, side * 0.14], pos: [side * (r1.rx + 0.012), r0.y + 0.035, 0.004] },
          ),
        },
      );
    }
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    addSleeves(builder, steelDark, steelLight, 1.05);
  },

  // 3. Atuendo Correvientos (DES 18): Agile forest-ranger leather jerkin, asymmetric bow pauldron & X-straps!
  outfit_windrunner_garb(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const rings = addTorsoShell(builder, 0x254b4f, { roughness: 0.84 });
    const [r0, r1, r2, r3, r4] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const leather = 0x5c3b24;
    const tealBright = 0x4ca393;
    const entries = [
      // Criss-crossed leather ranger chest straps in an unmistakable X!
      ...[-1, 1].map((side) => ({
        color: leather,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [side * (r4.rx * 0.56), r4.y + 0.016, f4 - 0.004, 0.020, 0.010],
            [0, r3.y - 0.004, f3 + 0.012, 0.022, 0.010],
            [-side * (r2.rx * 0.72), r2.y + 0.012, f2 + 0.012, 0.020, 0.010],
          ],
          { normalMode: 'radialXZ' },
        ),
      })),
      // Central jade-and-brass ranger clasp at the X intersection
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.032, 0)), {
          scale: [1.0, 1.25, 0.45],
          pos: [0, r3.y - 0.002, f3 + 0.020],
        }),
      },
      // Asymmetric bow-shoulder layered leaf pauldron (LEFT shoulder only — agile archer silhouette!)
      {
        color: 0x366966,
        geom: transformed(
          createBeveledBlock(THREE, 0.168 * (isFem ? 0.88 : 1.0), 0.104, 0.172 * (isFem ? 0.88 : 1.0), {
            topScaleX: 0.70,
            bevel: 0.24,
          }),
          { rot: [0, 0, 0.30], pos: [-(r4.rx + 0.022), r4.y + 0.026, 0.002] },
        ),
      },
      {
        color: tealBright,
        geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.068, 0.125, 4)), {
          rot: [0, 0, 0.42],
          pos: [-(r4.rx + 0.056), r4.y - 0.028, 0.004],
        }),
      },
      // Utility leather waist belt + hip knife pouch
      {
        color: leather,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.044, rx: r2.rx + 0.018, rz: r2.rz + 0.017, oz: r2.oz || 0, square: r2.square || 0.22 },
            { y: r2.y + 0.046, rx: r2.rx + 0.017, rz: r2.rz + 0.016, oz: r2.oz || 0, square: r2.square || 0.22 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      {
        color: leather,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.064, 0.104, 0.084)), {
          pos: [-(r1.rx + 0.016), r1.y + 0.018, 0.026],
        }),
      },
      // Pointed leaf-cut front hem apron
      {
        color: tealBright,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r2.y - 0.02, f2 + 0.008, 0.088, 0.008],
            [0, r0.y - 0.02, frontZOf(r0) + 0.008, 0.072, 0.008],
            [0, r0.y - 0.16, frontZOf(r0) + 0.008, 0.016, 0.006],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
    ];
    addSplitCoattails(entries, THREE, rings, 0x1e3d40, 0x366966, 0.20);
    addOpenNeckV(entries, THREE, rings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    addSleeves(builder, 0x204044, 0x5c3b24, 0.98);
  },

  // 4. Armadura de Centinela (CON 18): Heavy oak-and-bronze warden brigandine, bronze gorget & riveted plates!
  outfit_sentinel_armor(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const rings = addTorsoShell(builder, 0x38573e, { metalness: 0.16, roughness: 0.72 });
    const [r0, r1, r2, r3, r4, r5] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const bronze = 0xc29548;
    const bronzeDark = 0x8f692d;
    const oakLight = 0x4f7854;
    const entries = [
      // Heavy embossed bronze gorget collar
      {
        color: bronze,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r4.y + 0.014, rx: r4.rx * 0.72, rz: r4.rz + 0.022, oz: 0.004, square: 0.32 },
            { y: r5.y + 0.014, rx: r5.rx + 0.020, rz: r5.rz + 0.018, square: 0.24 },
          ],
          6,
          { anglePhase: Math.PI / 6, capBottom: false, capTop: false },
        ),
      },
      // Layered oak-brigandine chest armor + 3 horizontal bronze scale-bands!
      {
        color: oakLight,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y + 0.055, rx: r2.rx + 0.016, rz: r2.rz + 0.016, oz: r2.oz || 0, square: 0.38 },
            { y: r3.y + 0.010, rx: r3.rx + 0.016, rz: r3.rz + 0.016, oz: r3.oz || 0, frontBoost: (r3.frontBoost || 0) + 0.010, square: 0.42 },
            { y: r4.y - 0.008, rx: r4.rx + 0.008, rz: r4.rz + 0.008, oz: r4.oz || 0, frontBoost: r4.frontBoost || 0, square: 0.40 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      // Raised golden oak-shield chest crest
      {
        color: bronze,
        geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.062, 0.108, 4)), {
          scale: [1.0, 1.0, 0.40],
          rot: [Math.PI, Math.PI * 0.25, 0],
          pos: [0, r3.y + 0.018, f3 + 0.024],
        }),
      },
      // Broad riveted bronze warden waist girdle + lower fauld band
      {
        color: bronzeDark,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.058, rx: r2.rx + 0.024, rz: r2.rz + 0.022, oz: r2.oz || 0, square: 0.38 },
            { y: r2.y + 0.056, rx: r2.rx + 0.022, rz: r2.rz + 0.020, oz: r2.oz || 0, square: 0.38 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.100, 0.088, 0.030)), {
          pos: [0, r2.y, f2 + 0.022],
        }),
      },
      {
        color: bronze,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r0.y - 0.028, rx: r0.rx + 0.010, rz: r0.rz + 0.010, oz: r0.oz || 0, square: 0.34 },
            { y: r0.y + 0.018, rx: r0.rx + 0.006, rz: r0.rz + 0.006, oz: r0.oz || 0, square: 0.34 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
    ];
    // Chunky hexagonal bronze-rimmed sentinel shoulder bulwarks!
    const ps = isFem ? 0.88 : 1.0;
    for (const side of [-1, 1]) {
      entries.push(
        {
          color: bronze,
          geom: transformed(
            createBeveledBlock(THREE, 0.184 * ps, 0.118, 0.188 * ps, { topScaleX: 0.78, topScaleZ: 0.80, bevel: 0.26 }),
            { rot: [0, 0, -side * 0.24], pos: [side * (r4.rx + 0.020), r4.y + 0.030, 0.002] },
          ),
        },
        {
          color: oakLight,
          geom: transformed(
            toFaceted(THREE, new THREE.BoxGeometry(0.116 * ps, 0.068, 0.132 * ps)),
            { rot: [0, 0, -side * 0.24], pos: [side * (r4.rx + 0.036 * ps), r4.y + 0.056, 0.004] },
          ),
        },
      );
    }
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    addSleeves(builder, 0x38523c, bronze, 1.06);
  },

  // 5. Túnica de Archimago (INT 18): High arcane collar, crossed golden stole, glowing sapphire chest medallion & bell robes!
  outfit_archmage_robes(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    rig.hasHighCollar = true;
    const rings = addTorsoShell(builder, 0x2c3569, { roughness: 0.80 });
    const [r0, r1, r2, r3, r4] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const gold = pal.brass;
    const azure = 0x457bc4;
    const entries = [
      // Crossed golden mystical mage stole across chest!
      ...[-1, 1].map((side) => ({
        color: azure,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [side * (r4.rx * 0.44), r4.y + 0.014, f4 + 0.004, 0.034, 0.009],
            [side * (r3.rx * 0.22), r3.y, f3 + 0.009, 0.038, 0.009],
            [0, r2.y + 0.010, f2 + 0.011, 0.044, 0.009],
          ],
          { customNormal: [0, 0, 1] },
        ),
      })),
      // Flowing royal-blue & gold lower robe stole tabard
      {
        color: azure,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r2.y, f2 + 0.010, 0.056, 0.009],
            [0, r0.y - 0.16, frontZOf(r0) + 0.010, 0.088, 0.009],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Golden celestial waist sash + arcane diamond clasp
      {
        color: gold,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.040, rx: r2.rx + 0.018, rz: r2.rz + 0.017, oz: r2.oz || 0, square: r2.square || 0.20 },
            { y: r2.y + 0.042, rx: r2.rx + 0.017, rz: r2.rz + 0.016, oz: r2.oz || 0, square: r2.square || 0.20 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      // Gold robe hem trim
      {
        color: gold,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r0.y - 0.024, rx: r0.rx + 0.006, rz: r0.rz + 0.006, oz: r0.oz || 0, backBoost: r0.backBoost || 0, square: r0.square || 0.16 },
            { y: r0.y + 0.008, rx: r0.rx + 0.003, rz: r0.rz + 0.003, oz: r0.oz || 0, backBoost: r0.backBoost || 0, square: r0.square || 0.16 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
    ];
    addStandingHighCollar(entries, THREE, rings, 0x20274f);
    addSplitCoattails(entries, THREE, rings, 0x262e5c, azure, 0.26);
    addOpenNeckV(entries, THREE, rings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    // Glowing arcane sapphire medallion on chest!
    const gem = transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.036, 0)), {
      scale: [0.95, 1.32, 0.45],
      pos: [0, r3.y + 0.022, f3 + 0.018],
    });
    rig.outfitGroup.add(builder.addMesh(gem, makeGlowMat(builder, 0x4ca6f5, 0.72), { castShadow: false }));
    addSleeves(builder, 0x2c3569, gold, 1.10);
  },

  // 6. Vestiduras del Templo (SAB 18): Overlapping diagonal Y-wrap zen kimono, prayer-bead necklace & wide obi bow!
  outfit_temple_vestments(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const rings = addTorsoShell(builder, 0xf2ebdc, { roughness: 0.86 });
    const [r0, r1, r2, r3, r4] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const jade = 0x358572;
    const violet = 0x7c4e9e;
    const entries = [
      // Diagonal left-over-right kimono Y-wrap lapels in jade!
      {
        color: jade,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [-r4.rx * 0.36, r4.y + 0.024, f4 + 0.004, 0.032, 0.010],
            [r3.rx * 0.08, r3.y - 0.006, f3 + 0.010, 0.034, 0.010],
            [r2.rx * 0.42, r2.y + 0.036, f2 + 0.010, 0.030, 0.010],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      {
        color: 0x2a6b5b,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [r4.rx * 0.36, r4.y + 0.024, f4 + 0.003, 0.028, 0.008],
            [r3.rx * 0.04, r3.y + 0.012, f3 + 0.006, 0.026, 0.008],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Wide royal-violet obi waist sash + gold cord + rear sculpted obi bow!
      {
        color: violet,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.072, rx: r2.rx + 0.020, rz: r2.rz + 0.019, oz: r2.oz || 0, square: r2.square || 0.18 },
            { y: r2.y + 0.072, rx: r2.rx + 0.019, rz: r2.rz + 0.018, oz: r2.oz || 0, square: r2.square || 0.18 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      {
        color: pal.brass,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.014, rx: r2.rx + 0.024, rz: r2.rz + 0.023, oz: r2.oz || 0, square: r2.square || 0.18 },
            { y: r2.y + 0.014, rx: r2.rx + 0.024, rz: r2.rz + 0.023, oz: r2.oz || 0, square: r2.square || 0.18 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      // Sculpted obi bow knot at the small of the back
      {
        color: violet,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.144, 0.100, 0.064)), {
          pos: [0, r2.y, backZOf(r2) - 0.036],
        }),
      },
      // Draped jade front hakama skirt fold
      {
        color: jade,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r2.y - 0.04, f2 + 0.010, 0.072, 0.009],
            [0, r0.y - 0.14, frontZOf(r0) + 0.010, 0.098, 0.009],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
    ];
    // Iconic faceted monk prayer-bead necklace (7 beads curving across upper chest!)
    for (let i = -3; i <= 3; i++) {
      const t = i / 3;
      entries.push({
        color: i === 0 ? violet : 0x8f5d38,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(i === 0 ? 0.024 : 0.019, 0)), {
          pos: [t * (r3.rx * 0.62), r4.y - 0.036 - (1 - t * t) * 0.056, f3 + 0.016 - Math.abs(t) * 0.022],
        }),
      });
    }
    addSplitCoattails(entries, THREE, rings, 0xe6decb, violet, 0.22);
    addOpenNeckV(entries, THREE, rings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    addSleeves(builder, 0xf2ebdc, violet, 1.12);
  },

  // 7. Atuendo de Soberano (CAR 18): Royal crimson coat, ermine standing collar, gold epaulettes & braided chest cords!
  outfit_regal_regalia(builder) {
    const { THREE, rig, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    rig.hasHighCollar = true;
    const rings = addTorsoShell(builder, 0x992434, { roughness: 0.74 });
    const [r0, r1, r2, r3, r4] = rings;
    const f2 = frontZOf(r2), f3 = frontZOf(r3), f4 = frontZOf(r4);
    const gold = 0xebbf46;
    const ermine = 0xf7f2e8;
    const entries = [
      // Ivory royal waistcoat front bordered with golden braided frogs/cords!
      {
        color: ermine,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r4.y - 0.010, f4 + 0.004, 0.058, 0.008],
            [0, r3.y, f3 + 0.006, 0.064, 0.008],
            [0, r2.y, f2 + 0.007, 0.050, 0.008],
            [0, r0.y - 0.020, frontZOf(r0) + 0.007, 0.068, 0.008],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Horizontal royal gold braided chest cords (3 bars!)
      ...[0.058, 0.006, -0.046].map((dy) => ({
        color: gold,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(r3.rx * 0.84, 0.016, 0.016)), {
          pos: [0, r3.y + dy, f3 + 0.012],
        }),
      })),
      // Royal ruby brooch at collarbone
      {
        color: 0xe0263f,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.028, 0)), {
          scale: [1.0, 1.2, 0.5],
          pos: [0, r4.y - 0.014, f4 + 0.014],
        }),
      },
      // Golden sovereign waist belt + emblem buckle
      {
        color: gold,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.042, rx: r2.rx + 0.018, rz: r2.rz + 0.017, oz: r2.oz || 0, square: r2.square || 0.22 },
            { y: r2.y + 0.044, rx: r2.rx + 0.017, rz: r2.rz + 0.016, oz: r2.oz || 0, square: r2.square || 0.22 },
          ],
          8,
          { anglePhase: Math.PI / 8, capBottom: false, capTop: false },
        ),
      },
      {
        color: 0xfff0b0,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.086, 0.076, 0.026)), {
          pos: [0, r2.y, f2 + 0.017],
        }),
      },
    ];
    // Gold tasseled royal shoulder epaulettes!
    const ps = isFem ? 0.86 : 1.0;
    for (const side of [-1, 1]) {
      entries.push(
        {
          color: gold,
          geom: transformed(
            createBeveledBlock(THREE, 0.168 * ps, 0.068, 0.156 * ps, { topScaleX: 0.82, bevel: 0.24 }),
            { rot: [0, 0, -side * 0.22], pos: [side * (r4.rx + 0.018), r4.y + 0.036, 0.002] },
          ),
        },
        {
          color: 0xffe07a,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.048 * ps, 0.078, 0.128 * ps)), {
            rot: [0, 0, -side * 0.10],
            pos: [side * (r4.rx + 0.088 * ps), r4.y - 0.012, 0.002],
          }),
        },
      );
    }
    addStandingHighCollar(entries, THREE, rings, ermine);
    addSplitCoattails(entries, THREE, rings, 0x821d2b, gold, 0.25);
    addOpenNeckV(entries, THREE, rings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(mergeGeometries(THREE, entries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    addSleeves(builder, 0x992434, gold, 1.04);
  },
});

// ── 3. BACK / AURA EQUIPMENT (8 pieces: concave tail-friendly capes & auras!) ─

const BACK_EQUIPMENT = freezeNullMap({
  back_traveler_cloak(builder) {
    addDrapedCloak(builder, {
      width: 0.23,
      length: 0.68,
      color: 0x3b6e4e,
      trimColor: builder.palette.brass,
      collarColor: 0x2f593f,
    });
  },

  back_hero_aura(builder) {
    const { THREE, rig } = builder;
    const auraPivot = new THREE.Group();
    auraPivot.name = 'aura_pivot';
    auraPivot.position.set(0, 0.44, -0.24);
    auraPivot.userData = { baseY: 0.44, spinZ: true };

    // Legendary dual-layer golden sunburst halo (geometric ring + 8 alternating sun-rays!)
    const ringNodes = [];
    for (let i = 0; i <= 8; i++) {
      const a = (i / 8) * Math.PI * 2;
      ringNodes.push([Math.cos(a) * 0.30, Math.sin(a) * 0.30, 0, 0.016]);
    }
    const crystalGeoms = [createTubeGeometry(THREE, ringNodes, 3, { capStart: false, capTip: false })];
    for (let i = 0; i < 8; i++) {
      const a = (i / 8) * Math.PI * 2;
      const major = i % 2 === 0;
      crystalGeoms.push(
        transformed(toFaceted(THREE, new THREE.OctahedronGeometry(major ? 0.058 : 0.040, 0)), {
          scale: [0.58, major ? 1.85 : 1.35, 0.42],
          rot: [0, 0, a - Math.PI / 2],
          pos: [Math.cos(a) * (major ? 0.42 : 0.38), Math.sin(a) * (major ? 0.42 : 0.38), 0],
        }),
      );
    }
    auraPivot.add(
      builder.addMesh(mergeGeometries(THREE, crystalGeoms), makeGlowMat(builder, 0xffd24d, 0.80), { castShadow: false }),
    );
    rig.torsoPivot.add(auraPivot);
    rig.auraPivot = auraPivot;
  },

  back_war_mantle(builder) {
    addDrapedCloak(builder, {
      width: 0.27,
      length: 0.76,
      color: 0xa62a2a,
      trimColor: 0x5c3b28,
      collarColor: 0x543928,
      claspColor: 0xaebbc9,
    });
  },

  back_quiver_cape(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    addDrapedCloak(builder, {
      width: 0.20,
      length: 0.60,
      color: 0x2c574a,
      trimColor: pal.leather,
      arcSpan: Math.PI * 0.74,
    });
    // Diagonal leather chest quiver strap so the quiver integrates physically with the torso!
    const rings = getTorsoRings(raceProfile.torsoProfile, state.gender);
    const r2 = rings[2], r3 = rings[3], r4 = rings[4];
    rig.outfitGroup.add(
      builder.addMesh(
        createSculptedRibbonGeometry(
          THREE,
          [
            [r4.rx * 0.54, r4.y + 0.020, frontZOf(r4) - 0.006, 0.020, 0.009],
            [0, r3.y + 0.008, frontZOf(r3) + 0.013, 0.020, 0.009],
            [-r2.rx * 0.72, r2.y + 0.010, frontZOf(r2) + 0.012, 0.020, 0.009],
          ],
          { normalMode: 'radialXZ' },
        ),
        builder.getMaterial('leather'),
      ),
    );
    // Detailed leather quiver angled so 3 feathered arrows peek visibly over shoulder from FRONT view too!
    const qEntries = [
      {
        color: pal.leather,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.060, 0.044, 0.44, 5)), {
          rot: [0.14, 0, -0.44],
          pos: [0.09, 0.02, -0.02],
        }),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.064, 0.064, 0.032, 5)), {
          rot: [0.14, 0, -0.44],
          pos: [0.16, 0.16, 0.00],
        }),
      },
    ];
    for (const [idx, off] of [-0.026, 0, 0.026].entries()) {
      qEntries.push(
        {
          color: 0x7a5030,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.007, 0.007, 0.14, 3)), {
            rot: [0.14, 0, -0.44],
            pos: [0.20 + off, 0.24 - off * 0.42, 0.02],
          }),
        },
        {
          color: idx % 2 === 0 ? 0xf6efe2 : 0xc94238,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.022, 0.082, 4)), {
            rot: [0.14, 0, -0.44],
            pos: [0.23 + off, 0.30 - off * 0.42, 0.03],
          }),
        },
      );
    }
    rig.backSocket.add(
      builder.addMesh(mergeGeometries(THREE, qEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
  },

  back_guardian_pauldron(builder) {
    addDrapedCloak(builder, {
      width: 0.26,
      length: 0.72,
      color: 0x35573e,
      trimColor: builder.palette.brass,
      collarColor: 0xb88b44,
    });
  },

  back_floating_grimoire(builder) {
    const { THREE, rig, palette: pal } = builder;
    const auraPivot = new THREE.Group();
    auraPivot.name = 'aura_pivot';
    auraPivot.position.set(0.40, 0.50, -0.14);
    auraPivot.rotation.set(0, -0.34, 0);
    auraPivot.userData = { baseY: 0.50, spinZ: false };

    const bookEntries = [
      {
        color: 0x352754,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.16, 0.21, 0.022)), {
          rot: [0.16, 0.46, -0.08],
          pos: [-0.062, 0, 0],
        }),
      },
      {
        color: 0x352754,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.16, 0.21, 0.022)), {
          rot: [0.16, -0.46, 0.08],
          pos: [0.062, 0, 0],
        }),
      },
      {
        color: 0xf9f3e3,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.132, 0.180, 0.018)), {
          rot: [0.16, 0.44, -0.08],
          pos: [-0.056, 0.004, 0.017],
        }),
      },
      {
        color: 0xf9f3e3,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.132, 0.180, 0.018)), {
          rot: [0.16, -0.44, 0.08],
          pos: [0.056, 0.004, 0.017],
        }),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.028, 0.215, 0.030)), {
          rot: [0.16, 0, 0],
          pos: [0, 0, -0.015],
        }),
      },
      // Crimson gilded bookmark ribbon dangling below the levitating tome!
      {
        color: 0xc93842,
        geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.024, 0.105, 0.012)), {
          rot: [0.10, 0, 0.08],
          pos: [0.01, -0.145, 0.005],
        }),
      },
    ];
    auraPivot.add(
      builder.addMesh(mergeGeometries(THREE, bookEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
    );
    // Glowing diamond arcane seal behind book + floating runes!
    const sealNodes = [
      [0, 0.19, -0.05, 0.010],
      [0.19, 0, -0.05, 0.010],
      [0, -0.19, -0.05, 0.010],
      [-0.19, 0, -0.05, 0.010],
      [0, 0.19, -0.05, 0.010],
    ];
    const runeGeoms = [
      createTubeGeometry(THREE, sealNodes, 3, { capStart: false, capTip: false }),
      transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.038, 0)), { pos: [0, 0.16, 0.04] }),
      transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.024, 0)), { pos: [-0.14, -0.10, 0.05] }),
      transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.024, 0)), { pos: [0.14, -0.09, 0.05] }),
    ];
    auraPivot.add(
      builder.addMesh(mergeGeometries(THREE, runeGeoms), makeGlowMat(builder, 0x4ca6f5, 0.78), { castShadow: false }),
    );
    rig.torsoPivot.add(auraPivot);
    rig.auraPivot = auraPivot;
  },

  back_spirit_orbs(builder) {
    const { THREE, rig, palette: pal } = builder;
    const auraPivot = new THREE.Group();
    auraPivot.name = 'aura_pivot';
    auraPivot.position.set(0, 0.42, -0.22);
    auraPivot.rotation.set(0.18, 0, 0);
    auraPivot.userData = { baseY: 0.42, spinZ: true };

    const orbGeoms = [];
    const ringEntries = [];
    for (let i = 0; i < 5; i++) {
      const a = (i / 5) * Math.PI * 2 + Math.PI / 10;
      const x = Math.cos(a) * 0.37;
      const y = Math.sin(a) * 0.34;
      orbGeoms.push(transformed(toFaceted(THREE, new THREE.IcosahedronGeometry(0.050, 0)), { pos: [x, y, 0] }));
      ringEntries.push({
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.070, 0.070, 0.012, 6)), {
          rot: [Math.PI * 0.38, a, 0.3],
          pos: [x, y, 0],
        }),
      });
    }
    auraPivot.add(
      builder.addMesh(mergeGeometries(THREE, orbGeoms), makeGlowMat(builder, 0xc07ef0, 0.76), { castShadow: false }),
    );
    auraPivot.add(
      builder.addMesh(mergeGeometries(THREE, ringEntries, { vertexColors: true }), builder.getMaterial('vertexColored'), {
        castShadow: false,
      }),
    );
    rig.torsoPivot.add(auraPivot);
    rig.auraPivot = auraPivot;
  },

  back_royal_cape(builder) {
    addDrapedCloak(builder, {
      width: 0.28,
      length: 0.80,
      color: 0xa61e32,
      trimColor: builder.palette.brass,
      collarColor: 0xf7f2e8,
      claspColor: 0xffe07a,
      arcSpan: Math.PI * 0.90,
    });
  },
});

// ── 4. HAND EQUIPMENT (7 palm-centered weapons & props + dynamic armPose!) ───
// Every grip passes EXACTLY through [0, 0, 0] of handSocket (center of closed fist!).

const HAND_EQUIPMENT = freezeNullMap({
  hand_lantern: {
    armPose: { dx: -0.44, dz: 0.04 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      // Vertically hanging lantern suspended by a curved iron handle passing RIGHT through the closed fist [0, 0, 0]!
      const lanternGroup = new THREE.Group();
      lanternGroup.name = 'hand_lantern';
      lanternGroup.rotation.set(0.46, 0, -0.14);

      const iron = 0x353c46;
      const frameEntries = [
        // Grip handle bar passing cleanly through the fist at y = 0
        {
          color: iron,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.015, 0.015, 0.11, 5)), {
            rot: [0, 0, Math.PI * 0.5],
            pos: [0, 0, 0],
          }),
        },
        // Arched hanging bail from fist down to lantern roof
        {
          color: pal.brass,
          geom: createTubeGeometry(
            THREE,
            [
              [-0.048, 0.0, 0, 0.010],
              [-0.056, -0.055, 0, 0.010],
              [0, -0.088, 0, 0.012],
              [0.056, -0.055, 0, 0.010],
              [0.048, 0.0, 0, 0.010],
            ],
            3,
          ),
        },
        // Faceted iron lantern roof cap + base saucer
        {
          color: iron,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.092, 0.072, 5)), { pos: [0, -0.115, 0] }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.082, 0.072, 0.022, 5)), { pos: [0, -0.152, 0] }),
        },
        {
          color: iron,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.074, 0.062, 0.032, 5)), { pos: [0, -0.295, 0] }),
        },
        // 4 slim corner mullions framing the glowing flame
        ...[0, 1, 2, 3].map((i) => {
          const a = (i / 4) * Math.PI * 2 + Math.PI / 4;
          return {
            color: iron,
            geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.008, 0.008, 0.145, 3)), {
              pos: [Math.cos(a) * 0.064, -0.222, Math.sin(a) * 0.064],
            }),
          };
        }),
      ];
      lanternGroup.add(
        builder.addMesh(mergeGeometries(THREE, frameEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      const flame = transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.054, 0)), {
        scale: [0.88, 1.38, 0.88],
        pos: [0, -0.224, 0],
      });
      lanternGroup.add(builder.addMesh(flame, makeGlowMat(builder, 0xffbe3d, 0.88), { castShadow: false }));
      rig.handSocket.add(lanternGroup);
    },
  },

  hand_iron_greatsword: {
    armPose: { dx: -0.34, dz: 0.07 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      // Leather grip centered EXACTLY at [0, 0, 0] inside the closed fist!
      const swordGroup = new THREE.Group();
      swordGroup.name = 'hand_greatsword';
      swordGroup.rotation.set(0.56, 0.24, -0.24);

      const swordEntries = [
        // Two-handed wrapped leather grip through palm [0, 0, 0]
        {
          color: pal.leather,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.025, 0.023, 0.26, 6)), { pos: [0, -0.01, 0] }),
        },
        // Heavy faceted brass pommel
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.046, 0)), { pos: [0, -0.155, 0] }),
        },
        // Iconic winged warrior crossguard + crimson jewel inset
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.30, 0.050, 0.054)), { pos: [0, 0.125, 0] }),
        },
        {
          color: 0xc93038,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.032, 0)), {
            scale: [1.0, 1.15, 0.65],
            pos: [0, 0.125, 0.028],
          }),
        },
        // Broad faceted claymore blade + dark central fuller + crisp spear point!
        {
          color: 0xb6c3d1,
          geom: transformed(
            createBeveledBlock(THREE, 0.124, 0.70, 0.034, { topScaleX: 0.76, bevel: 0.22 }),
            { pos: [0, 0.495, 0] },
          ),
        },
        {
          color: 0x6c7b8a,
          geom: transformed(
            toFaceted(THREE, new THREE.BoxGeometry(0.036, 0.56, 0.042)),
            { pos: [0, 0.465, 0] },
          ),
        },
        {
          color: 0xd2dde8,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.068, 0.23, 4)), {
            scale: [1.0, 1.0, 0.36],
            rot: [0, Math.PI * 0.25, 0],
            pos: [0, 0.945, 0],
          }),
        },
      ];
      swordGroup.add(
        builder.addMesh(mergeGeometries(THREE, swordEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      rig.handSocket.add(swordGroup);
    },
  },

  hand_recurve_bow: {
    armPose: { dx: -0.26, dz: 0.06 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      // Bow grip centered EXACTLY at [0, 0, 0] inside the closed fist!
      const bowGroup = new THREE.Group();
      bowGroup.name = 'hand_bow';
      bowGroup.rotation.set(0.32, -0.44, -0.14);

      const bowEntries = [
        // Sculpted elven recurve limbs curving gracefully around grip [0, 0, 0]
        {
          color: 0x6e4628,
          geom: createTubeGeometry(
            THREE,
            [
              [0, -0.50, -0.18, 0.015],
              [0, -0.30, -0.02, 0.024],
              [0, 0.00, 0.00, 0.026],
              [0, 0.30, -0.02, 0.024],
              [0, 0.50, -0.18, 0.015],
            ],
            4,
            { capStart: true, capTip: true },
          ),
        },
        // Gold horn tips at top & bottom of bow
        ...[-1, 1].map((dir) => ({
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.018, 0.075, 4)), {
            rot: [dir > 0 ? -0.8 : Math.PI + 0.8, 0, 0],
            pos: [0, dir * 0.525, -0.205],
          }),
        })),
        // Wrapped leather & brass grip right inside the fist [0, 0, 0]
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.030, 0.030, 0.12, 4)), { pos: [0, 0, 0] }),
        },
        // Crisp taut bowstring
        {
          color: 0xf6f1e6,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.006, 0.006, 0.98, 3)), {
            pos: [0, 0, -0.18],
          }),
        },
        // Nocked feathered hunting arrow resting along the bow!
        {
          color: 0x8a5b36,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.008, 0.008, 0.44, 3)), {
            rot: [Math.PI * 0.5, 0, 0],
            pos: [0.022, 0.045, -0.01],
          }),
        },
        {
          color: 0xc2cedb,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.022, 0.072, 4)), {
            rot: [Math.PI * 0.5, 0, 0],
            pos: [0.022, 0.045, 0.235],
          }),
        },
        {
          color: 0xc94238,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.020, 0.070, 4)), {
            rot: [-Math.PI * 0.5, 0, 0],
            pos: [0.022, 0.045, -0.20],
          }),
        },
      ];
      bowGroup.add(
        builder.addMesh(mergeGeometries(THREE, bowEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      rig.handSocket.add(bowGroup);
    },
  },

  hand_kite_shield: {
    armPose: { dx: -0.38, dz: 0.08 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      // Leather grip handle passes RIGHT through [0, 0, 0] with faceted kite shield hugging the outer forearm!
      const shieldGroup = new THREE.Group();
      shieldGroup.name = 'hand_shield';
      shieldGroup.rotation.set(0.36, -0.82, -0.10);

      const shieldEntries = [
        // Real wooden/leather handle inside the closed fist [0, 0, 0]
        {
          color: pal.leather,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.020, 0.020, 0.14, 5)), { pos: [0, 0, 0] }),
        },
        // Outer metallic beveled rim frame (mounted cleanly at z = +0.055 right against the knuckles!)
        {
          color: 0x8e9ba8,
          geom: transformed(createBeveledBlock(THREE, 0.42, 0.54, 0.036, { bottomScaleX: 0.40, bevel: 0.18 }), {
            pos: [0, 0.06, 0.048],
          }),
        },
        // Inset emerald-oak heraldic field
        {
          color: 0x355c3e,
          geom: transformed(createBeveledBlock(THREE, 0.35, 0.46, 0.032, { bottomScaleX: 0.42, bevel: 0.16 }), {
            pos: [0, 0.06, 0.062],
          }),
        },
        // Embossed golden cross + central shield boss
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.066, 0.34, 0.026)), {
            pos: [0, 0.07, 0.076],
          }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.BoxGeometry(0.25, 0.066, 0.026)), {
            pos: [0, 0.12, 0.076],
          }),
        },
        {
          color: 0xf7d66a,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.060, 0)), {
            scale: [1.0, 1.0, 0.56],
            pos: [0, 0.12, 0.094],
          }),
        },
      ];
      shieldGroup.add(
        builder.addMesh(mergeGeometries(THREE, shieldEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      rig.handSocket.add(shieldGroup);
    },
  },

  hand_arcane_staff: {
    armPose: { dx: -0.26, dz: 0.05 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      // Staff shaft passes directly through the closed fist [0, 0, 0]!
      const staffGroup = new THREE.Group();
      staffGroup.name = 'hand_arcane_staff';
      staffGroup.rotation.set(0.46, 0, -0.18);

      const staffEntries = [
        {
          color: 0x3b2c3d,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.024, 0.019, 1.24, 6)), { pos: [0, 0.28, 0] }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.032, 0.030, 0.045, 6)), { pos: [0, 0.88, 0] }),
        },
        // Twin curved golden crescent prongs cradling the floating crystal!
        ...[-1, 1].map((side) => ({
          color: pal.brass,
          geom: createTubeGeometry(
            THREE,
            [
              [0, 0.88, 0, 0.018],
              [side * 0.095, 0.96, 0, 0.017],
              [side * 0.108, 1.08, 0, 0.013],
              [side * 0.056, 1.15, 0, 0.008],
            ],
            4,
            { capStart: false, capTip: true },
          ),
        })),
      ];
      staffGroup.add(
        builder.addMesh(mergeGeometries(THREE, staffEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      const crystalGeoms = [
        transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.082, 0)), {
          scale: [0.85, 1.42, 0.85],
          pos: [0, 1.04, 0],
        }),
        transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.026, 0)), { pos: [0.14, 1.14, 0.04] }),
      ];
      staffGroup.add(
        builder.addMesh(mergeGeometries(THREE, crystalGeoms), makeGlowMat(builder, 0x4ca6f5, 0.82), { castShadow: false }),
      );
      rig.handSocket.add(staffGroup);
    },
  },

  hand_lotus_staff: {
    armPose: { dx: -0.26, dz: 0.05 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      const staffGroup = new THREE.Group();
      staffGroup.name = 'hand_lotus_staff';
      staffGroup.rotation.set(0.46, 0, -0.18);

      const staffEntries = [
        {
          color: 0xc9a86b,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.022, 0.019, 1.20, 6)), { pos: [0, 0.26, 0] }),
        },
        {
          color: 0x358572,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.046, 0.034, 0.062, 6)), { pos: [0, 0.86, 0] }),
        },
        // 4 open sculpted gold-and-jade lotus petals cradling the spirit pearl!
        ...[0, 1, 2, 3].map((i) => {
          const a = (i / 4) * Math.PI * 2 + Math.PI / 4;
          return {
            color: i % 2 === 0 ? pal.brass : 0x358572,
            geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.052, 0)), {
              scale: [0.68, 1.38, 0.34],
              rot: [0.46, a, 0],
              pos: [Math.sin(a) * 0.072, 0.94, Math.cos(a) * 0.072],
            }),
          };
        }),
        // Hanging violet silk prayer tassel beneath the lotus head!
        {
          color: 0x7c4e9e,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.028, 0.14, 5)), {
            pos: [0.052, 0.74, 0],
          }),
        },
      ];
      staffGroup.add(
        builder.addMesh(mergeGeometries(THREE, staffEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      const lotusPearl = transformed(toFaceted(THREE, new THREE.IcosahedronGeometry(0.074, 0)), {
        scale: [1.04, 0.94, 1.04],
        pos: [0, 0.97, 0],
      });
      staffGroup.add(builder.addMesh(lotusPearl, makeGlowMat(builder, 0xc882f5, 0.78), { castShadow: false }));
      rig.handSocket.add(staffGroup);
    },
  },

  hand_royal_lute: {
    armPose: { dx: -0.32, dz: 0.06 },
    build(builder) {
      const { THREE, rig, palette: pal } = builder;
      // Regal sovereign scepter gripped squarely at the crimson velvet handle [0, 0, 0]!
      const scepterGroup = new THREE.Group();
      scepterGroup.name = 'hand_royal_scepter';
      scepterGroup.rotation.set(0.50, 0, -0.20);

      const scepterEntries = [
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.024, 0.019, 0.80, 6)), { pos: [0, 0.24, 0] }),
        },
        {
          color: 0x9c1f32,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.030, 0.030, 0.20, 6)), { pos: [0, 0, 0] }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.038, 0)), { pos: [0, -0.165, 0] }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.082, 0.095, 6)), {
            rot: [Math.PI, 0, 0],
            pos: [0, 0.635, 0],
          }),
        },
        // 4 golden sunburst spikes framing the glowing imperial orb!
        ...[0, 1, 2, 3].map((i) => {
          const a = (i / 4) * Math.PI * 2;
          return {
            color: 0xf7d66a,
            geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.026, 0.085, 4)), {
              rot: [0, 0, a - Math.PI / 2],
              pos: [Math.cos(a) * 0.105, 0.76 + Math.sin(a) * 0.105, 0],
            }),
          };
        }),
      ];
      scepterGroup.add(
        builder.addMesh(mergeGeometries(THREE, scepterEntries, { vertexColors: true }), builder.getMaterial('vertexColored')),
      );
      const sunGem = transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.068, 0)), { pos: [0, 0.76, 0] });
      scepterGroup.add(builder.addMesh(sunGem, makeGlowMat(builder, 0xffd24d, 0.85), { castShadow: false }));
      rig.handSocket.add(scepterGroup);
    },
  },
});

export const EQUIPMENT_REGISTRY = Object.freeze(
  Object.assign(Object.create(null), {
    head: HEAD_EQUIPMENT,
    outfit: OUTFIT_EQUIPMENT,
    back: BACK_EQUIPMENT,
    hand: HAND_EQUIPMENT,
  }),
);

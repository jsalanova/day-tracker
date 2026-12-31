import {
  createBeveledBlock,
  createLoftGeometry,
  createSculptedRibbonGeometry,
  mergeGeometries,
  toFaceted,
  transformed,
} from './avatar_geom.js';
import { getTorsoRings } from './avatar_body.js';

// ── 4 Tailored Stylized Heroic Starter Outfits (OCP null-prototype registry) ──
// Fitted to athletic Masculine V-taper & Feminine hourglass silhouettes, 100% replaceable by #10 equipment.

export function frontZOf(ring) {
  return ring.rz + (ring.oz || 0) + (ring.frontBoost || 0);
}

export function backZOf(ring) {
  return -(ring.rz - (ring.oz || 0) + (ring.backBoost || 0));
}

export function addSleeves(builder, mainColor, cuffColor, sleeveScaleMul = 1.0) {
  const { THREE, rig, raceProfile, state } = builder;
  const isFem = state.gender === 'FEMININE';
  const isBroad = raceProfile.torsoProfile === 'barrel' || raceProfile.torsoProfile === 'heroic_v';
  const sleeveRadius = (isBroad ? 1.12 : raceProfile.torsoProfile === 'slender' ? 0.88 : 1.0) * (isFem ? 0.84 : 1.0) * sleeveScaleMul;

  for (const [sleeveGroup, side] of [
    [rig.leftSleeveGroup, -1],
    [rig.rightSleeveGroup, 1],
  ]) {
    const sleeveGeom = mergeGeometries(
      THREE,
      [
        {
          color: mainColor,
          geom: transformed(
            createBeveledBlock(THREE, 0.128 * sleeveRadius, 0.120 * sleeveRadius, 0.126 * sleeveRadius, {
              topScaleX: 0.84,
              bevel: 0.28,
            }),
            { pos: [-side * 0.012, -0.010, 0] },
          ),
        },
        {
          color: mainColor,
          geom: createLoftGeometry(
            THREE,
            [
              { y: -0.230, rx: 0.056 * sleeveRadius, rz: 0.058 * sleeveRadius, square: isFem ? 0.14 : 0.30 },
              { y: -0.110, rx: 0.064 * sleeveRadius, rz: 0.066 * sleeveRadius, square: isFem ? 0.14 : 0.30 },
              { y: 0.000, rx: 0.070 * sleeveRadius, rz: 0.070 * sleeveRadius, ox: -side * 0.010, square: isFem ? 0.16 : 0.28 },
            ],
            6,
            { anglePhase: Math.PI / 6 },
          ),
        },
        {
          color: cuffColor,
          geom: createLoftGeometry(
            THREE,
            [
              { y: -0.262, rx: 0.062 * sleeveRadius, rz: 0.064 * sleeveRadius, square: isFem ? 0.18 : 0.34 },
              { y: -0.214, rx: 0.066 * sleeveRadius, rz: 0.068 * sleeveRadius, square: isFem ? 0.18 : 0.34 },
            ],
            6,
            { anglePhase: Math.PI / 6 },
          ),
        },
      ],
      { vertexColors: true },
    );
    sleeveGroup.add(builder.addMesh(sleeveGeom, builder.getMaterial('vertexColored')));
  }
}

export function addOpenNeckV(entries, THREE, torsoRings, skinColor, isFem) {
  // Subtle clean collarbone / open V-neck skin accent so collars never look stifling or blocky
  const r4 = torsoRings[4];
  const r5 = torsoRings[5];
  entries.push({
    color: skinColor,
    geom: createSculptedRibbonGeometry(
      THREE,
      [
        [0, r5.y + 0.004, frontZOf(r5) + 0.004, isFem ? 0.048 : 0.052, 0.012],
        [0, r4.y + 0.018, frontZOf(r4) + 0.002, isFem ? 0.042 : 0.040, 0.012],
        [0, r4.y - (isFem ? 0.052 : 0.032), frontZOf(r4) + 0.006, 0.008, 0.008],
      ],
      { customNormal: [0, 0.15, 1] },
    ),
  });
}

function addSpeciesShoulderAccent(entries, THREE, raceProfile, pal, torsoRings, tunicDark) {
  const sx = torsoRings[4].rx + 0.014;
  if (raceProfile.id === 'ORC') {
    entries.push(
      {
        color: pal.leather,
        geom: transformed(
          createBeveledBlock(THREE, 0.156, 0.094, 0.164, { topScaleX: 0.78, topScaleZ: 0.80, bevel: 0.24 }),
          { rot: [0, 0, 0.28], pos: [-sx, torsoRings[4].y + 0.018, 0.004] },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.020, 0)), {
          pos: [-sx - 0.030, torsoRings[4].y + 0.042, 0.042],
        }),
      },
    );
  } else if (raceProfile.id === 'DWARF') {
    for (const side of [-1, 1]) {
      entries.push({
        color: tunicDark,
        geom: transformed(
          createBeveledBlock(THREE, 0.114, 0.068, 0.138, { topScaleX: 0.82, bevel: 0.22 }),
          { rot: [0, 0, -side * 0.22], pos: [side * (sx - 0.012), torsoRings[4].y + 0.014, 0.002] },
        ),
      });
    }
  } else if (raceProfile.id === 'TIEFLING') {
    entries.push({
      color: tunicDark,
      geom: transformed(
        createBeveledBlock(THREE, 0.122, 0.082, 0.144, { topScaleX: 0.76, bevel: 0.22 }),
        { rot: [0.06, -0.18, -0.26], pos: [sx - 0.010, torsoRings[4].y + 0.014, -0.008] },
      ),
    });
  }
}

const rawBaseOutfitBuilders = {
  traveler(builder) {
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const torsoRings = getTorsoRings(raceProfile.torsoProfile, state.gender);
    const chestScale = torsoRings[4].rx / 0.21;

    rig.outfitGroup.add(
      builder.addMesh(
        createLoftGeometry(THREE, torsoRings, 8, { anglePhase: Math.PI / 8 }),
        builder.getMaterial('tunic'),
      ),
    );

    const tunicDark = new THREE.Color(pal.tunic).multiplyScalar(0.84);
    const r0 = torsoRings[0];
    const r1 = torsoRings[1];
    const r2 = torsoRings[2];
    const r3 = torsoRings[3];
    const r4 = torsoRings[4];
    const r5 = torsoRings[5];

    const trimEntries = [
      // Crisp lower hem trim
      {
        color: pal.shirt,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r0.y - 0.022, rx: r0.rx + 0.004, rz: r0.rz + 0.004, oz: r0.oz || 0, backBoost: r0.backBoost || 0, square: r0.square || 0.14 },
            { y: r0.y + 0.004, rx: r0.rx + 0.002, rz: r0.rz + 0.002, oz: r0.oz || 0, backBoost: r0.backBoost || 0, square: r0.square || 0.14 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      // Sleek sculpted traveler scarf sitting cleanly OVER shoulders & chest (zero clipping!)
      {
        color: pal.accent,
        geom: createLoftGeometry(
          THREE,
          [
            {
              y: r4.y + 0.004,
              rx: r4.rx * 0.88 + 0.016,
              rz: r4.rz + 0.020,
              oz: (r4.oz || 0) + 0.006,
              frontBoost: (r4.frontBoost || 0) + 0.024,
              tiltX: -0.016,
              square: isFem ? 0.16 : 0.30,
            },
            {
              y: r4.y + 0.050,
              rx: r4.rx * 0.68 + 0.014,
              rz: r4.rz * 0.88 + 0.016,
              oz: (r4.oz || 0) + 0.004,
              frontBoost: (r4.frontBoost || 0) * 0.55 + 0.014,
              tiltX: -0.008,
              square: isFem ? 0.14 : 0.26,
            },
            {
              y: r5.y - 0.006,
              rx: r5.rx + 0.018,
              rz: r5.rz + 0.016,
              oz: 0.002,
              square: 0.18,
            },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      // Contoured leather waist belt accentuating V-taper / hourglass waist!
      {
        color: pal.leather,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.044, rx: r2.rx + 0.016, rz: r2.rz + 0.015, oz: r2.oz || 0, square: r2.square || 0.20 },
            { y: r2.y + 0.044, rx: r2.rx + 0.015, rz: r2.rz + 0.014, oz: r2.oz || 0, square: r2.square || 0.20 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      // Crossbody leather strap following sculpted chest -> cinched waist cleanly
      {
        color: pal.leather,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [-0.112 * chestScale, r4.y + 0.022, frontZOf(r4) - 0.012, 0.022, 0.011],
            [-0.036 * chestScale, r3.y + 0.020, frontZOf(r3) + 0.012, 0.022, 0.011],
            [0.046 * chestScale, (r3.y + r2.y) * 0.5, (frontZOf(r3) + frontZOf(r2)) * 0.5 + 0.014, 0.022, 0.011],
            [r2.rx * 0.84, r2.y + 0.012, frontZOf(r2) + 0.010, 0.022, 0.011],
          ],
          { normalMode: 'radialXZ' },
        ),
      },
      {
        color: pal.leather,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [-0.112 * chestScale, r4.y + 0.022, backZOf(r4) + 0.010, 0.022, 0.011],
            [-0.036 * chestScale, r3.y + 0.020, backZOf(r3) - 0.010, 0.022, 0.011],
            [0.046 * chestScale, (r3.y + r2.y) * 0.5, (backZOf(r3) + backZOf(r2)) * 0.5 - 0.010, 0.022, 0.011],
            [r2.rx * 0.84, r2.y + 0.012, backZOf(r2) - 0.008, 0.022, 0.011],
          ],
          { normalMode: 'radialXZ' },
        ),
      },
      {
        color: pal.leather,
        geom: transformed(
          createBeveledBlock(THREE, 0.074, 0.102, 0.096, { topScaleX: 0.88, bevel: 0.20 }),
          { pos: [r1.rx + 0.016, r1.y + 0.022, 0.024] },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(
          createBeveledBlock(
            THREE,
            raceProfile.id === 'DWARF' ? 0.094 : 0.074,
            raceProfile.id === 'DWARF' ? 0.082 : 0.068,
            0.032,
            { bevel: 0.22 },
          ),
          { pos: [0, r2.y, frontZOf(r2) + 0.016] },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.016, 0)), {
          pos: [r1.rx + 0.054, r1.y + 0.034, 0.030],
        }),
      },
    ];

    addSpeciesShoulderAccent(trimEntries, THREE, raceProfile, pal, torsoRings, tunicDark);
    rig.outfitGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, trimEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );

    const scarfDrapeGeom = createLoftGeometry(
      THREE,
      [
        { y: -0.22, rx: 0.040, rz: 0.014, oz: -0.028, square: 0.45 },
        { y: -0.10, rx: 0.062, rz: 0.020, oz: -0.018, square: 0.45 },
        { y: 0.00, rx: 0.072, rz: 0.022, oz: -0.004, square: 0.45 },
      ],
      6,
      { anglePhase: Math.PI / 6 },
    );
    rig.scarfTailPivot.add(builder.addMesh(scarfDrapeGeom, builder.getMaterial('accent')));

    addSleeves(builder, pal.tunic, pal.shirt);
  },

  explorer(builder) {
    // Tailored open-front vest accentuating V-taper / hourglass waist over crisp cream collared shirt!
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const torsoRings = getTorsoRings(raceProfile.torsoProfile, state.gender);
    const vestTrim = new THREE.Color(pal.tunic).multiplyScalar(0.76);

    rig.outfitGroup.add(
      builder.addMesh(
        createLoftGeometry(THREE, torsoRings, 8, { anglePhase: Math.PI / 8 }),
        builder.getMaterial('tunic'),
      ),
    );

    const r1 = torsoRings[1];
    const r2 = torsoRings[2];
    const r3 = torsoRings[3];
    const r4 = torsoRings[4];
    const r5 = torsoRings[5];
    const f2 = frontZOf(r2);
    const f3 = frontZOf(r3);
    const f4 = frontZOf(r4);

    const entries = [
      // Contoured cream shirt front hugging sculpted chest -> slim waist flush
      {
        color: pal.shirt,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r4.y + 0.044, f4 + 0.002, r4.rx * 0.34, 0.013],
            [0, r3.y, f3 + 0.006, r3.rx * 0.28, 0.013],
            [0, r2.y + 0.022, f2 + 0.006, r2.rx * 0.24, 0.012],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Twin crisp tailored vest lapels
      ...[-1, 1].map((side) => ({
        color: vestTrim,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [side * r4.rx * 0.36, r4.y + 0.036, f4 + 0.005, 0.022, 0.014],
            [side * r3.rx * 0.30, r3.y, f3 + 0.009, 0.022, 0.014],
            [side * r2.rx * 0.26, r2.y + 0.022, f2 + 0.009, 0.020, 0.012],
          ],
          { customNormal: [side * 0.22, 0, 1] },
        ),
      })),
      // Sleek rolled explorer hood-cowl sitting neatly behind neck & shoulders in accentColor
      {
        color: pal.accent,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r4.y + 0.008, rx: r4.rx * 0.78, rz: r4.rz + 0.020, oz: -0.022, square: isFem ? 0.16 : 0.30 },
            { y: r5.y - 0.018, rx: r5.rx + 0.048, rz: r5.rz + 0.042, oz: -0.026, square: isFem ? 0.14 : 0.26 },
            { y: r5.y + 0.016, rx: r5.rx + 0.018, rz: r5.rz + 0.018, oz: -0.010, square: 0.18 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      // Fitted leather belt + brass buckle + twin hip pouches
      {
        color: pal.leather,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.046, rx: r2.rx + 0.018, rz: r2.rz + 0.017, oz: r2.oz || 0, square: r2.square || 0.22 },
            { y: r2.y + 0.046, rx: r2.rx + 0.016, rz: r2.rz + 0.015, oz: r2.oz || 0, square: r2.square || 0.22 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(
          createBeveledBlock(THREE, 0.078, 0.072, 0.032, { bevel: 0.22 }),
          { pos: [0, r2.y, f2 + 0.018] },
        ),
      },
      ...[-1, 1].map((side) => ({
        color: pal.leather,
        geom: transformed(
          createBeveledBlock(THREE, 0.068, 0.096, 0.090, { topScaleX: 0.88, bevel: 0.20 }),
          { pos: [side * (r1.rx + 0.014), r1.y + 0.020, 0.026] },
        ),
      })),
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.018, 0)), {
          pos: [r3.rx * 0.30, r3.y + 0.048, f3 + 0.020],
        }),
      },
    ];

    addOpenNeckV(entries, THREE, torsoRings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );

    addSleeves(builder, pal.shirt, pal.accent, 0.96);
  },

  scholar(builder) {
    // High-fashion fantasy mage coat: cinched waist sash + open-front split long coat-tails over tall boots!
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const torsoRings = getTorsoRings(raceProfile.torsoProfile, state.gender);

    rig.outfitGroup.add(
      builder.addMesh(
        createLoftGeometry(THREE, torsoRings, 8, { anglePhase: Math.PI / 8 }),
        builder.getMaterial('tunic'),
      ),
    );

    const r0 = torsoRings[0];
    const r1 = torsoRings[1];
    const r2 = torsoRings[2];
    const r3 = torsoRings[3];
    const r4 = torsoRings[4];
    const r5 = torsoRings[5];
    const f2 = frontZOf(r2);
    const f3 = frontZOf(r3);
    const f4 = frontZOf(r4);
    const tunicShade = new THREE.Color(pal.tunic).multiplyScalar(0.88);

    const entries = [
      // Crisp sculpted high collar framing open V-neck
      {
        color: pal.shirt,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r4.y + 0.024, rx: r5.rx + 0.028, rz: r5.rz + 0.022, oz: 0.004, square: 0.20 },
            { y: r5.y + 0.018, rx: r5.rx + 0.010, rz: r5.rz + 0.008, square: 0.16 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      // Contoured scholar front stole & waist sash in accentColor
      {
        color: pal.accent,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r4.y + 0.018, f4 + 0.006, 0.048, 0.013],
            [0, r3.y, f3 + 0.008, 0.052, 0.013],
            [0, r2.y, f2 + 0.010, 0.046, 0.013],
            [0, r1.y - 0.020, frontZOf(r1) + 0.008, 0.052, 0.013],
            [0, r0.y - 0.020, frontZOf(r0) + 0.008, 0.058, 0.013],
          ],
          { customNormal: [0, 0, 1] },
        ),
      },
      // Stylish cohesive open-front split long coat-tails hugging thighs cleanly (zero sticking wings!)
      ...[-1, 1].map((side) => ({
        color: tunicShade,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [side * (r1.rx * 0.88), r1.y + 0.01, -0.012, 0.078, 0.016],
            [side * (r0.rx * 0.96), r0.y - 0.02, -0.020, 0.088, 0.016],
            [side * (r0.rx * 0.98), r0.y - 0.20, -0.026, 0.094, 0.016],
          ],
          { normalMode: 'radialXZ' },
        ),
      })),
      // Flowing back coat panel hugging the lower hem seamlessly (zero floating stick!)
      {
        color: pal.accent,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0, r2.y, backZOf(r2) - 0.008, 0.068, 0.014],
            [0, r1.y - 0.01, backZOf(r1) - 0.008, 0.092, 0.014],
            [0, r0.y - 0.02, backZOf(r0) - 0.008, 0.112, 0.014],
            [0, r0.y - 0.20, backZOf(r0) - 0.016, 0.128, 0.014],
          ],
          { customNormal: [0, 0, -1] },
        ),
      },
      // Wide cinched waist sash + gold diamond clasp
      {
        color: pal.accent,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.044, rx: r2.rx + 0.020, rz: r2.rz + 0.020, oz: r2.oz || 0, square: r2.square || 0.20 },
            { y: r2.y + 0.048, rx: r2.rx + 0.018, rz: r2.rz + 0.018, oz: r2.oz || 0, square: r2.square || 0.20 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.030, 0)), {
          scale: [1.05, 1.05, 0.45],
          pos: [0, r4.y - 0.014, f4 + 0.020],
        }),
      },
      // Leather scroll tube slung at the hip
      {
        color: pal.leather,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.028, 0.028, 0.165, 6)), {
          rot: [0.32, 0, -0.24],
          pos: [r1.rx + 0.024, r1.y + 0.01, 0.01],
        }),
      },
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.031, 0.031, 0.020, 6)), {
          rot: [0.32, 0, -0.24],
          pos: [r1.rx + 0.040, r1.y + 0.072, 0.030],
        }),
      },
    ];

    addOpenNeckV(entries, THREE, torsoRings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );

    addSleeves(builder, pal.tunic, pal.accent, 1.04);
  },

  ranger(builder) {
    // Sleek fitted scout tunic with dramatic asymmetric shoulder half-capelet & tailored cross-harness!
    const { THREE, rig, raceProfile, state, palette: pal } = builder;
    const isFem = state.gender === 'FEMININE';
    const torsoRings = getTorsoRings(raceProfile.torsoProfile, state.gender);
    const chestScale = torsoRings[4].rx / 0.21;

    rig.outfitGroup.add(
      builder.addMesh(
        createLoftGeometry(THREE, torsoRings, 8, { anglePhase: Math.PI / 8 }),
        builder.getMaterial('tunic'),
      ),
    );

    const r1 = torsoRings[1];
    const r2 = torsoRings[2];
    const r3 = torsoRings[3];
    const r4 = torsoRings[4];
    const r5 = torsoRings[5];
    const f2 = frontZOf(r2);
    const f3 = frontZOf(r3);
    const f4 = frontZOf(r4);
    const accentShade = new THREE.Color(pal.accent).multiplyScalar(0.86);

    const entries = [
      // Dark scout collar base
      {
        color: pal.leather,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r4.y + 0.020, rx: r5.rx + 0.022, rz: r5.rz + 0.018, oz: 0.006, square: 0.20 },
            { y: r5.y + 0.008, rx: r5.rx - 0.004, rz: r5.rz - 0.002, square: 0.16 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      // Sleek asymmetric shoulder half-capelet draped over left shoulder in accentColor
      {
        color: pal.accent,
        geom: transformed(
          createBeveledBlock(THREE, r4.rx * 1.34, 0.132, r4.rz * 2.24, {
            topScaleX: 0.80,
            topScaleZ: 0.80,
            bevel: 0.24,
          }),
          { rot: [0.06, 0.12, 0.28], pos: [-r4.rx * 0.42, r4.y + 0.016, -0.006] },
        ),
      },
      // Draped front chest lapel contoured cleanly onto chest
      {
        color: accentShade,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [-r4.rx * 0.44, r4.y + 0.012, f4 + 0.004, r4.rx * 0.42, 0.016],
            [-r3.rx * 0.34, r3.y + 0.028, f3 + 0.010, r3.rx * 0.34, 0.014],
            [-r2.rx * 0.22, r3.y - 0.066, f3 + 0.006, r2.rx * 0.16, 0.010],
          ],
          { customNormal: [-0.25, 0, 1] },
        ),
      },
      // Gold cloak pin
      {
        color: pal.brass,
        geom: transformed(toFaceted(THREE, new THREE.OctahedronGeometry(0.026, 0)), {
          scale: [1.0, 1.0, 0.48],
          pos: [r4.rx * 0.26, r4.y + 0.004, f4 + 0.020],
        }),
      },
      // Cinched scout belt + opposite diagonal harness + pouch
      {
        color: pal.leather,
        geom: createLoftGeometry(
          THREE,
          [
            { y: r2.y - 0.044, rx: r2.rx + 0.018, rz: r2.rz + 0.016, oz: r2.oz || 0, square: r2.square || 0.24 },
            { y: r2.y + 0.044, rx: r2.rx + 0.016, rz: r2.rz + 0.015, oz: r2.oz || 0, square: r2.square || 0.24 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      },
      {
        color: pal.leather,
        geom: createSculptedRibbonGeometry(
          THREE,
          [
            [0.110 * chestScale, r4.y + 0.020, f4 - 0.010, 0.022, 0.011],
            [0.036 * chestScale, r3.y + 0.018, f3 + 0.012, 0.022, 0.011],
            [-0.046 * chestScale, (r3.y + r2.y) * 0.5, (f3 + f2) * 0.5 + 0.014, 0.022, 0.011],
            [-r2.rx * 0.84, r2.y + 0.012, f2 + 0.010, 0.022, 0.011],
          ],
          { normalMode: 'radialXZ' },
        ),
      },
      {
        color: pal.brass,
        geom: transformed(
          createBeveledBlock(THREE, 0.076, 0.068, 0.032, { bevel: 0.22 }),
          { pos: [0, r2.y, f2 + 0.018] },
        ),
      },
      {
        color: pal.leather,
        geom: transformed(
          createBeveledBlock(THREE, 0.072, 0.100, 0.094, { topScaleX: 0.88, bevel: 0.20 }),
          { pos: [r1.rx + 0.016, r1.y + 0.020, 0.024] },
        ),
      },
    ];

    addOpenNeckV(entries, THREE, torsoRings, pal.skin, isFem);
    rig.outfitGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );

    // Sweeping back half-cape flowing out of shoulder mantle (zero gap!)
    const capeBackGeom = createLoftGeometry(
      THREE,
      [
        { y: -0.42, rx: 0.138, rz: 0.018, oz: -0.044, ox: -0.04, square: 0.44 },
        { y: -0.20, rx: 0.132, rz: 0.022, oz: -0.018, ox: -0.03, square: 0.44 },
        { y: 0.03, rx: 0.118, rz: 0.026, oz: 0.016, ox: -0.02, square: 0.42 },
      ],
      6,
      { anglePhase: Math.PI / 6 },
    );
    rig.scarfTailPivot.add(builder.addMesh(capeBackGeom, builder.getMaterial('accent')));

    addSleeves(builder, pal.tunic, pal.leather, 0.96);
  },
};

export const BASE_OUTFIT_BUILDERS = Object.freeze(Object.assign(Object.create(null), rawBaseOutfitBuilders));

import {
  createBeveledBlock,
  createLoftGeometry,
  mergeGeometries,
  transformed,
} from './avatar_geom.js';

// ── Stylized Heroic Low-Poly Anatomy (~4.1-4.3 heads tall, Synty / FTK2 style) ─
// MASCULINE: broad sculpted V-taper shoulders, defined chest plane & narrow athletic waist.
// FEMININE: slender shoulders, sculpted bust, cinched hourglass waist & shapely hips/legs.

const MASCULINE_TORSO_RINGS = Object.freeze({
  balanced: [
    { y: -0.16, rx: 0.194, rz: 0.136, oz: -0.006, square: 0.22 },
    { y: -0.03, rx: 0.174, rz: 0.126, oz: -0.004, square: 0.22 },
    { y: 0.11, rx: 0.144, rz: 0.106, oz: 0.002, square: 0.26 },
    { y: 0.27, rx: 0.196, rz: 0.132, oz: 0.006, frontBoost: 0.024, square: 0.34 },
    { y: 0.43, rx: 0.232, rz: 0.134, oz: 0.004, frontBoost: 0.030, square: 0.38 },
    { y: 0.52, rx: 0.098, rz: 0.088, square: 0.18 },
  ],
  slender: [
    { y: -0.17, rx: 0.178, rz: 0.124, oz: -0.006, square: 0.16 },
    { y: -0.03, rx: 0.158, rz: 0.116, oz: -0.004, square: 0.16 },
    { y: 0.12, rx: 0.130, rz: 0.098, oz: 0.002, square: 0.20 },
    { y: 0.28, rx: 0.178, rz: 0.122, oz: 0.006, frontBoost: 0.020, square: 0.26 },
    { y: 0.44, rx: 0.212, rz: 0.124, oz: 0.003, frontBoost: 0.024, square: 0.28 },
    { y: 0.53, rx: 0.088, rz: 0.082, square: 0.14 },
  ],
  barrel: [
    { y: -0.15, rx: 0.228, rz: 0.164, oz: -0.004, square: 0.36 },
    { y: -0.02, rx: 0.210, rz: 0.154, oz: -0.002, square: 0.38 },
    { y: 0.11, rx: 0.186, rz: 0.142, oz: 0.004, square: 0.42 },
    { y: 0.27, rx: 0.228, rz: 0.162, oz: 0.008, frontBoost: 0.026, square: 0.46 },
    { y: 0.42, rx: 0.246, rz: 0.156, oz: 0.006, frontBoost: 0.028, square: 0.46 },
    { y: 0.51, rx: 0.122, rz: 0.106, square: 0.28 },
  ],
  heroic_v: [
    { y: -0.16, rx: 0.204, rz: 0.146, oz: -0.004, square: 0.30 },
    { y: -0.03, rx: 0.184, rz: 0.136, oz: -0.002, square: 0.32 },
    { y: 0.11, rx: 0.158, rz: 0.122, oz: 0.004, square: 0.38 },
    { y: 0.28, rx: 0.236, rz: 0.158, oz: 0.010, frontBoost: 0.036, square: 0.46 },
    { y: 0.44, rx: 0.274, rz: 0.158, oz: 0.008, frontBoost: 0.040, square: 0.50 },
    { y: 0.52, rx: 0.114, rz: 0.100, square: 0.28 },
  ],
});

const FEMININE_TORSO_RINGS = Object.freeze({
  balanced: [
    { y: -0.16, rx: 0.214, rz: 0.150, oz: -0.010, backBoost: 0.018, square: 0.08 },
    { y: -0.01, rx: 0.194, rz: 0.138, oz: -0.012, backBoost: 0.026, square: 0.08 },
    { y: 0.14, rx: 0.112, rz: 0.090, oz: -0.004, square: 0.10 },
    { y: 0.31, rx: 0.166, rz: 0.114, oz: 0.004, frontBoost: 0.068, square: 0.14 },
    { y: 0.44, rx: 0.172, rz: 0.102, oz: 0.000, frontBoost: 0.010, square: 0.16 },
    { y: 0.52, rx: 0.072, rz: 0.068, square: 0.10 },
  ],
  slender: [
    { y: -0.17, rx: 0.200, rz: 0.142, oz: -0.010, backBoost: 0.018, square: 0.06 },
    { y: -0.01, rx: 0.184, rz: 0.130, oz: -0.012, backBoost: 0.024, square: 0.06 },
    { y: 0.15, rx: 0.104, rz: 0.084, oz: -0.004, square: 0.08 },
    { y: 0.32, rx: 0.156, rz: 0.108, oz: 0.004, frontBoost: 0.062, square: 0.12 },
    { y: 0.45, rx: 0.162, rz: 0.096, oz: 0.000, frontBoost: 0.008, square: 0.12 },
    { y: 0.53, rx: 0.068, rz: 0.064, square: 0.08 },
  ],
  barrel: [
    // Curvy stout shieldmaiden dwarf silhouette!
    { y: -0.15, rx: 0.236, rz: 0.168, oz: -0.008, backBoost: 0.022, square: 0.20 },
    { y: -0.01, rx: 0.218, rz: 0.156, oz: -0.010, backBoost: 0.028, square: 0.20 },
    { y: 0.14, rx: 0.144, rz: 0.114, oz: -0.002, square: 0.22 },
    { y: 0.30, rx: 0.194, rz: 0.134, oz: 0.006, frontBoost: 0.066, square: 0.26 },
    { y: 0.43, rx: 0.198, rz: 0.120, oz: 0.002, frontBoost: 0.012, square: 0.26 },
    { y: 0.51, rx: 0.088, rz: 0.082, square: 0.16 },
  ],
  heroic_v: [
    // Fierce athletic Amazonian orc warrior silhouette!
    { y: -0.16, rx: 0.220, rz: 0.156, oz: -0.010, backBoost: 0.022, square: 0.14 },
    { y: -0.01, rx: 0.202, rz: 0.144, oz: -0.012, backBoost: 0.028, square: 0.14 },
    { y: 0.14, rx: 0.126, rz: 0.102, oz: -0.002, square: 0.18 },
    { y: 0.31, rx: 0.186, rz: 0.128, oz: 0.006, frontBoost: 0.070, square: 0.22 },
    { y: 0.44, rx: 0.206, rz: 0.118, oz: 0.002, frontBoost: 0.014, square: 0.24 },
    { y: 0.52, rx: 0.084, rz: 0.078, square: 0.14 },
  ],
});

/**
 * Returns torso cross-section rings tailored to species profile + gender silhouette.
 */
export function getTorsoRings(torsoProfile, gender = 'MASCULINE') {
  const table = gender === 'FEMININE' ? FEMININE_TORSO_RINGS : MASCULINE_TORSO_RINGS;
  return table[torsoProfile] || table.balanced;
}

export function createRigHierarchy(THREE, raceProfile, gender, ownedMaterials, ownedTextures) {
  const isFem = gender === 'FEMININE';
  const root = new THREE.Group();
  root.name = 'avatar_root';
  root.rotation.set(0, 0, 0);

  const gx = isFem ? 0.96 : 1.0;
  const gz = isFem ? 0.97 : 1.0;
  root.scale.set(raceProfile.bodyScale[0] * gx, raceProfile.bodyScale[1], raceProfile.bodyScale[2] * gz);

  const makeGroup = (name, parent, pos = null, rot = null, scale = null) => {
    const g = new THREE.Group();
    g.name = name;
    if (pos) g.position.set(pos[0], pos[1], pos[2]);
    if (rot) g.rotation.set(rot[0], rot[1], rot[2]);
    if (scale) g.scale.set(scale[0], scale[1], scale[2]);
    parent.add(g);
    return g;
  };

  const torsoRings = getTorsoRings(raceProfile.torsoProfile, gender);
  const pelvisPivot = makeGroup('pelvis_pivot', root, [0, raceProfile.pelvisY, 0]);
  const torsoPivot = makeGroup(
    'torso_pivot',
    pelvisPivot,
    [0, 0, 0],
    [0, 0, isFem ? 0.025 : 0], // Subtle confident contrapposto tilt on Feminine!
  );
  const outfitGroup = makeGroup('outfit_group', torsoPivot);
  const scarfTailPivot = makeGroup('scarf_tail_pivot', torsoPivot, [0, 0.45, -torsoRings[4].rz - 0.014]);
  const backSocket = makeGroup('back_socket', torsoPivot, [0, 0.36, -torsoRings[4].rz - 0.03]);

  // Heroic stylized head scale (~4.1-4.3 heads tall!) keeping all head-local hairstyles/horns aligned
  const hs = isFem ? 0.96 : 1.0;
  const headScale = [
    raceProfile.headScale[0] * hs,
    raceProfile.headScale[1] * (isFem ? 0.98 : 1.0),
    raceProfile.headScale[2] * hs,
  ];
  const headPivot = makeGroup(
    'head_pivot',
    torsoPivot,
    [0, raceProfile.headY, 0],
    [isFem ? -0.02 : -0.03, 0, isFem ? -0.02 : 0], // Chin slightly lifted & confident!
    headScale,
  );
  const faceGroup = makeGroup('face_group', headPivot);
  const eyesPivot = makeGroup('eyes_pivot', headPivot, [0, raceProfile.eyeY, 0]);
  const facialHairGroup = makeGroup('facial_hair_group', headPivot);
  const hairGroup = makeGroup('hair_group', headPivot);
  const headSocket = makeGroup('head_socket', headPivot, [0, 0.54, 0]);

  const armX = torsoRings[4].rx + (isFem ? 0.012 : 0.020);
  const leftArmZ = isFem ? -0.13 : -0.17;
  const rightArmZ = isFem ? 0.13 : 0.17;
  const leftArmX = isFem ? 0.06 : 0.07;
  const rightArmX = isFem ? -0.06 : -0.05;

  const leftArmPivot = makeGroup('left_arm_pivot', torsoPivot, [-armX, 0.43, 0], [leftArmX, 0, leftArmZ]);
  const leftSleeveGroup = makeGroup('left_sleeve_group', leftArmPivot);

  const rightArmPivot = makeGroup('right_arm_pivot', torsoPivot, [armX, 0.43, 0], [rightArmX, 0, rightArmZ]);
  const rightSleeveGroup = makeGroup('right_sleeve_group', rightArmPivot);
  // Centered right at the closed fist palm center so every weapon grip sits flush in hand!
  const handSocket = makeGroup('hand_socket', rightArmPivot, [0.0, -0.496, 0.076]);

  const legX = isFem ? raceProfile.legOffsetX * 0.86 : raceProfile.legOffsetX;
  const leftLegY = isFem ? 0.14 : 0.18;
  const rightLegY = isFem ? -0.14 : -0.18;
  const leftLegZ = isFem ? 0.018 : -0.032;
  const rightLegZ = isFem ? -0.018 : 0.032;
  const leftLegPivot = makeGroup('left_leg_pivot', pelvisPivot, [-legX, 0.0, 0], [0.03, leftLegY, leftLegZ]);
  const rightLegPivot = makeGroup('right_leg_pivot', pelvisPivot, [legX, 0.0, 0], [-0.03, rightLegY, rightLegZ]);

  return {
    raceId: raceProfile.id,
    gender,
    headProfile: raceProfile.headProfile,
    raceFeatures: new Set(),
    root,
    pelvisPivot,
    torsoPivot,
    outfitGroup,
    scarfTailPivot,
    tailPivot: null,
    earsPivot: null,
    auraPivot: null,
    headCoversCrown: false,
    hasHighCollar: false,
    backSocket,
    headPivot,
    faceGroup,
    eyesPivot,
    facialHairGroup,
    hairGroup,
    headSocket,
    leftArmPivot,
    leftSleeveGroup,
    rightArmPivot,
    rightSleeveGroup,
    handSocket,
    leftLegPivot,
    rightLegPivot,
    ownedMaterials,
    ownedTextures,
    restPose: {
      pelvisY: raceProfile.pelvisY,
      torsoX: 0,
      torsoZ: isFem ? 0.025 : 0,
      headX: isFem ? -0.02 : -0.03,
      headY: 0,
      leftArmZ,
      rightArmZ,
      leftArmX,
      rightArmX,
      leftLegX: 0.03,
      leftLegY,
      leftLegZ,
      rightLegX: -0.03,
      rightLegY,
      rightLegZ,
    },
  };
}

export function buildLegsAndBoots(builder) {
  const { THREE, rig, raceProfile, state, palette: pal } = builder;
  const isFem = state.gender === 'FEMININE';
  const isStout = raceProfile.torsoProfile === 'barrel';
  const isSlender = raceProfile.torsoProfile === 'slender';
  const legW = (isStout ? 1.14 : isSlender ? 0.90 : 1.0) * (isFem ? 0.90 : 1.02);
  const legLen = raceProfile.pelvisY; // 0.76 — tall sculpted heroic legs, soles flush at y = 0!
  const thighTopScale = isFem ? 1.12 : 1.04;
  const ankleScale = isFem ? 0.78 : 0.92;

  for (const [pivot, side] of [
    [rig.leftLegPivot, -1],
    [rig.rightLegPivot, 1],
  ]) {
    const legMesh = mergeGeometries(
      THREE,
      [
        // Sculpted upper thigh -> sleek knee taper
        {
          color: pal.trousers,
          geom: createLoftGeometry(
            THREE,
            [
              { y: -legLen + 0.36, rx: 0.056 * legW, rz: 0.058 * legW, oz: 0.004, square: isFem ? 0.08 : 0.24 },
              { y: -legLen + 0.54, rx: 0.072 * legW * thighTopScale, rz: 0.076 * legW * thighTopScale, ox: -side * 0.004, square: isFem ? 0.06 : 0.20 },
              { y: 0.01, rx: 0.078 * legW * thighTopScale, rz: 0.082 * legW * thighTopScale, ox: -side * 0.008, square: isFem ? 0.06 : 0.18 },
            ],
            6,
            { anglePhase: Math.PI / 6 },
          ),
        },
        // Stylish tall angled knee-high / mid-calf boot cuff!
        {
          color: pal.bootCuff,
          geom: createLoftGeometry(
            THREE,
            [
              { y: -legLen + 0.325, rx: 0.062 * legW, rz: 0.064 * legW, tiltX: 0.012, square: isFem ? 0.14 : 0.32 },
              { y: -legLen + 0.382, rx: 0.070 * legW, rz: 0.072 * legW, tiltX: 0.018, square: isFem ? 0.14 : 0.32 },
              { y: -legLen + 0.402, rx: 0.064 * legW, rz: 0.066 * legW, tiltX: 0.016, square: isFem ? 0.14 : 0.28 },
            ],
            6,
            { anglePhase: Math.PI / 6 },
          ),
        },
        // Sculpted tall boot shaft (calf curve -> slim ankle -> instep)
        {
          color: pal.boot,
          geom: createLoftGeometry(
            THREE,
            [
              { y: -legLen + 0.040, rx: 0.056 * legW * ankleScale, rz: 0.092 * legW, oz: 0.036, square: 0.36 },
              { y: -legLen + 0.118, rx: 0.048 * legW * ankleScale, rz: 0.062 * legW * ankleScale, oz: 0.006, square: 0.24 },
              { y: -legLen + 0.248, rx: 0.060 * legW, rz: 0.066 * legW, oz: -0.006, square: isFem ? 0.12 : 0.28 },
              { y: -legLen + 0.342, rx: 0.058 * legW, rz: 0.060 * legW, oz: 0.002, square: isFem ? 0.12 : 0.28 },
            ],
            6,
            { anglePhase: Math.PI / 6 },
          ),
        },
        // Sleek tapered boot toe cap
        {
          color: pal.boot,
          geom: transformed(
            createBeveledBlock(THREE, 0.096 * legW * ankleScale, 0.066, 0.094 * legW, {
              topScaleX: 0.78,
              topScaleZ: 0.68,
              bevel: 0.26,
            }),
            { pos: [0, -legLen + 0.068, 0.072 * legW] },
          ),
        },
        // Crisp dark sole resting flush at y = -legLen (world y = 0.0!)
        {
          color: pal.sole,
          geom: transformed(
            createBeveledBlock(THREE, 0.112 * legW * ankleScale, 0.036, 0.204 * legW, {
              topScaleX: 0.94,
              topScaleZ: 0.94,
              bevel: 0.18,
            }),
            { pos: [0, -legLen + 0.018, 0.044 * legW] },
          ),
        },
      ],
      { vertexColors: true },
    );
    pivot.add(builder.addMesh(legMesh, builder.getMaterial('vertexColored')));
  }
}

export function buildForearmsAndHands(builder) {
  const { THREE, rig, raceProfile, state, palette: pal } = builder;
  const isFem = state.gender === 'FEMININE';
  const isStrong = raceProfile.torsoProfile === 'barrel' || raceProfile.torsoProfile === 'heroic_v';
  const armScale = (isStrong ? 1.14 : raceProfile.torsoProfile === 'slender' ? 0.88 : 1.0) * (isFem ? 0.84 : 1.0);
  const eqOutfit = state.equipment?.outfit || null;
  const hasHandItem = Boolean(state.equipment?.hand);
  const bracerPalette = {
    outfit_vanguard_plate: 0x8d9cab,
    outfit_sentinel_armor: 0x9c7b3e,
    outfit_windrunner_garb: 0x4d3424,
    outfit_regal_regalia: 0xa62034,
  };
  const bracerColor = Object.hasOwn(bracerPalette, eqOutfit)
    ? bracerPalette[eqOutfit]
    : (raceProfile.id === 'ORC' || (!eqOutfit && state.appearance.baseOutfitStyleId === 'ranger') ? pal.leather : null);
  const isPlateGauntlet = eqOutfit === 'outfit_vanguard_plate' || eqOutfit === 'outfit_sentinel_armor';

  for (const [pivot, side] of [
    [rig.leftArmPivot, -1],
    [rig.rightArmPivot, 1],
  ]) {
    const isGripping = side === 1 && hasHandItem;
    const handColor = isPlateGauntlet ? bracerColor : pal.skin;
    const forearmEntries = [
      // Sleek tapered stylized forearm (elbow -> slim wrist)
      {
        color: pal.skin,
        geom: transformed(
          createLoftGeometry(
            THREE,
            [
              { y: -0.235, rx: 0.036 * armScale, rz: 0.038 * armScale, square: isFem ? 0.12 : 0.28 },
              { y: -0.105, rx: 0.046 * armScale, rz: 0.048 * armScale, square: isFem ? 0.12 : 0.28 },
              { y: 0.000, rx: 0.052 * armScale, rz: 0.054 * armScale, square: isFem ? 0.14 : 0.26 },
            ],
            6,
            { anglePhase: Math.PI / 6 },
          ),
          { rot: [-0.26, 0, 0], pos: [0, -0.225, 0] },
        ),
      },
      // Closed sculpted fist wrapping around handSocket [0, -0.496, 0.076] when holding a weapon, or relaxed hand
      {
        color: handColor,
        geom: transformed(
          createBeveledBlock(
            THREE,
            (isGripping ? 0.074 : 0.062) * armScale,
            (isGripping ? 0.088 : 0.102) * armScale,
            (isGripping ? 0.082 : 0.072) * armScale,
            { topScaleX: 0.90, bottomScaleX: isGripping ? 0.88 : 0.76, bevel: 0.28 },
          ),
          { rot: [isGripping ? -0.12 : -0.26, 0, -side * 0.08], pos: [0, -0.496, 0.076] },
        ),
      },
      {
        color: handColor,
        geom: transformed(
          createBeveledBlock(THREE, 0.030 * armScale, 0.048 * armScale, 0.036 * armScale, {
            topScaleX: 0.78,
            bevel: 0.24,
          }),
          isGripping
            ? { rot: [0.42, -0.25, 0.55], pos: [-0.026 * armScale, -0.484, 0.106] }
            : { rot: [0.30, 0, side * 0.42], pos: [-side * 0.032 * armScale, -0.484, 0.098] },
        ),
      },
    ];

    if (bracerColor !== null) {
      forearmEntries.push({
        color: bracerColor,
        geom: transformed(
          createLoftGeometry(
            THREE,
            [
              { y: -0.215, rx: 0.049 * armScale, rz: 0.051 * armScale, square: 0.34 },
              { y: -0.052, rx: 0.057 * armScale, rz: 0.059 * armScale, square: 0.34 },
            ],
            6,
            { anglePhase: Math.PI / 6, capBottom: false, capTop: false },
          ),
          { rot: [-0.26, 0, 0], pos: [0, -0.225, 0] },
        ),
      });
    }

    pivot.add(
      builder.addMesh(
        mergeGeometries(THREE, forearmEntries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  }
}

/**
 * Pure kinematic animation updater supporting IDLE, WALK, WAVE, and CELEBRATE modes
 * shared seamlessly between the Character Sheet 3D viewer and the living 3D Garden island!
 */
export function updateAvatarAnimation(rig, step, anim) {
  anim.elapsed += step;
  const t = anim.elapsed;
  const breath = Math.sin(t * 2.1);
  const sway = Math.sin(t * 1.1);
  const breeze = Math.sin(t * 2.8 + 0.6);
  const { restPose } = rig;

  let pelvisY = restPose.pelvisY + breath * 0.011;
  let torsoX = restPose.torsoX + breath * 0.016;
  let torsoZ = restPose.torsoZ + sway * 0.022;
  let headY = restPose.headY + Math.sin(t * 0.72) * 0.085;
  let headX = restPose.headX - breath * 0.018;
  let leftArmZ = restPose.leftArmZ - breath * 0.026;
  let rightArmZ = restPose.rightArmZ + breath * 0.026;
  let leftArmX = restPose.leftArmX + sway * 0.040;
  let rightArmX = restPose.rightArmX - sway * 0.040;
  let leftLegX = restPose.leftLegX;
  let rightLegX = restPose.rightLegX;
  let cloakLift = 0.06 + breeze * 0.045;

  if (anim.emote && anim.emoteTimer > 0) {
    anim.emoteTimer = Math.max(0, anim.emoteTimer - step);
    const et = anim.emoteDuration - anim.emoteTimer;
    const env = Math.sin(Math.min(1, et / Math.max(0.01, anim.emoteDuration)) * Math.PI);
    if (anim.emote === 'WAVE') {
      pelvisY = restPose.pelvisY + Math.abs(Math.sin(et * 6.5)) * 0.09 * env;
      leftArmZ = restPose.leftArmZ - (2.25 + Math.sin(et * 12.0) * 0.34) * env;
      leftArmX = restPose.leftArmX - 0.32 * env;
      headY = restPose.headY + Math.sin(et * 5.0) * 0.14 * env;
      torsoZ = restPose.torsoZ + 0.06 * env;
    } else if (anim.emote === 'CELEBRATE') {
      pelvisY = restPose.pelvisY + Math.abs(Math.sin(et * 7.8)) * 0.24 * env;
      leftArmZ = restPose.leftArmZ - (2.15 + Math.sin(et * 11.0) * 0.22) * env;
      rightArmZ = restPose.rightArmZ + (1.85 + Math.cos(et * 11.0) * 0.22) * env;
      leftArmX = restPose.leftArmX - 0.28 * env;
      rightArmX = restPose.rightArmX - 0.28 * env;
      torsoX = restPose.torsoX - 0.08 * env;
      cloakLift = 0.16 + Math.abs(Math.sin(et * 7.8)) * 0.14;
    }
    if (anim.emoteTimer <= 0) {
      anim.emote = null;
    }
  } else if (anim.mode === 'WALK') {
    anim.walkPhase += step * 6.8;
    const s = Math.sin(anim.walkPhase);
    pelvisY = restPose.pelvisY + Math.abs(s) * 0.052;
    torsoX = restPose.torsoX + 0.068;
    torsoZ = restPose.torsoZ + s * 0.045;
    leftLegX = restPose.leftLegX + s * 0.46;
    rightLegX = restPose.rightLegX - s * 0.46;
    leftArmX = restPose.leftArmX - s * 0.38;
    rightArmX = restPose.rightArmX + s * 0.26;
    headY = restPose.headY + Math.sin(anim.walkPhase * 0.5) * 0.06;
    cloakLift = 0.14 + Math.abs(s) * 0.09;
  }

  rig.pelvisPivot.position.y = pelvisY;
  rig.torsoPivot.rotation.x = torsoX;
  rig.torsoPivot.rotation.z = torsoZ;
  rig.headPivot.rotation.y = headY;
  rig.headPivot.rotation.x = headX;
  rig.leftArmPivot.rotation.z = leftArmZ;
  rig.rightArmPivot.rotation.z = rightArmZ;
  rig.leftArmPivot.rotation.x = leftArmX;
  rig.rightArmPivot.rotation.x = rightArmX;
  rig.leftLegPivot.rotation.x = leftLegX;
  rig.rightLegPivot.rotation.x = rightLegX;

  if (rig.scarfTailPivot) {
    rig.scarfTailPivot.rotation.x = cloakLift;
    rig.scarfTailPivot.rotation.z = sway * 0.04;
  }
  if (rig.auraPivot) {
    const baseY = Number.isFinite(rig.auraPivot.userData?.baseY) ? rig.auraPivot.userData.baseY : 0.34;
    if (rig.auraPivot.userData?.spinZ) {
      rig.auraPivot.rotation.z = t * 0.45;
    } else {
      rig.auraPivot.rotation.y = Math.sin(t * 1.4) * 0.16;
    }
    rig.auraPivot.position.y = baseY + Math.sin(t * 2.4) * 0.032;
  }
  if (rig.tailPivot) {
    rig.tailPivot.rotation.y = Math.sin(t * (anim.mode === 'WALK' ? 4.2 : 2.3)) * 0.20;
    rig.tailPivot.rotation.z = Math.sin(t * 1.6 + 0.5) * 0.06;
  }
  if (rig.earsPivot) {
    anim.earTwitchTimer -= step;
    if (anim.earTwitchTimer <= 0) {
      anim.earTwitchTimer = 3.2 + (Math.sin(t * 2.9) * 0.5 + 0.5) * 2.6;
    }
    rig.earsPivot.rotation.z = anim.earTwitchTimer > 3.0 ? Math.sin((anim.earTwitchTimer - 3.0) * 18) * 0.09 : 0;
  }

  anim.blinkTimer -= step;
  if (anim.blinkTimer <= 0) {
    anim.blinkActiveTime += step;
    const blinkDuration = 0.14;
    const phase = Math.min(anim.blinkActiveTime / blinkDuration, 1);
    const squint = 1 - Math.sin(phase * Math.PI) * 0.90;
    if (rig.eyesPivot) rig.eyesPivot.scale.y = Math.max(0.08, squint);
    if (anim.blinkActiveTime >= blinkDuration) {
      if (rig.eyesPivot) rig.eyesPivot.scale.y = 1;
      anim.blinkActiveTime = 0;
      anim.blinkTimer = 2.8 + (Math.sin(t * 3.7) * 0.5 + 0.5) * 2.4;
    }
  }
}

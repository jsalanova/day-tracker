import { disposeObjectTree } from './textures.js';
import { createChibiHeadGeometry, createLoftGeometry, mergeGeometries } from './avatar_geom.js';
import {
  buildForearmsAndHands,
  buildLegsAndBoots,
  createRigHierarchy,
  updateAvatarAnimation,
} from './avatar_body.js';
import { BASE_OUTFIT_BUILDERS } from './avatar_outfits.js';
import { EQUIPMENT_REGISTRY } from './avatar_equipment.js';
import {
  EAR_BUILDERS, FACE_BUILDERS, FACIAL_HAIR_BUILDERS,
  HEAD_FEATURE_BUILDERS, NOSE_BUILDERS, RACE_PROFILES, TAIL_BUILDERS,
} from './avatar_races.js';
import { HAIR_BUILDERS } from './avatar_hair.js';

const VALID_GENDERS = Object.freeze(Object.assign(Object.create(null), { MASCULINE: true, FEMININE: true }));

const DEFAULT_STATE = Object.freeze({
  schemaVersion: 1,
  race: 'HUMAN',
  gender: 'MASCULINE',
  level: 1,
  appearance: Object.freeze({
    skinToneId: 'warm_light',
    skinColor: '#F2C6A0',
    hairStyleId: 'apprentice_short',
    hairColorId: 'chestnut',
    hairColor: '#5C3A28',
    eyeColorId: 'chestnut_eye',
    eyeColor: '#6E4B32',
    facialHairId: 'none',
    baseOutfitStyleId: 'traveler',
    baseOutfitColorId: 'sage',
    baseOutfitColor: '#6A8F6B',
    accentColorId: 'ember',
    accentColor: '#D4713C',
  }),
  equipment: Object.freeze({ head: null, outfit: null, back: null, hand: null }),
});

const HEX_COLOR_RE = /^#[0-9a-fA-F]{6}$/;

function createEquipmentRegistry(overrides = null) {
  const slots = ['head', 'outfit', 'back', 'hand'];
  const reg = Object.create(null);
  for (const slot of slots) {
    const map = Object.create(null);
    const src = overrides && typeof overrides === 'object' && Object.hasOwn(overrides, slot)
      ? overrides[slot]
      : null;
    if (src && typeof src === 'object') {
      for (const key of Object.keys(src)) {
        map[key] = src[key];
      }
    }
    reg[slot] = Object.freeze(map);
  }
  return Object.freeze(reg);
}

const DEFAULT_EQUIPMENT_REGISTRY = createEquipmentRegistry(EQUIPMENT_REGISTRY);

function safeHex(value, fallback) {
  return typeof value === 'string' && HEX_COLOR_RE.test(value) ? value : fallback;
}

function resolveEquipmentSlotId(rawId, slotMap) {
  if (typeof rawId !== 'string' || rawId.length === 0) return null;
  return slotMap && Object.hasOwn(slotMap, rawId) ? rawId : null;
}

function normalizeState(raw, equipmentRegistry = DEFAULT_EQUIPMENT_REGISTRY) {
  const src = raw && typeof raw === 'object' ? raw : {};
  const app = src.appearance && typeof src.appearance === 'object' ? src.appearance : {};
  const eq = src.equipment && typeof src.equipment === 'object' ? src.equipment : {};
  const rawRace = typeof src.race === 'string' ? src.race : '';
  const race = Object.hasOwn(RACE_PROFILES, rawRace) ? rawRace : DEFAULT_STATE.race;
  const rawGender = typeof src.gender === 'string' ? src.gender : '';
  const gender = Object.hasOwn(VALID_GENDERS, rawGender) ? rawGender : DEFAULT_STATE.gender;
  const rawHairStyle = typeof app.hairStyleId === 'string' ? app.hairStyleId : '';
  const rawFacialHair = typeof app.facialHairId === 'string' ? app.facialHairId : '';
  const rawOutfitStyle = typeof app.baseOutfitStyleId === 'string' ? app.baseOutfitStyleId : '';
  const defaultRaceEye = RACE_PROFILES[race].eyeColor || DEFAULT_STATE.appearance.eyeColor;

  return {
    schemaVersion: 1,
    race,
    gender,
    level: Number.isFinite(src.level) ? Math.max(1, Math.min(99, Math.trunc(src.level))) : 1,
    appearance: {
      skinToneId: typeof app.skinToneId === 'string' ? app.skinToneId : DEFAULT_STATE.appearance.skinToneId,
      skinColor: safeHex(app.skinColor, DEFAULT_STATE.appearance.skinColor),
      hairStyleId: Object.hasOwn(HAIR_BUILDERS, rawHairStyle) ? rawHairStyle : DEFAULT_STATE.appearance.hairStyleId,
      hairColorId: typeof app.hairColorId === 'string' ? app.hairColorId : DEFAULT_STATE.appearance.hairColorId,
      hairColor: safeHex(app.hairColor, DEFAULT_STATE.appearance.hairColor),
      eyeColorId: typeof app.eyeColorId === 'string' ? app.eyeColorId : DEFAULT_STATE.appearance.eyeColorId,
      eyeColor: safeHex(app.eyeColor, defaultRaceEye),
      facialHairId: Object.hasOwn(FACIAL_HAIR_BUILDERS, rawFacialHair) ? rawFacialHair : DEFAULT_STATE.appearance.facialHairId,
      baseOutfitStyleId: Object.hasOwn(BASE_OUTFIT_BUILDERS, rawOutfitStyle) ? rawOutfitStyle : DEFAULT_STATE.appearance.baseOutfitStyleId,
      baseOutfitColorId: typeof app.baseOutfitColorId === 'string' ? app.baseOutfitColorId : DEFAULT_STATE.appearance.baseOutfitColorId,
      baseOutfitColor: safeHex(app.baseOutfitColor, DEFAULT_STATE.appearance.baseOutfitColor),
      accentColorId: typeof app.accentColorId === 'string' ? app.accentColorId : DEFAULT_STATE.appearance.accentColorId,
      accentColor: safeHex(app.accentColor, DEFAULT_STATE.appearance.accentColor),
    },
    equipment: {
      head: resolveEquipmentSlotId(eq.head, equipmentRegistry.head),
      outfit: resolveEquipmentSlotId(eq.outfit, equipmentRegistry.outfit),
      back: resolveEquipmentSlotId(eq.back, equipmentRegistry.back),
      hand: resolveEquipmentSlotId(eq.hand, equipmentRegistry.hand),
    },
  };
}

function visualSignature(normalized) {
  return JSON.stringify({
    race: normalized.race,
    gender: normalized.gender,
    appearance: normalized.appearance,
    equipment: normalized.equipment,
  });
}

// Builder + Composite orchestrator: flat-shaded faceted chibi indie RPG hero (< 25 draw calls, < 2500 tris)
class AvatarBuilder {
  constructor(THREE, state, equipmentRegistry) {
    this.THREE = THREE;
    this.state = state;
    this.equipmentRegistry = equipmentRegistry;
    this.raceProfile = RACE_PROFILES[state.race] || RACE_PROFILES.HUMAN;
    this.palette = this._createMaterialPalette();
    this.materialCache = new Map();
    this.ownedMaterials = new Set();
    this.ownedTextures = new Set();
    this.rig = createRigHierarchy(THREE, this.raceProfile, state.gender, this.ownedMaterials, this.ownedTextures);
  }

  _createMaterialPalette() {
    const { THREE } = this;
    const { appearance } = this.state;
    return {
      skin: new THREE.Color(appearance.skinColor),
      hair: new THREE.Color(appearance.hairColor),
      eye: new THREE.Color(appearance.eyeColor),
      tunic: new THREE.Color(appearance.baseOutfitColor),
      accent: new THREE.Color(appearance.accentColor),
      shirt: 0xf7f1e3,
      trousers: 0x4b5866,
      leather: 0x6b452d,
      brass: 0xe6be54,
      boot: 0x5c3b28,
      bootCuff: 0x80593e,
      sole: 0x35251d,
      ivory: 0xf9f3e2,
      furCream: 0xfdf5e6,
      horn: 0x322530,
      hornRing: 0x69515c,
    };
  }

  getMaterial(key) {
    if (!this.materialCache.has(key)) {
      let mat;
      if (key === 'vertexColored') {
        mat = new this.THREE.MeshStandardMaterial({
          color: 0xffffff,
          vertexColors: true,
          flatShading: true,
          roughness: 0.90,
          metalness: 0.02,
        });
      } else if (key === 'glowEye') {
        mat = new this.THREE.MeshStandardMaterial({
          color: this.palette.eye,
          emissive: this.palette.eye,
          emissiveIntensity: 0.38,
          flatShading: true,
          roughness: 0.45,
          metalness: 0.0,
        });
      } else if (key === 'brass') {
        mat = new this.THREE.MeshStandardMaterial({
          color: this.palette.brass,
          flatShading: true,
          roughness: 0.58,
          metalness: 0.16,
        });
      } else {
        const color = Object.hasOwn(this.palette, key) ? this.palette[key] : 0xffffff;
        mat = new this.THREE.MeshStandardMaterial({
          color,
          flatShading: true,
          roughness: 0.90,
          metalness: 0.02,
        });
      }
      this.materialCache.set(key, mat);
      this.ownedMaterials.add(mat);
    }
    return this.materialCache.get(key);
  }

  addMesh(geometry, material, { castShadow = true, receiveShadow = true } = {}) {
    const mesh = new this.THREE.Mesh(geometry, material);
    mesh.castShadow = castShadow;
    mesh.receiveShadow = receiveShadow;
    return mesh;
  }

  addBaseBody() {
    buildLegsAndBoots(this);
    buildForearmsAndHands(this);
    return this;
  }

  addHeadAndFace() {
    const { THREE, rig, raceProfile, state, palette: pal } = this;
    const headGeom = createChibiHeadGeometry(THREE, raceProfile.headProfile, state.gender);
    rig.headPivot.add(this.addMesh(headGeom, this.getMaterial('skin')));

    const noseBuilder = NOSE_BUILDERS[raceProfile.noseStyle] || NOSE_BUILDERS.standard;
    const earBuilder = EAR_BUILDERS[raceProfile.earStyle] || EAR_BUILDERS.round;

    const noseColor = raceProfile.id === 'DWARF'
      ? new THREE.Color(pal.skin).lerp(new THREE.Color(0xd97d6a), 0.22)
      : pal.skin;

    const skinDetailEntries = [
      {
        color: pal.skin,
        geom: createLoftGeometry(
          THREE,
          [
            { y: -0.040, rx: state.gender === 'FEMININE' ? 0.068 : 0.078, rz: 0.074 },
            { y: 0.072, rx: state.gender === 'FEMININE' ? 0.062 : 0.070, rz: 0.068 },
          ],
          6,
          { anglePhase: Math.PI / 6 },
        ),
      },
      { color: noseColor, geom: noseBuilder(THREE, raceProfile, state.gender) },
      ...earBuilder(THREE, rig).map((geom) => ({ color: pal.skin, geom })),
    ];

    rig.faceGroup.add(
      this.addMesh(
        mergeGeometries(THREE, skinDetailEntries, { vertexColors: true }),
        this.getMaterial('vertexColored'),
      ),
    );

    const faceBuilder = FACE_BUILDERS[raceProfile.faceStyle] || FACE_BUILDERS.human;
    faceBuilder(this);
    return this;
  }

  addOutfitAndEquipment() {
    const { equipment, appearance } = this.state;
    const outfitId = equipment.outfit;
    const outfitEntry = outfitId && Object.hasOwn(this.equipmentRegistry.outfit, outfitId)
      ? this.equipmentRegistry.outfit[outfitId]
      : null;

    if (typeof outfitEntry === 'function') {
      outfitEntry(this);
    } else if (outfitEntry && typeof outfitEntry.build === 'function') {
      outfitEntry.build(this);
    } else {
      const styleId = appearance.baseOutfitStyleId;
      const styleFn = Object.hasOwn(BASE_OUTFIT_BUILDERS, styleId)
        ? BASE_OUTFIT_BUILDERS[styleId]
        : BASE_OUTFIT_BUILDERS.traveler;
      styleFn(this);
    }

    const headId = equipment.head;
    const headEntry = headId && Object.hasOwn(this.equipmentRegistry.head, headId)
      ? this.equipmentRegistry.head[headId]
      : null;
    const hairPolicy = headEntry && typeof headEntry === 'object' && headEntry.hairPolicy
      ? headEntry.hairPolicy
      : 'full';
    if (headEntry && typeof headEntry === 'object' && headEntry.coversCrown) {
      this.rig.headCoversCrown = true;
    }

    if (hairPolicy !== 'hidden') {
      const hairId = appearance.hairStyleId;
      const hairFn = Object.hasOwn(HAIR_BUILDERS, hairId)
        ? HAIR_BUILDERS[hairId]
        : HAIR_BUILDERS.apprentice_short;
      if (typeof hairFn === 'function') hairFn(this, hairPolicy);
    }

    for (const slot of ['head', 'back', 'hand']) {
      const itemId = equipment[slot];
      const slotMap = this.equipmentRegistry[slot];
      const entry = itemId && slotMap && Object.hasOwn(slotMap, itemId) ? slotMap[itemId] : null;
      if (slot === 'hand' && entry && typeof entry === 'object' && entry.armPose) {
        this.rig.restPose.rightArmX += entry.armPose.dx || 0;
        this.rig.restPose.rightArmZ += entry.armPose.dz || 0;
        this.rig.rightArmPivot.rotation.set(this.rig.restPose.rightArmX, 0, this.rig.restPose.rightArmZ);
      }
      if (typeof entry === 'function') {
        entry(this);
      } else if (entry && typeof entry.build === 'function') {
        entry.build(this);
      }
    }
    return this;
  }

  addRacialAndFacialFeatures() {
    const { raceProfile } = this;
    if (raceProfile.headFeature && Object.hasOwn(HEAD_FEATURE_BUILDERS, raceProfile.headFeature)) {
      HEAD_FEATURE_BUILDERS[raceProfile.headFeature](this);
    }
    if (raceProfile.tailStyle && Object.hasOwn(TAIL_BUILDERS, raceProfile.tailStyle)) {
      TAIL_BUILDERS[raceProfile.tailStyle](this);
    }
    const facialId = this.state.appearance.facialHairId;
    const facialFn = Object.hasOwn(FACIAL_HAIR_BUILDERS, facialId)
      ? FACIAL_HAIR_BUILDERS[facialId]
      : FACIAL_HAIR_BUILDERS.none;
    if (typeof facialFn === 'function') facialFn(this);
    return this;
  }

  build() {
    return this.rig;
  }
}

export function createAvatarController(
  THREE,
  _unusedToonRamp,
  initialState = DEFAULT_STATE,
  { equipmentRegistry: customEquipment = null } = {},
) {
  const equipmentRegistry = customEquipment ? createEquipmentRegistry(customEquipment) : DEFAULT_EQUIPMENT_REGISTRY;
  const group = new THREE.Group();
  group.name = 'avatar_controller_root';

  let currentRig = null;
  let currentSignature = '';
  const animState = {
    mode: 'IDLE',
    emote: null,
    emoteTimer: 0,
    emoteDuration: 1.8,
    elapsed: 0,
    walkPhase: 0,
    blinkTimer: 2.6,
    blinkActiveTime: 0,
    earTwitchTimer: 3.4,
  };

  function clearCurrentRig() {
    if (!currentRig) return;
    group.remove(currentRig.root);
    disposeObjectTree(currentRig.root, currentRig.ownedMaterials);
    if (currentRig.ownedTextures) {
      for (const tex of currentRig.ownedTextures) {
        tex?.dispose?.();
      }
    }
    currentRig = null;
  }

  function applyState(rawState) {
    const normalized = normalizeState(rawState, equipmentRegistry);
    const signature = visualSignature(normalized);
    if (signature === currentSignature && currentRig) return false;

    clearCurrentRig();
    currentRig = new AvatarBuilder(THREE, normalized, equipmentRegistry)
      .addBaseBody()
      .addHeadAndFace()
      .addOutfitAndEquipment()
      .addRacialAndFacialFeatures()
      .build();

    group.add(currentRig.root);
    currentSignature = signature;
    return true;
  }

  function setMode(nextMode) {
    if (nextMode === 'IDLE' || nextMode === 'WALK') {
      animState.mode = nextMode;
    }
  }

  function triggerEmote(emoteName = 'WAVE') {
    const name = emoteName === 'CELEBRATE' ? 'CELEBRATE' : 'WAVE';
    animState.emote = name;
    animState.emoteDuration = name === 'CELEBRATE' ? 2.2 : 1.8;
    animState.emoteTimer = animState.emoteDuration;
  }

  function update(dt) {
    if (!currentRig) return;
    const numericDt = Number.isFinite(dt) ? dt : 0;
    const step = Math.min(Math.max(numericDt, 0), 0.1);
    updateAvatarAnimation(currentRig, step, animState);
  }

  function dispose() {
    clearCurrentRig();
    currentSignature = '';
  }

  applyState(initialState);

  return {
    group,
    get rig() {
      return currentRig;
    },
    applyState,
    setMode,
    triggerEmote,
    update,
    dispose,
  };
}

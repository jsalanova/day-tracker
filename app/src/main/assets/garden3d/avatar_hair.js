import {
  createLoftGeometry,
  createSculptedRibbonGeometry,
  createTubeGeometry,
  mergeGeometries,
  toFaceted,
  transformed,
} from './avatar_geom.js';

// ── 10 Chunky Faceted Low-Poly Hairstyles (For The King / Synty Style) ───────
// Null-prototype OCP registry compatible across 6 races x 2 genders + hairPolicy.

function createFacetedHairCap(
  THREE,
  { bottomY = 0.235, topY = 0.585, backOz = -0.048, frontClearance = 0, radiusScale = 1.0 } = {},
) {
  const s = radiusScale;
  return createLoftGeometry(
    THREE,
    [
      { y: bottomY, rx: 0.214 * s, rz: 0.208 * s, oz: backOz, square: 0.24 },
      { y: 0.345, rx: 0.266 * s, rz: 0.252 * s, oz: -0.032 - frontClearance, square: 0.28 },
      { y: 0.455, rx: 0.272 * s, rz: 0.256 * s, oz: -0.022 - frontClearance, square: 0.28 },
      { y: 0.542, rx: 0.210 * s, rz: 0.204 * s, oz: -0.016 - frontClearance * 0.6, square: 0.22 },
      { y: topY, rx: 0.092 * s, rz: 0.090 * s, oz: -0.014, square: 0.14 },
    ],
    8,
    { anglePhase: Math.PI / 8, faceted: true },
  );
}

export function getCapRadiusScale(raceProfile) {
  if (raceProfile.headProfile === 'broad' || raceProfile.headProfile === 'heavy_jaw') return 1.05;
  if (raceProfile.headProfile === 'slender') return 0.97;
  return 1.0;
}

function hairTones(THREE, baseColor) {
  const base = new THREE.Color(baseColor);
  const lift = base.clone().multiplyScalar(1.07);
  const shade = base.clone().multiplyScalar(0.90);
  return { base, lift, shade };
}

const rawHairBuilders = {
  apprentice_short(builder, hairPolicy = 'full') {
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift, shade } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          topY: isFramed ? 0.485 : 0.585,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
    ];

    if (hairPolicy !== 'compact') {
      const by = isFramed ? -0.024 : 0;
      entries.push(
        {
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [-0.070, 0.540 + by, 0.095 - clear, 0.092, 0.044],
            [-0.010, 0.456 + by, 0.236 - clear, 0.098, 0.048],
            [0.082, 0.394 + by, 0.252 - clear, 0.076, 0.036],
            [0.164, 0.340 + by, 0.214 - clear, 0.022, 0.014],
          ]),
        },
        {
          color: base,
          geom: createSculptedRibbonGeometry(THREE, [
            [-0.052, 0.534 + by, 0.110 - clear, 0.078, 0.040],
            [-0.146, 0.442 + by, 0.222 - clear, 0.078, 0.040],
            [-0.214, 0.332 + by, 0.156, 0.024, 0.014],
          ]),
        },
        {
          color: base,
          geom: createSculptedRibbonGeometry(THREE, [
            [0.040, 0.542 + by, 0.088 - clear, 0.074, 0.038],
            [0.152, 0.454 + by, 0.198 - clear, 0.072, 0.036],
            [0.222, 0.336 + by, 0.128, 0.022, 0.014],
          ]),
        },
      );

      for (const side of [-1, 1]) {
        entries.push({
          color: shade,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.212 * rs, 0.440 + by, 0.086, 0.056, 0.030],
            [side * 0.244 * rs, 0.340 + by, 0.080, 0.050, 0.026],
            [side * 0.214 * rs, 0.222 + by, 0.058, 0.018, 0.012],
          ]),
        });
      }

      if (!isFramed) {
        entries.push({
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [-0.030, 0.562, 0.012, 0.064, 0.036],
            [0.016, 0.618, -0.036, 0.054, 0.030],
            [0.104, 0.616, -0.104, 0.018, 0.012],
          ]),
        });
      }
      for (const side of [-1, 0, 1]) {
        entries.push({
          color: shade,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.128 * rs, 0.345, -0.222 * rs, 0.078, 0.038],
            [side * 0.138 * rs, 0.238, -0.238 * rs, 0.068, 0.032],
            [side * 0.118 * rs, 0.146, -0.214 * rs, 0.024, 0.014],
          ]),
        });
      }
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  swept_long(builder, hairPolicy = 'full') {
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift, shade } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.220,
          topY: isFramed ? 0.485 : 0.590,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
    ];

    if (hairPolicy !== 'compact') {
      const by = isFramed ? -0.026 : 0;
      for (const side of [-1, 1]) {
        entries.push({
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.020, 0.546 + by, 0.088 - clear, 0.086, 0.042],
            [side * 0.146 * rs, 0.456 + by, 0.204 - clear, 0.080, 0.040],
            [side * 0.226 * rs, 0.292 + by, 0.142, 0.060, 0.032],
            [side * 0.206 * rs, 0.090, 0.080, 0.024, 0.016],
          ]),
        });
      }

      entries.push({
        color: shade,
        geom: createLoftGeometry(
          THREE,
          [
            { y: -0.108, rx: 0.236 * rs, rz: 0.072, oz: -0.222 * rs, square: 0.42 },
            { y: 0.048, rx: 0.274 * rs, rz: 0.098, oz: -0.214 * rs, square: 0.36 },
            { y: 0.235, rx: 0.266 * rs, rz: 0.118, oz: -0.194 * rs, square: 0.32 },
            { y: isFramed ? 0.360 : 0.440, rx: 0.218 * rs, rz: 0.106, oz: -0.150 * rs, square: 0.26 },
          ],
          8,
          { anglePhase: Math.PI / 8 },
        ),
      });
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  bob_cut(builder, hairPolicy = 'full') {
    // Crisp chin-length layered faceted bob framing the cheeks cleanly!
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift, shade } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.210,
          topY: isFramed ? 0.485 : 0.588,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
    ];

    if (hairPolicy !== 'compact') {
      // Swept asymmetric side bangs across brow
      entries.push(
        {
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [-0.082, 0.544, 0.096 - clear, 0.096, 0.042],
            [0.020, 0.464, 0.228 - clear, 0.094, 0.042],
            [0.140, 0.398, 0.216 - clear, 0.064, 0.030],
            [0.216 * rs, 0.270, 0.152, 0.028, 0.016],
          ]),
        },
        {
          color: base,
          geom: createSculptedRibbonGeometry(THREE, [
            [-0.072, 0.534, 0.104 - clear, 0.078, 0.038],
            [-0.172 * rs, 0.436, 0.194 - clear, 0.074, 0.036],
            [-0.224 * rs, 0.264, 0.144, 0.056, 0.028],
            [-0.194 * rs, 0.112, 0.106, 0.026, 0.016],
          ]),
        },
      );
      // Right cheek bob lock + cohesive blunt chin-length back bob shell
      entries.push(
        {
          color: base,
          geom: createSculptedRibbonGeometry(THREE, [
            [0.160 * rs, 0.452, 0.140, 0.066, 0.034],
            [0.232 * rs, 0.272, 0.124, 0.058, 0.030],
            [0.196 * rs, 0.114, 0.096, 0.026, 0.016],
          ]),
        },
        {
          color: shade,
          geom: createLoftGeometry(
            THREE,
            [
              { y: 0.088, rx: 0.244 * rs, rz: 0.128, oz: -0.152 * rs, square: 0.34 },
              { y: 0.215, rx: 0.284 * rs, rz: 0.154, oz: -0.154 * rs, square: 0.30 },
              { y: 0.388, rx: 0.252 * rs, rz: 0.136, oz: -0.132 * rs, square: 0.26 },
            ],
            8,
            { anglePhase: Math.PI / 8 },
          ),
        },
      );
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  twin_braids(builder, hairPolicy = 'full') {
    // Charming symmetrical twin faceted braids draping over both shoulders with accent ties & brass rings!
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.224,
          topY: isFramed ? 0.485 : 0.588,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
    ];

    if (hairPolicy !== 'compact') {
      // Soft center-parted bangs
      for (const side of [-1, 1]) {
        entries.push({
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.016, 0.546, 0.098 - clear, 0.082, 0.038],
            [side * 0.124 * rs, 0.456, 0.216 - clear, 0.074, 0.036],
            [side * 0.204 * rs, 0.342, 0.168, 0.026, 0.014],
          ]),
        });
        // Twin chunky shoulder braids curving forward into front silhouette!
        entries.push(
          {
            color: base,
            geom: createTubeGeometry(
              THREE,
              [
                [side * 0.194 * rs, 0.320, -0.096, 0.068],
                [side * 0.246 * rs, 0.196, -0.022, 0.064],
                [side * 0.242 * rs, 0.056, 0.066, 0.058],
                [side * 0.218 * rs, -0.084, 0.124, 0.048],
              ],
              4,
              { capStart: true, capTip: false },
            ),
          },
          {
            color: pal.accent,
            geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.052, 0.052, 0.034, 6)), {
              rot: [0.30, 0, -side * 0.14],
              pos: [side * 0.214 * rs, -0.096, 0.130],
            }),
          },
          {
            color: lift,
            geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.052, 0.105, 5)), {
              rot: [Math.PI + 0.28, 0, -side * 0.12],
              pos: [side * 0.206 * rs, -0.158, 0.148],
            }),
          },
        );
      }
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  high_ponytail(builder, hairPolicy = 'full') {
    // Voluminous sweeping high ponytail with accent ribbon band & soft swept bangs!
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift, shade } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.246,
          topY: isFramed ? 0.485 : 0.584,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
      {
        color: lift,
        geom: createSculptedRibbonGeometry(THREE, [
          [-0.066, isFramed ? 0.514 : 0.544, 0.106 - clear, 0.088, 0.040],
          [0.018, isFramed ? 0.440 : 0.464, 0.228 - clear, 0.086, 0.040],
          [0.144, isFramed ? 0.356 : 0.376, 0.194 - clear, 0.026, 0.014],
        ]),
      },
    ];

    if (hairPolicy !== 'compact') {
      for (const side of [-1, 1]) {
        entries.push({
          color: shade,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.206 * rs, 0.436, 0.094, 0.048, 0.024],
            [side * 0.228 * rs, 0.304, 0.098, 0.040, 0.020],
            [side * 0.198 * rs, 0.186, 0.084, 0.016, 0.010],
          ]),
        });
      }
      const py = isFramed ? -0.22 : 0;
      entries.push(
        {
          color: pal.accent,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.082, 0.088, 0.050, 6)), {
            rot: [-0.46, 0, 0],
            pos: [0, 0.574 + py, -(isFramed ? 0.200 : 0.144) * rs],
          }),
        },
        {
          color: base,
          geom: createTubeGeometry(
            THREE,
            [
              [0.0, 0.580 + py, -(isFramed ? 0.210 : 0.158) * rs, 0.074],
              [0.0, 0.540 + py, -0.285 * rs, 0.098],
              [0.0, 0.370 + py, -0.326 * rs, 0.104],
              [0.0, 0.150 + py, -0.300 * rs, 0.082],
              [0.0, -0.045 + py * 0.4, -0.248 * rs, 0.024],
            ],
            5,
            { capStart: false, capTip: true },
          ),
        },
      );
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  double_buns(builder, hairPolicy = 'full') {
    // Adorable twin high faceted buns with accent ribbons & clean clearance for horns/fox ears!
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.236,
          topY: isFramed ? 0.485 : 0.582,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
    ];

    if (hairPolicy !== 'compact') {
      for (const side of [-1, 1]) {
        // Parted front framing bangs
        entries.push({
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.018, isFramed ? 0.518 : 0.546, 0.098 - clear, 0.080, 0.038],
            [side * 0.128 * rs, isFramed ? 0.432 : 0.456, 0.214 - clear, 0.072, 0.036],
            [side * 0.208 * rs, isFramed ? 0.318 : 0.336, 0.158, 0.024, 0.014],
          ]),
        });
        if (!isFramed) {
          // Twin faceted buns perched behind crown-sides (suppressed under hats/hoods/helms)
          entries.push(
            {
              color: pal.accent,
              geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.082, 0.088, 0.036, 6)), {
                rot: [-0.30, 0, -side * 0.68],
                pos: [side * 0.214 * rs, 0.468, -0.142],
              }),
            },
            {
              color: lift,
              geom: transformed(toFaceted(THREE, new THREE.IcosahedronGeometry(0.110, 0)), {
                scale: [1.0, 0.96, 0.98],
                pos: [side * 0.260 * rs, 0.494, -0.168],
              }),
            },
          );
        }
      }
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  warrior_topknot(builder, hairPolicy = 'full') {
    const { THREE, rig, palette: pal, raceProfile } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift, shade } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.285,
          topY: isFramed ? 0.485 : 0.576,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
      {
        color: lift,
        geom: createSculptedRibbonGeometry(THREE, [
          [-0.064, isFramed ? 0.514 : 0.542, 0.120 - clear, 0.078, 0.036],
          [0.000, isFramed ? 0.462 : 0.486, 0.224 - clear, 0.084, 0.038],
          [0.096, isFramed ? 0.412 : 0.434, 0.204 - clear, 0.026, 0.014],
        ]),
      },
    ];

    for (const side of [-1, 1]) {
      entries.push({
        color: shade,
        geom: createSculptedRibbonGeometry(THREE, [
          [side * 0.214 * rs, 0.450, 0.086, 0.048, 0.026],
          [side * 0.244 * rs, 0.360, 0.060, 0.042, 0.022],
          [side * 0.218 * rs, 0.268, 0.020, 0.016, 0.010],
        ]),
      });
    }

    if (hairPolicy === 'full') {
      entries.push(
        {
          color: pal.leather,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.084, 0.092, 0.052, 6)), {
            rot: [-0.36, 0, 0],
            pos: [0, 0.580, -0.104],
          }),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.094, 0.094, 0.020, 6)), {
            rot: [-0.36, 0, 0],
            pos: [0, 0.586, -0.108],
          }),
        },
        {
          color: lift,
          geom: transformed(toFaceted(THREE, new THREE.IcosahedronGeometry(0.112, 0)), {
            scale: [0.96, 1.00, 1.06],
            pos: [0, 0.648, -0.142],
          }),
        },
        {
          color: base,
          geom: createTubeGeometry(
            THREE,
            [
              [0.0, 0.630, -0.156, 0.074],
              [0.0, 0.514, -0.278, 0.086],
              [0.0, 0.304, -0.306, 0.066],
              [0.0, 0.112, -0.268, 0.018],
            ],
            5,
          ),
        },
      );
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  braided_crest(builder, hairPolicy = 'full') {
    const { THREE, rig, palette: pal, raceProfile } = builder;
    const clear = raceProfile.hasHorns ? 0.022 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.240,
          topY: isFramed ? 0.485 : 0.584,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
      {
        color: lift,
        geom: createSculptedRibbonGeometry(THREE, [
          [-0.074, isFramed ? 0.514 : 0.544, 0.104 - clear, 0.088, 0.042],
          [0.056, isFramed ? 0.430 : 0.452, 0.238 - clear, 0.084, 0.040],
          [0.184, isFramed ? 0.312 : 0.330, 0.186, 0.022, 0.014],
        ]),
      },
    ];

    if (hairPolicy !== 'compact') {
      entries.push(
        {
          color: base,
          geom: createTubeGeometry(
            THREE,
            [
              [0.012, 0.382, -0.194 * rs, 0.082, 0.060],
              [0.046, 0.248, -0.228 * rs, 0.076, 0.054],
              [0.070, 0.104, -0.236 * rs, 0.068, 0.048],
              [0.076, -0.036, -0.228 * rs, 0.058, 0.042],
              [0.072, -0.142, -0.214 * rs, 0.046, 0.036],
            ],
            5,
            { capStart: true, capTip: false },
          ),
        },
        {
          color: pal.brass,
          geom: transformed(toFaceted(THREE, new THREE.CylinderGeometry(0.050, 0.050, 0.040, 6)), {
            pos: [0.072, -0.154, -0.212 * rs],
          }),
        },
        {
          color: lift,
          geom: transformed(toFaceted(THREE, new THREE.ConeGeometry(0.054, 0.124, 5)), {
            rot: [Math.PI, 0, 0],
            pos: [0.072, -0.230, -0.208 * rs],
          }),
        },
      );
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  short_crop(builder, hairPolicy = 'full') {
    const { THREE, rig, raceProfile, palette: pal } = builder;
    const clear = raceProfile.hasHorns ? 0.024 : 0;
    const rs = getCapRadiusScale(raceProfile);
    const { base, lift, shade } = hairTones(THREE, pal.hair);

    const isFramed = hairPolicy === 'framed';
    const entries = [
      {
        color: base,
        geom: createFacetedHairCap(THREE, {
          bottomY: 0.285,
          topY: isFramed ? 0.485 : 0.576,
          backOz: -0.036,
          frontClearance: clear,
          radiusScale: rs,
        }),
      },
    ];

    if (hairPolicy !== 'compact') {
      entries.push(
        {
          color: lift,
          geom: createSculptedRibbonGeometry(THREE, [
            [-0.034, 0.540, 0.118 - clear, 0.068, 0.034],
            [-0.004, 0.486, 0.214 - clear, 0.064, 0.030],
            [0.052, 0.442, 0.212 - clear, 0.020, 0.012],
          ]),
        },
        {
          color: base,
          geom: createSculptedRibbonGeometry(THREE, [
            [0.026, 0.542, 0.106 - clear, 0.058, 0.030],
            [0.088, 0.486, 0.194 - clear, 0.052, 0.026],
            [0.140, 0.436, 0.168 - clear, 0.018, 0.010],
          ]),
        },
      );
      for (const side of [-1, 1]) {
        entries.push({
          color: shade,
          geom: createSculptedRibbonGeometry(THREE, [
            [side * 0.212 * rs, 0.448, 0.082, 0.044, 0.024],
            [side * 0.238 * rs, 0.362, 0.064, 0.038, 0.020],
            [side * 0.212 * rs, 0.284, 0.038, 0.014, 0.009],
          ]),
        });
      }
    }

    rig.hairGroup.add(
      builder.addMesh(
        mergeGeometries(THREE, entries, { vertexColors: true }),
        builder.getMaterial('vertexColored'),
      ),
    );
  },

  none() {
    // Clean bald silhouette — zero hair geometry
  },
};

export const HAIR_BUILDERS = Object.freeze(Object.assign(Object.create(null), rawHairBuilders));

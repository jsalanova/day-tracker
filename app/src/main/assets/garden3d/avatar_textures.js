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

function finalizeAvatarTexture(canvas, { wrap = THREE.ClampToEdgeWrapping } = {}) {
  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = wrap;
  tex.wrapT = wrap;
  tex.anisotropy = 4;
  tex.needsUpdate = true;
  return tex;
}

function colorHex(threeColor) {
  return `#${threeColor.getHexString()}`;
}

function deriveIrisPalette(eyeColorHex) {
  const base = new THREE.Color(eyeColorHex || '#4E6B4A');
  const darkTop = base.clone().multiplyScalar(0.32);
  const brightLower = base.clone().lerp(new THREE.Color(0xfff4cf), 0.36);
  const rimGlow = base.clone().lerp(new THREE.Color(0xffffff), 0.58);
  return {
    top: colorHex(darkTop),
    mid: colorHex(base),
    lower: colorHex(brightLower),
    glow: colorHex(rimGlow),
  };
}

function deriveSkinShade(skinColorHex, factor) {
  const c = new THREE.Color(skinColorHex || '#F2C6A0');
  if (factor < 1) {
    c.multiplyScalar(factor);
  } else {
    c.lerp(new THREE.Color(0xfff6e8), factor - 1);
  }
  return colorHex(c);
}

/**
 * Hand-Painted Studio Ghibli / Fantasy RPG Avatar Face Texture (1024x512).
 * Front center (+Z) maps to u = 0.5 (x = 512); UV seam lies at back of head (u = 0/1).
 * Differentiates eye geometry, iris palette, brows, expression, and markings per species.
 */
export function createAvatarFaceTexture({
  skinColor = '#F2C6A0',
  hairColor = '#5C3A28',
  eyeColor = '#4E6B4A',
  faceStyle = 'human',
  blink = false,
} = {}) {
  const w = 1024;
  const h = 512;
  const c = makeCanvas(w, h);
  const ctx = c.getContext('2d');

  // 1. Base skin fill + subtle painterly facial shading
  ctx.fillStyle = skinColor;
  ctx.fillRect(0, 0, w, h);

  const glow = ctx.createRadialGradient(512, 240, 28, 512, 274, 240);
  glow.addColorStop(0, 'rgba(255, 248, 236, 0.24)');
  glow.addColorStop(0.62, 'rgba(255, 240, 224, 0.04)');
  glow.addColorStop(1, 'rgba(92, 54, 44, 0.14)');
  ctx.fillStyle = glow;
  ctx.fillRect(240, 30, 544, 460);

  // Subtle cheekbone & nose bridge sculpting tailored to species
  const cheekShade = deriveSkinShade(skinColor, 0.80);
  if (faceStyle === 'orc' || faceStyle === 'dwarf' || faceStyle === 'tiefling') {
    ctx.fillStyle = cheekShade;
    ctx.globalAlpha = faceStyle === 'orc' ? 0.28 : 0.18;
    for (const side of [-1, 1]) {
      ctx.beginPath();
      ctx.ellipse(512 + side * 124, 342, 42, 24, side * 0.28, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1.0;
  }

  // 2. Species-specific blush or painterly markings (avoid baby-doll pink on Orc/Tiefling)
  if (faceStyle === 'human' || faceStyle === 'dwarf') {
    const blushColor = faceStyle === 'dwarf' ? 'rgba(216, 118, 92, ' : 'rgba(235, 132, 120, ';
    for (const side of [-1, 1]) {
      const bx = 512 + side * 106;
      const by = 336;
      const blush = ctx.createRadialGradient(bx, by, 5, bx, by, 42);
      blush.addColorStop(0, `${blushColor}${faceStyle === 'dwarf' ? '0.46)' : '0.34)'}`);
      blush.addColorStop(0.58, `${blushColor}0.12)`);
      blush.addColorStop(1, `${blushColor}0)`);
      ctx.fillStyle = blush;
      ctx.beginPath();
      ctx.ellipse(bx, by, 42, 22, 0, 0, Math.PI * 2);
      ctx.fill();
    }
  } else if (faceStyle === 'elf') {
    // Soft luminous pearlescent cheek glow + subtle elven gold temple accent
    for (const side of [-1, 1]) {
      const bx = 512 + side * 106;
      const by = 330;
      const shimmer = ctx.createRadialGradient(bx, by, 4, bx, by, 34);
      shimmer.addColorStop(0, 'rgba(246, 198, 190, 0.24)');
      shimmer.addColorStop(1, 'rgba(246, 198, 190, 0)');
      ctx.fillStyle = shimmer;
      ctx.beginPath();
      ctx.ellipse(bx, by, 34, 18, 0, 0, Math.PI * 2);
      ctx.fill();
    }
  } else if (faceStyle === 'kitsune') {
    // Iconic traditional Kitsune vermilion/crimson brush strokes near outer eye corners
    ctx.strokeStyle = 'rgba(214, 72, 54, 0.85)';
    ctx.lineCap = 'round';
    for (const side of [-1, 1]) {
      ctx.lineWidth = 6.5;
      ctx.beginPath();
      ctx.moveTo(512 + side * 98, 294);
      ctx.quadraticCurveTo(512 + side * 116, 286, 512 + side * 130, 274);
      ctx.stroke();

      ctx.lineWidth = 4.2;
      ctx.beginPath();
      ctx.moveTo(512 + side * 96, 314);
      ctx.quadraticCurveTo(512 + side * 114, 318, 512 + side * 126, 312);
      ctx.stroke();
    }
  } else if (faceStyle === 'orc') {
    // Heroic brow crease + subtle pale battle scar over left cheek/brow
    ctx.strokeStyle = 'rgba(40, 56, 36, 0.45)';
    ctx.lineWidth = 4.5;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(500, 232);
    ctx.lineTo(505, 248);
    ctx.moveTo(524, 232);
    ctx.lineTo(519, 248);
    ctx.stroke();

    ctx.strokeStyle = 'rgba(232, 238, 214, 0.52)';
    ctx.lineWidth = 4.0;
    ctx.beginPath();
    ctx.moveTo(582, 206);
    ctx.lineTo(568, 244);
    ctx.stroke();
  } else if (faceStyle === 'tiefling') {
    // Delicate arcane gold/amber filigree marks near outer temples
    ctx.strokeStyle = 'rgba(246, 202, 108, 0.72)';
    ctx.lineWidth = 3.6;
    ctx.lineCap = 'round';
    for (const side of [-1, 1]) {
      const tx = 512 + side * 122;
      ctx.beginPath();
      ctx.moveTo(tx, 250);
      ctx.lineTo(tx + side * 10, 266);
      ctx.lineTo(tx, 282);
      ctx.stroke();
    }
  }

  // 3. Expressive eyebrows tailored to each species
  const browColor = faceStyle === 'orc' || faceStyle === 'tiefling'
    ? deriveSkinShade(hairColor, 0.75)
    : hairColor;
  ctx.strokeStyle = browColor;
  ctx.lineCap = 'round';

  for (const side of [-1, 1]) {
    const ex = 512 + side * 66;
    ctx.beginPath();
    if (faceStyle === 'dwarf') {
      // Thick expressive bushy dwarven brows lifted slightly so warm eyes shine clearly
      ctx.lineWidth = 13.5;
      ctx.moveTo(ex - side * 34, 214);
      ctx.quadraticCurveTo(ex, 194, ex + side * 36, 208);
    } else if (faceStyle === 'orc') {
      // Fierce determined angled warrior brows
      ctx.lineWidth = 13.0;
      ctx.moveTo(ex - side * 34, 234);
      ctx.quadraticCurveTo(ex - side * 4, 214, ex + side * 34, 204);
    } else if (faceStyle === 'elf') {
      // Long graceful arched elven brows
      ctx.lineWidth = 6.2;
      ctx.moveTo(ex - side * 30, 218);
      ctx.quadraticCurveTo(ex + side * 4, 198, ex + side * 38, 214);
    } else if (faceStyle === 'kitsune') {
      // Sleek upturned expressive fox-spirit brows
      ctx.lineWidth = 7.2;
      ctx.moveTo(ex - side * 30, 224);
      ctx.quadraticCurveTo(ex, 208, ex + side * 34, 204);
    } else if (faceStyle === 'tiefling') {
      // Charismatic arched angular brows
      ctx.lineWidth = 8.0;
      ctx.moveTo(ex - side * 30, 222);
      ctx.quadraticCurveTo(ex + side * 2, 198, ex + side * 36, 210);
    } else {
      // Classic friendly Studio Ghibli brows
      ctx.lineWidth = 8.5;
      ctx.moveTo(ex - side * 30, 220);
      ctx.quadraticCurveTo(ex, 204, ex + side * 32, 218);
    }
    ctx.stroke();
  }

  // 4. Expressive Studio Ghibli / Fantasy RPG eyes (~30% larger & species-distinct!)
  const eyeY = 278;
  const irisPal = deriveIrisPalette(eyeColor);
  const eyeProfile = {
    human: { rx: 32, ry: 35, tilt: 0.0, sclera: '#fdf9f1', irisRx: 24, irisRy: 28, pupilRx: 12, pupilRy: 15, slit: false, wing: 0 },
    elf: { rx: 36, ry: 31, tilt: -0.14, sclera: '#fdfaf4', irisRx: 24, irisRy: 25, pupilRx: 11, pupilRy: 13, slit: false, wing: 12 },
    dwarf: { rx: 32, ry: 32, tilt: 0.03, sclera: '#fcf7ec', irisRx: 23, irisRy: 25, pupilRx: 11.5, pupilRy: 13.5, slit: false, wing: 0 },
    orc: { rx: 33, ry: 27, tilt: -0.12, sclera: '#f4eed9', irisRx: 21, irisRy: 22, pupilRx: 10, pupilRy: 11.5, slit: false, wing: 6 },
    kitsune: { rx: 36, ry: 31, tilt: -0.20, sclera: '#fdf9f2', irisRx: 24, irisRy: 26, pupilRx: 10, pupilRy: 15, slit: true, wing: 16 },
    tiefling: { rx: 35, ry: 32, tilt: -0.15, sclera: '#fbecc2', irisRx: 25, irisRy: 26, pupilRx: 8.0, pupilRy: 16.5, slit: true, wing: 13 },
  }[faceStyle] || { rx: 32, ry: 35, tilt: 0.0, sclera: '#fdf9f1', irisRx: 24, irisRy: 28, pupilRx: 12, pupilRy: 15, slit: false, wing: 0 };

  for (const side of [-1, 1]) {
    const ex = 512 + side * 66;
    if (blink) {
      ctx.strokeStyle = '#2d1f18';
      ctx.lineWidth = 8.5;
      ctx.lineCap = 'round';
      ctx.beginPath();
      ctx.moveTo(ex - eyeProfile.rx, eyeY + 4);
      ctx.quadraticCurveTo(ex, eyeY + 20, ex + eyeProfile.rx, eyeY + 2);
      ctx.stroke();
      continue;
    }

    ctx.save();
    ctx.translate(ex, eyeY);
    ctx.rotate(side * eyeProfile.tilt);

    // Sclera (or glowing dark sclera for Tiefling fantasy contrast)
    ctx.fillStyle = eyeProfile.sclera;
    ctx.beginPath();
    ctx.ellipse(0, 0, eyeProfile.rx, eyeProfile.ry, 0, 0, Math.PI * 2);
    ctx.fill();

    // Clip iris cleanly inside eye opening
    ctx.save();
    ctx.beginPath();
    ctx.ellipse(0, 0, eyeProfile.rx - 1, eyeProfile.ry - 1, 0, 0, Math.PI * 2);
    ctx.clip();

    // Rich sunlit iris gradient derived dynamically from eyeColor
    const irisGrad = ctx.createLinearGradient(0, -eyeProfile.irisRy, 0, eyeProfile.irisRy);
    irisGrad.addColorStop(0.0, irisPal.top);
    irisGrad.addColorStop(0.36, irisPal.mid);
    irisGrad.addColorStop(0.78, irisPal.lower);
    irisGrad.addColorStop(1.0, irisPal.glow);
    ctx.fillStyle = irisGrad;
    ctx.beginPath();
    ctx.ellipse(-side * 2, 2, eyeProfile.irisRx, eyeProfile.irisRy, 0, 0, Math.PI * 2);
    ctx.fill();

    // Subtle glowing lower crescent inside iris
    ctx.strokeStyle = irisPal.glow;
    ctx.lineWidth = 4.0;
    ctx.beginPath();
    ctx.arc(-side * 2, 6, eyeProfile.irisRx * 0.62, 0.25 * Math.PI, 0.75 * Math.PI);
    ctx.stroke();

    // Deep pupil (vertical slit for Kitsune/Tiefling, rich oval for others)
    ctx.fillStyle = faceStyle === 'tiefling' ? '#1e1018' : '#211814';
    ctx.beginPath();
    if (eyeProfile.slit) {
      ctx.ellipse(-side * 2, 1, eyeProfile.pupilRx, eyeProfile.pupilRy, 0, 0, Math.PI * 2);
    } else {
      ctx.ellipse(-side * 2, 1, eyeProfile.pupilRx, eyeProfile.pupilRy, 0, 0, Math.PI * 2);
    }
    ctx.fill();

    // Top eyelid shadow band
    ctx.fillStyle = 'rgba(34, 22, 18, 0.28)';
    ctx.fillRect(-eyeProfile.rx - 4, -eyeProfile.ry - 2, (eyeProfile.rx + 4) * 2, eyeProfile.ry * 0.56);

    // Crisp Studio Ghibli specular catchlights
    ctx.fillStyle = '#ffffff';
    ctx.beginPath();
    ctx.ellipse(-9, -10, 7.6, 8.4, -0.25, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.arc(9, 10, 4.0, 0, Math.PI * 2);
    ctx.fill();

    ctx.restore();

    // Expressive dark upper eyelash arch + outer wing for Elf / Kitsune / Tiefling
    ctx.strokeStyle = '#241813';
    ctx.lineWidth = faceStyle === 'kitsune' ? 9.5 : 8.5;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(-eyeProfile.rx - 2, -1);
    ctx.quadraticCurveTo(0, -eyeProfile.ry - 8, eyeProfile.rx + 2, -3);
    ctx.stroke();

    if (eyeProfile.wing > 0) {
      ctx.lineWidth = 6.0;
      ctx.beginPath();
      ctx.moveTo(side * (eyeProfile.rx - 2), -4);
      ctx.lineTo(side * (eyeProfile.rx + eyeProfile.wing), -12);
      ctx.stroke();
    }

    ctx.strokeStyle = 'rgba(54, 34, 26, 0.48)';
    ctx.lineWidth = 3.0;
    ctx.beginPath();
    ctx.moveTo(-eyeProfile.rx * 0.68, eyeProfile.ry - 3);
    ctx.quadraticCurveTo(0, eyeProfile.ry + 3, eyeProfile.rx * 0.68, eyeProfile.ry - 3);
    ctx.stroke();

    ctx.restore();
  }

  // 5. Nose underside shadow accent
  ctx.fillStyle = 'rgba(116, 66, 48, 0.28)';
  ctx.beginPath();
  const noseW = faceStyle === 'dwarf' || faceStyle === 'orc' ? 14 : 9;
  ctx.ellipse(512, 336, noseW, 5.5, 0, 0, Math.PI * 2);
  ctx.fill();

  // 6. Species-specific mouth / expression
  ctx.strokeStyle = faceStyle === 'orc' ? '#3d4f34' : faceStyle === 'tiefling' ? '#58202c' : '#733d30';
  ctx.lineWidth = faceStyle === 'orc' ? 6.2 : 5.4;
  ctx.lineCap = 'round';
  ctx.beginPath();
  if (faceStyle === 'orc') {
    // Confident strong warrior smirk aligned cleanly with ascending tusks
    ctx.moveTo(476, 376);
    ctx.quadraticCurveTo(512, 368, 548, 374);
  } else if (faceStyle === 'kitsune') {
    // Playful subtle fox-spirit curve
    ctx.moveTo(486, 370);
    ctx.quadraticCurveTo(500, 384, 512, 375);
    ctx.quadraticCurveTo(524, 384, 538, 370);
  } else if (faceStyle === 'elf') {
    // Calm serene elven smile
    ctx.moveTo(490, 374);
    ctx.quadraticCurveTo(512, 384, 534, 374);
  } else if (faceStyle === 'tiefling') {
    // Confident slight asymmetric smirk
    ctx.moveTo(488, 376);
    ctx.quadraticCurveTo(514, 384, 538, 369);
  } else {
    // Warm cheerful Studio Ghibli smile
    ctx.moveTo(486, 372);
    ctx.quadraticCurveTo(512, 390, 538, 372);
  }
  ctx.stroke();

  if (faceStyle !== 'orc') {
    ctx.strokeStyle = 'rgba(255, 240, 228, 0.34)';
    ctx.lineWidth = 3.0;
    ctx.beginPath();
    ctx.moveTo(502, 389);
    ctx.quadraticCurveTo(512, 393, 522, 389);
    ctx.stroke();
  }

  return finalizeAvatarTexture(c, { wrap: THREE.ClampToEdgeWrapping });
}

// ── Hand-Painted Watercolor Woven Linen Fabric Texture for Apprentice Tunic ────
export function createAvatarFabricTexture(baseHex = '#6A8F6B') {
  const size = 256;
  const c = makeCanvas(size, size);
  const ctx = c.getContext('2d');
  const rand = mulberry32(419);

  ctx.fillStyle = baseHex;
  ctx.fillRect(0, 0, size, size);

  // Soft sunlit shoulder-to-hem watercolor gradient with deeper fold contrast
  const grad = ctx.createLinearGradient(0, 0, 0, size);
  grad.addColorStop(0.0, 'rgba(255, 250, 232, 0.22)');
  grad.addColorStop(0.45, 'rgba(255, 250, 232, 0.02)');
  grad.addColorStop(0.82, 'rgba(24, 34, 32, 0.16)');
  grad.addColorStop(1.0, 'rgba(18, 28, 28, 0.30)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, size, size);

  // Subtle hand-woven linen crosshatch threads
  for (let i = 0; i < 640; i++) {
    const x = rand() * size;
    const y = rand() * size;
    ctx.fillStyle = rand() > 0.5 ? 'rgba(255, 252, 240, 0.09)' : 'rgba(24, 36, 28, 0.09)';
    if (rand() > 0.5) ctx.fillRect(x, y, 8 + rand() * 10, 1.4);
    else ctx.fillRect(x, y, 1.4, 8 + rand() * 10);
  }

  // Artisanal stitched border near tunic hem
  ctx.fillStyle = 'rgba(246, 236, 210, 0.52)';
  for (let x = 4; x < size; x += 12) {
    ctx.fillRect(x, size - 20, 6, 2.8);
  }
  ctx.fillStyle = 'rgba(34, 44, 38, 0.32)';
  ctx.fillRect(0, size - 10, size, 10);

  return finalizeAvatarTexture(c, { wrap: THREE.RepeatWrapping });
}

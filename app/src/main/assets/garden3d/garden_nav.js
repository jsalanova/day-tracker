// Pure, deterministic multi-agent navigation, obstacle avoidance & social coordination
// for the 3D Japanese Sanctuary Garden (Hero 3D <-> Kitsune Fox <-> Plants <-> Pond).
// Zero DOM / Three.js dependencies so it is 100% unit-testable in Node ESM.

export const POND_CX = 0.0;
export const POND_CZ = -0.35;
export const POND_RX = 2.68;
export const POND_RZ = 1.78;
export const ISLAND_RADIUS = 6.35;

export const MIN_POND_NORM = 1.22;
export const MAX_WALK_RADIUS = ISLAND_RADIUS - 1.25; // 5.10
export const MIN_WALK_Z = 1.15; // Keeps agents in the wide, connected sunlit front promenade
export const AGENT_RADIUS = 0.30;
export const MIN_AGENT_SEP = 1.05;
export const PASS_AVOID_RADIUS = 1.65;
export const SOCIAL_MIN_DIST = 1.02;
export const SOCIAL_MAX_DIST = 1.68;
export const SOCIAL_COOLDOWN_SEC = 22.0;

export function pondDistNorm(x, z) {
  const dx = (x - POND_CX) / POND_RX;
  const dz = (z - POND_CZ) / POND_RZ;
  return Math.sqrt(dx * dx + dz * dz);
}

// Exact static obstacle colliders matching garden3d.js scene geometry
export const STATIC_OBSTACLES = Object.freeze([
  // Trees & bamboo groves
  { id: 'sakura', x: -3.75, z: -2.35, r: 0.85 },
  { id: 'oak', x: 2.35, z: -3.45, r: 0.75 },
  { id: 'bamboo_e', x: 4.05, z: -2.15, r: 1.05 },
  { id: 'bamboo_w', x: -4.65, z: 0.25, r: 0.95 },
  // Bushes
  { id: 'bush_w', x: -3.08, z: 0.42, r: 0.74 },
  { id: 'bush_n', x: 0.55, z: -2.18, r: 0.68 },
  { id: 'bush_e', x: 3.42, z: -0.35, r: 0.78 },
  { id: 'bush_nw', x: -2.95, z: -1.85, r: 0.68 },
  // Lantern, cairn & waterfall
  { id: 'lantern', x: 2.96, z: -1.15, r: 0.58 },
  { id: 'cairn', x: 3.55, z: 0.55, r: 0.58 },
  { id: 'waterfall', x: 1.42, z: -1.78, r: 1.00 },
  // Pond rim rocks
  { id: 'rock1', x: -2.65, z: -0.58, r: 0.75 },
  { id: 'rock2', x: -2.18, z: -0.15, r: 0.45 },
  { id: 'rock3', x: -2.28, z: 0.88, r: 0.64 },
  { id: 'rock4', x: -1.72, z: 1.15, r: 0.44 },
  { id: 'rock5', x: -2.42, z: -1.52, r: 0.75 },
  { id: 'rock6', x: 2.68, z: -0.88, r: 0.78 },
  { id: 'rock7', x: 2.25, z: -0.45, r: 0.48 },
  { id: 'rock8', x: 2.42, z: 0.74, r: 0.66 },
  { id: 'rock9', x: 1.95, z: 1.12, r: 0.44 },
  { id: 'rock10', x: 1.88, z: -1.85, r: 0.68 },
  { id: 'rock11', x: -0.95, z: 1.44, r: 0.58 },
  { id: 'rock12', x: 0.95, z: 1.42, r: 0.56 },
  { id: 'rock13', x: 2.85, z: 0.08, r: 0.64 },
]);

// Verified 2-lane sunlit front promenade graph (inner stepping-stone lane + outer lawn lane)
export const PROMENADE_NODES = Object.freeze([
  // Inner lane (0..6): right along the pond shore & stepping stones
  { id: 'W_glade', x: -3.45, z: 1.75, lane: 'inner' },
  { id: 'SW_step', x: -1.75, z: 2.52, lane: 'inner' },
  { id: 'S_left', x: -0.95, z: 2.66, lane: 'inner' },
  { id: 'S_center', x: 0.00, z: 2.68, lane: 'inner' },
  { id: 'S_right', x: 1.05, z: 2.52, lane: 'inner' },
  { id: 'SE_step', x: 2.05, z: 2.15, lane: 'inner' },
  { id: 'E_glade', x: 3.12, z: 1.62, lane: 'inner' },
  // Outer lane (7..11): spacious sunlit lawn curving around/between planters
  { id: 'SW_lawn', x: -2.42, z: 3.25, lane: 'outer' },
  { id: 'S_lawn_L', x: -1.20, z: 3.38, lane: 'outer' },
  { id: 'S_lawn_C', x: 0.00, z: 3.34, lane: 'outer' },
  { id: 'S_lawn_R', x: 1.20, z: 3.38, lane: 'outer' },
  { id: 'SE_lawn', x: 2.42, z: 3.20, lane: 'outer' },
]);

export const PROMENADE_ADJ = Object.freeze([
  /* 0 W_glade  */ [1, 7],
  /* 1 SW_step  */ [0, 2, 7, 8],
  /* 2 S_left   */ [1, 3, 7, 8, 9],
  /* 3 S_center */ [2, 4, 8, 9, 10],
  /* 4 S_right  */ [3, 5, 9, 10, 11],
  /* 5 SE_step  */ [4, 6, 10, 11],
  /* 6 E_glade  */ [5, 11],
  /* 7 SW_lawn  */ [0, 1, 2, 8],
  /* 8 S_lawn_L */ [1, 2, 3, 7, 9],
  /* 9 S_lawn_C */ [2, 3, 4, 8, 10],
  /* 10 S_lawn_R*/ [3, 4, 5, 9, 11],
  /* 11 SE_lawn */ [4, 5, 6, 10],
]);

export function isPointClear(x, z, dynamicObstacles = [], radius = AGENT_RADIUS, otherPos = null, minOtherSep = 0) {
  if (z < MIN_WALK_Z) return false;
  if (Math.hypot(x, z) > MAX_WALK_RADIUS) return false;
  if (pondDistNorm(x, z) < MIN_POND_NORM) return false;
  for (let i = 0; i < STATIC_OBSTACLES.length; i++) {
    const o = STATIC_OBSTACLES[i];
    if (Math.hypot(x - o.x, z - o.z) < o.r + radius) return false;
  }
  for (let i = 0; i < dynamicObstacles.length; i++) {
    const o = dynamicObstacles[i];
    if (Math.hypot(x - o.x, z - o.z) < o.r + radius) return false;
  }
  if (otherPos && minOtherSep > 0) {
    if (Math.hypot(x - otherPos.x, z - otherPos.z) < minOtherSep) return false;
  }
  return true;
}

/**
 * Resolves pond, outer island rim, static obstacles, and dynamic obstacles (planters/gift/fountain)
 * iteratively with smooth tangential projection.
 */
export function resolveIslandCollision(x, z, dynamicObstacles = [], radius = AGENT_RADIUS) {
  let tx = Math.max(-4.55, Math.min(4.55, x));
  let tz = Math.max(MIN_WALK_Z, Math.min(4.45, z));

  for (let iter = 0; iter < 5; iter++) {
    // 1. Keep strictly outside pond ellipse
    const pd = pondDistNorm(tx, tz);
    if (pd < MIN_POND_NORM) {
      const a = pd > 0.001 ? Math.atan2((tz - POND_CZ) / POND_RZ, (tx - POND_CX) / POND_RX) : Math.PI * 0.5;
      tx = POND_CX + Math.cos(a) * POND_RX * (MIN_POND_NORM + 0.02);
      tz = Math.max(MIN_WALK_Z, POND_CZ + Math.sin(a) * POND_RZ * (MIN_POND_NORM + 0.02));
    }

    // 2. Push smoothly out of static obstacles
    for (let i = 0; i < STATIC_OBSTACLES.length; i++) {
      const o = STATIC_OBSTACLES[i];
      const dx = tx - o.x;
      const dz = tz - o.z;
      const d = Math.hypot(dx, dz);
      const minD = o.r + radius;
      if (d < minD) {
        if (d > 0.001) {
          const push = (minD - d) + 0.015;
          tx += (dx / d) * push;
          tz += (dz / d) * push;
        } else {
          tz += minD + 0.02;
        }
      }
    }

    // 3. Push smoothly out of dynamic obstacles (habit planters, gift, bamboo fountain)
    for (let i = 0; i < dynamicObstacles.length; i++) {
      const o = dynamicObstacles[i];
      const dx = tx - o.x;
      const dz = tz - o.z;
      const d = Math.hypot(dx, dz);
      const minD = o.r + radius;
      if (d < minD) {
        if (d > 0.001) {
          const push = (minD - d) + 0.015;
          tx += (dx / d) * push;
          tz += (dz / d) * push;
        } else {
          tz -= minD + 0.02;
        }
      }
    }

    // 4. Keep inside front sunlit promenade bounds & island rim
    if (tz < MIN_WALK_Z) tz = MIN_WALK_Z;
    const r = Math.hypot(tx, tz);
    if (r > MAX_WALK_RADIUS) {
      const sc = MAX_WALK_RADIUS / r;
      tx *= sc;
      tz *= sc;
    }
  }

  return { x: tx, z: tz };
}

/**
 * Finds the nearest guaranteed-clear point to (x, z) outside pond/obstacles/planters
 * and at least minOtherSep away from otherPos.
 */
export function findSafeSpotNear(
  x,
  z,
  { dynamicObstacles = [], otherPos = null, minOtherSep = 1.30, radius = AGENT_RADIUS } = {}
) {
  const direct = resolveIslandCollision(x, z, dynamicObstacles, radius);
  if (isPointClear(direct.x, direct.z, dynamicObstacles, radius, otherPos, minOtherSep)) {
    return direct;
  }

  // Search concentric rings around desired spot
  const ringRadii = [0.45, 0.85, 1.25, 1.75, 2.25];
  let best = null;
  let bestScore = Infinity;

  for (let ri = 0; ri < ringRadii.length; ri++) {
    const rad = ringRadii[ri];
    const samples = 16;
    for (let s = 0; s < samples; s++) {
      const a = (s / samples) * Math.PI * 2;
      const cx = direct.x + Math.cos(a) * rad;
      const cz = direct.z + Math.sin(a) * rad;
      if (isPointClear(cx, cz, dynamicObstacles, radius, otherPos, minOtherSep)) {
        const score = Math.hypot(cx - x, cz - z);
        if (score < bestScore) {
          bestScore = score;
          best = { x: cx, z: cz };
        }
      }
    }
    if (best) return best;
  }

  // Guaranteed fallback: pick closest clear promenade node
  for (let i = 0; i < PROMENADE_NODES.length; i++) {
    const n = PROMENADE_NODES[i];
    if (isPointClear(n.x, n.z, dynamicObstacles, radius, otherPos, minOtherSep)) {
      const score = Math.hypot(n.x - x, n.z - z);
      if (score < bestScore) {
        bestScore = score;
        best = { x: n.x, z: n.z };
      }
    }
  }
  return best || { x: 0.0, z: 2.68 };
}

export function nearestPromenadeNode(x, z, dynamicObstacles = []) {
  let bestIdx = 3; // S_center
  let bestD = Infinity;
  for (let i = 0; i < PROMENADE_NODES.length; i++) {
    const n = PROMENADE_NODES[i];
    const blockedPenalty = isPointClear(n.x, n.z, dynamicObstacles) ? 0 : 100;
    const d = Math.hypot(n.x - x, n.z - z) + blockedPenalty;
    if (d < bestD) {
      bestD = d;
      bestIdx = i;
    }
  }
  return bestIdx;
}

/**
 * Shortest BFS path across the 2-lane promenade graph, avoiding blocked nodes and
 * preferring the lane not occupied by the other character.
 */
export function planPromenadePath(startIdx, goalIdx, dynamicObstacles = [], otherPos = null) {
  if (startIdx === goalIdx) {
    const n = PROMENADE_NODES[goalIdx];
    return [findSafeSpotNear(n.x, n.z, { dynamicObstacles, otherPos, minOtherSep: 1.25 })];
  }

  function bfs(avoidOtherRadius) {
    const queue = [startIdx];
    const parent = new Map([[startIdx, -1]]);
    while (queue.length > 0) {
      const cur = queue.shift();
      if (cur === goalIdx) {
        const path = [];
        let node = goalIdx;
        while (node !== -1 && node !== startIdx) {
          const p = PROMENADE_NODES[node];
          path.push({ x: p.x, z: p.z, nodeIdx: node });
          node = parent.get(node);
        }
        path.reverse();
        return path;
      }
      const neighbors = PROMENADE_ADJ[cur] || [];
      for (let i = 0; i < neighbors.length; i++) {
        const nxt = neighbors[i];
        if (parent.has(nxt)) continue;
        const np = PROMENADE_NODES[nxt];
        if (!isPointClear(np.x, np.z, dynamicObstacles)) continue;
        if (nxt !== goalIdx && otherPos && avoidOtherRadius > 0) {
          if (Math.hypot(np.x - otherPos.x, np.z - otherPos.z) < avoidOtherRadius) continue;
        }
        parent.set(nxt, cur);
        queue.push(nxt);
      }
    }
    return null;
  }

  const clearPath = bfs(1.30) || bfs(0);
  if (clearPath && clearPath.length > 0) {
    const last = clearPath[clearPath.length - 1];
    const safeLast = findSafeSpotNear(last.x, last.z, { dynamicObstacles, otherPos, minOtherSep: 1.28 });
    clearPath[clearPath.length - 1] = { x: safeLast.x, z: safeLast.z, nodeIdx: last.nodeIdx };
    return clearPath;
  }
  const g = PROMENADE_NODES[goalIdx];
  return [findSafeSpotNear(g.x, g.z, { dynamicObstacles, otherPos, minOtherSep: 1.28 })];
}

/**
 * Plans an obstacle-free path from any arbitrary position to any target point (e.g. ground tap,
 * watered plant, or koi pond rim), routing via the promenade graph when far so agents never
 * cut through planters, rocks, or the pond.
 */
export function planPathToPoint(
  fromPos,
  targetX,
  targetZ,
  { dynamicObstacles = [], otherPos = null, minOtherSep = 1.30 } = {}
) {
  const safeGoal = findSafeSpotNear(targetX, targetZ, { dynamicObstacles, otherPos, minOtherSep });
  const directDist = Math.hypot(safeGoal.x - fromPos.x, safeGoal.z - fromPos.z);
  if (directDist <= 1.85) {
    const midX = (fromPos.x + safeGoal.x) * 0.5;
    const midZ = (fromPos.z + safeGoal.z) * 0.5;
    if (isPointClear(midX, midZ, dynamicObstacles, AGENT_RADIUS * 0.85)) {
      return [{ x: safeGoal.x, z: safeGoal.z, nodeIdx: nearestPromenadeNode(safeGoal.x, safeGoal.z, dynamicObstacles) }];
    }
  }
  const startIdx = nearestPromenadeNode(fromPos.x, fromPos.z, dynamicObstacles);
  const goalIdx = nearestPromenadeNode(safeGoal.x, safeGoal.z, dynamicObstacles);
  const path = planPromenadePath(startIdx, goalIdx, dynamicObstacles, otherPos);
  const last = path[path.length - 1];
  if (!last || Math.hypot(last.x - safeGoal.x, last.z - safeGoal.z) > 0.35) {
    path.push({ x: safeGoal.x, z: safeGoal.z, nodeIdx: goalIdx });
  } else {
    path[path.length - 1] = { x: safeGoal.x, z: safeGoal.z, nodeIdx: goalIdx };
  }
  return path;
}

/**
 * Picks a scenic, non-overlapping destination node on the promenade.
 * When divergeFromPos is provided (e.g., right after a Hero<->Fox greeting),
 * prefers nodes moving AWAY from the other character.
 */
export function pickScenicNode(
  selfPos,
  otherPos,
  currentIdx,
  { dynamicObstacles = [], reservedNodeIdx = -1, divergeFromPos = null, rng = Math.random } = {}
) {
  const candidates = [];
  for (let i = 0; i < PROMENADE_NODES.length; i++) {
    if (i === currentIdx || i === reservedNodeIdx) continue;
    const n = PROMENADE_NODES[i];
    if (!isPointClear(n.x, n.z, dynamicObstacles)) continue;
    const distSelf = Math.hypot(n.x - selfPos.x, n.z - selfPos.z);
    if (distSelf < 0.95) continue;
    const distOther = otherPos ? Math.hypot(n.x - otherPos.x, n.z - otherPos.z) : 99;
    if (distOther < 1.55) continue;

    let weight = 1.0;
    if (divergeFromPos) {
      const awayX = selfPos.x - divergeFromPos.x;
      const awayZ = selfPos.z - divergeFromPos.z;
      const toNodeX = n.x - selfPos.x;
      const toNodeZ = n.z - selfPos.z;
      const dot = awayX * toNodeX + awayZ * toNodeZ;
      if (dot > 0) weight += 2.8;
    }
    // Slight preference for mid-range strolls (1.5..4.5u) for smooth scenic pacing
    if (distSelf >= 1.4 && distSelf <= 4.8) weight += 1.2;
    candidates.push({ idx: i, weight });
  }

  if (candidates.length === 0) {
    // Fallback: farthest clear node from otherPos
    let bestIdx = (currentIdx + 1) % PROMENADE_NODES.length;
    let bestD = -1;
    for (let i = 0; i < PROMENADE_NODES.length; i++) {
      if (i === currentIdx) continue;
      const n = PROMENADE_NODES[i];
      if (!isPointClear(n.x, n.z, dynamicObstacles)) continue;
      const d = otherPos ? Math.hypot(n.x - otherPos.x, n.z - otherPos.z) : 1;
      if (d > bestD) {
        bestD = d;
        bestIdx = i;
      }
    }
    return bestIdx;
  }

  // Pick among top weighted candidates with randomness so paths feel alive & varied
  candidates.sort((a, b) => b.weight - a.weight);
  const poolSize = Math.min(candidates.length, divergeFromPos ? 3 : 5);
  const pick = Math.floor(rng() * poolSize);
  return candidates[pick].idx;
}

/**
 * Checks whether Hero and Fox should pause for a brief friendly face-to-face greeting.
 */
export function shouldTriggerSocialGreeting({
  heroVisible,
  foxVisible,
  heroPos,
  foxPos,
  heroMode,
  foxMode,
  socialCooldown,
}) {
  if (!heroVisible || !foxVisible || socialCooldown > 0) return false;
  const heroEligible = heroMode === 'WALK' || heroMode === 'IDLE';
  const foxEligible = foxMode === 'WALK' || foxMode === 'IDLE';
  if (!heroEligible || !foxEligible) return false;
  if (heroMode !== 'WALK' && foxMode !== 'WALK') return false;
  const dist = Math.hypot(heroPos.x - foxPos.x, heroPos.z - foxPos.z);
  return dist >= SOCIAL_MIN_DIST && dist <= SOCIAL_MAX_DIST;
}

/**
 * Advances a walking agent along its waypoint queue with:
 *  - Asymmetric right-hand tangential passing around the other agent (deadlock-free!)
 *  - Full pond + static + dynamic obstacle collision resolution
 *  - Progress watchdog guaranteeing no infinite stall/loop
 *  - Velocity-gated yaw (no spinning in place)
 */
export function stepAgentMotion(
  agent,
  dt,
  { speed, dynamicObstacles = [], otherPos = null, arriveRadius = 0.20 }
) {
  if (!agent.path || agent.path.length === 0) {
    return { x: agent.x, z: agent.z, arrived: true, stalled: false, desiredYaw: null, movedDist: 0 };
  }

  const wp = agent.path[0];
  const dx = wp.x - agent.x;
  const dz = wp.z - agent.z;
  const dist = Math.hypot(dx, dz);

  // Check if final waypoint is currently occupied by the other agent
  const isFinal = agent.path.length === 1;
  const otherDist = otherPos ? Math.hypot(agent.x - otherPos.x, agent.z - otherPos.z) : 99;
  const wpOtherDist = otherPos ? Math.hypot(wp.x - otherPos.x, wp.z - otherPos.z) : 99;

  if (dist <= arriveRadius || (isFinal && otherDist < 1.38 && wpOtherDist < 1.25)) {
    agent.path.shift();
    if (agent.path.length === 0) {
      return { x: agent.x, z: agent.z, arrived: true, stalled: false, desiredYaw: null, movedDist: 0 };
    }
    return { x: agent.x, z: agent.z, arrived: false, stalled: false, desiredYaw: null, movedDist: 0 };
  }

  let vx = dx / dist;
  let vz = dz / dist;

  // Asymmetric right-hand tangential passing around the other agent (never head-on deadlock!)
  if (otherPos && otherDist < PASS_AVOID_RADIUS && otherDist > 0.001) {
    const rx = (agent.x - otherPos.x) / otherDist;
    const rz = (agent.z - otherPos.z) / otherDist;
    // Right-hand tangent: Agent A & Agent B steer to opposite sides and pass cleanly!
    const tx = -rz;
    const tz = rx;
    const strength = (PASS_AVOID_RADIUS - otherDist) / PASS_AVOID_RADIUS;
    vx += (rx * 0.95 + tx * 0.90) * strength * 1.45;
    vz += (rz * 0.95 + tz * 0.90) * strength * 1.45;
    const vLen = Math.hypot(vx, vz) || 1;
    vx /= vLen;
    vz /= vLen;
  }

  const step = Math.min(dist, speed * dt);
  let next = resolveIslandCollision(agent.x + vx * step, agent.z + vz * step, dynamicObstacles);

  // Hard personal-space floor so agents never clip inside each other
  if (otherPos) {
    const ndx = next.x - otherPos.x;
    const ndz = next.z - otherPos.z;
    const nd = Math.hypot(ndx, ndz);
    if (nd < MIN_AGENT_SEP) {
      const rx = nd > 0.001 ? ndx / nd : 1;
      const rz = nd > 0.001 ? ndz / nd : 0;
      const push = (MIN_AGENT_SEP - nd) * 0.65;
      next = resolveIslandCollision(next.x + rx * push, next.z + rz * push, dynamicObstacles);
    }
  }

  const actualDx = next.x - agent.x;
  const actualDz = next.z - agent.z;
  const movedDist = Math.hypot(actualDx, actualDz);
  const actualSpeed = dt > 0.0001 ? movedDist / dt : 0;

  agent.x = next.x;
  agent.z = next.z;

  // Watchdog: guarantee zero infinite walking loops
  agent.walkElapsed = (agent.walkElapsed || 0) + dt;
  agent.stallTimer = (agent.stallTimer || 0) + dt;
  if (agent.anchorX == null || agent.anchorZ == null) {
    agent.anchorX = agent.x;
    agent.anchorZ = agent.z;
  }
  let stalled = false;
  if (agent.walkElapsed > 7.5) {
    stalled = true;
  } else if (agent.stallTimer >= 0.65) {
    const progress = Math.hypot(agent.x - agent.anchorX, agent.z - agent.anchorZ);
    if (progress < 0.14) {
      stalled = true;
    } else {
      agent.anchorX = agent.x;
      agent.anchorZ = agent.z;
      agent.stallTimer = 0;
    }
  }

  if (stalled) {
    agent.path = [];
    return { x: agent.x, z: agent.z, arrived: false, stalled: true, desiredYaw: null, movedDist };
  }

  const desiredYaw = actualSpeed > 0.12 ? Math.atan2(actualDx, actualDz) : null;
  return { x: agent.x, z: agent.z, arrived: false, stalled: false, desiredYaw, movedDist };
}

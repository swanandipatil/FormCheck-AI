# FormCheck AI — AI & Pose Estimation Context

## Library: MediaPipe Pose

MediaPipe Pose is Google's open-source ML pipeline for human pose estimation. The model outputs 33 landmarks (keypoints) at roughly 30 FPS using BlazePose, which runs entirely in-browser via WebAssembly and WebGL.

**No server. No API key. No data leaves the device.**

---

## Keypoint index reference (33 landmarks)

```
 0: nose               11: left_shoulder     23: left_hip
 1: left_eye_inner     12: right_shoulder    24: right_hip
 2: left_eye           13: left_elbow        25: left_knee
 3: left_eye_outer     14: right_elbow       26: right_knee
 4: right_eye_inner    15: left_wrist        27: left_ankle
 5: right_eye          16: right_wrist       28: right_ankle
 6: right_eye_outer    17: left_pinky        29: left_heel
 7: left_ear           18: right_pinky       30: right_heel
 8: right_ear          19: left_index        31: left_foot_index
 9: mouth_left         20: right_index       32: right_foot_index
10: mouth_right        21: left_thumb
                       22: right_thumb
```

**For squat analysis, we primarily use: 11/12 (shoulders), 23/24 (hips), 25/26 (knees), 27/28 (ankles), 31/32 (foot index)**

Each landmark: `{ x: 0–1, y: 0–1, z: depth, visibility: 0–1 }`

---

## Core math: joint angle calculation

Given three keypoints A (above joint), B (joint center), C (below joint):

```js
// src/lib/angleUtils.js

/**
 * Returns the angle at point B formed by the A–B–C vectors, in degrees.
 * Range: 0–180
 */
export function getAngle(A, B, C) {
  const AB = { x: A.x - B.x, y: A.y - B.y };
  const CB = { x: C.x - B.x, y: C.y - B.y };

  const dot = AB.x * CB.x + AB.y * CB.y;
  const magAB = Math.sqrt(AB.x ** 2 + AB.y ** 2);
  const magCB = Math.sqrt(CB.x ** 2 + CB.y ** 2);

  const cosTheta = Math.max(-1, Math.min(1, dot / (magAB * magCB)));
  return Math.acos(cosTheta) * (180 / Math.PI);
}

/**
 * Midpoint between two keypoints (used to get spine midline)
 */
export function getMidpoint(A, B) {
  return { x: (A.x + B.x) / 2, y: (A.y + B.y) / 2 };
}

/**
 * Euclidean distance in normalized space
 */
export function getDistance(A, B) {
  return Math.sqrt((A.x - B.x) ** 2 + (A.y - B.y) ** 2);
}
```

---

## Squat form rules engine

```js
// src/lib/squatAnalyzer.js

const THRESHOLDS = {
  // Knee angle at bottom of squat: 70–100° is ideal
  kneeAngleGood:     [70, 100],
  kneeAngleBorder:   [55, 115],

  // Hip angle at bottom: 70–120° (torso relative to thigh)
  hipAngleGood:      [70, 120],
  hipAngleBorder:    [55, 135],

  // Back inclination: angle of spine vs vertical (degrees from true vertical)
  backLeanGood:      [0, 40],   // up to 40° forward lean is acceptable
  backLeanBorder:    [0, 55],

  // Knee forward travel: knee x should not exceed toe x by more than threshold
  kneeToeRatioLimit: 0.06,      // in normalized x coordinates

  // Squat depth: hip y should be >= knee y (parallel or below)
  depthParallelThreshold: 0.02, // hip y within 2% of knee y = "parallel"
};

/**
 * Main analysis function called every frame.
 * Returns a FormState object consumed by the UI.
 */
export function analyzeSquat(landmarks, phase) {
  // Guard: skip if confidence is low
  const needed = [11, 12, 23, 24, 25, 26, 27, 28];
  if (needed.some(i => landmarks[i].visibility < 0.5)) {
    return { valid: false };
  }

  // Average left+right for frontal view
  const shoulder = getMidpoint(landmarks[11], landmarks[12]);
  const hip      = getMidpoint(landmarks[23], landmarks[24]);
  const lKnee    = landmarks[25], rKnee = landmarks[26];
  const lAnkle   = landmarks[27], rAnkle = landmarks[28];

  // Key angles
  const leftKneeAngle  = getAngle(landmarks[23], lKnee, lAnkle);
  const rightKneeAngle = getAngle(landmarks[24], rKnee, rAnkle);
  const avgKneeAngle   = (leftKneeAngle + rightKneeAngle) / 2;

  const leftHipAngle  = getAngle(landmarks[11], landmarks[23], lKnee);
  const rightHipAngle = getAngle(landmarks[12], landmarks[24], rKnee);
  const avgHipAngle   = (leftHipAngle + rightHipAngle) / 2;

  // Back lean: angle of shoulder→hip vector from vertical
  const spineVec = { x: hip.x - shoulder.x, y: hip.y - shoulder.y };
  const backLean = Math.abs(Math.atan2(spineVec.x, spineVec.y) * (180 / Math.PI));

  // Knee-over-toe check (normalized x coords)
  const lKneeToe = lKnee.x - landmarks[31].x;
  const rKneeToe = rKnee.x - landmarks[32].x;
  const kneeToeViolation = Math.max(Math.abs(lKneeToe), Math.abs(rKneeToe));

  // Depth: is hip below or at knee level?
  const hipDepth = hip.y - ((lKnee.y + rKnee.y) / 2); // positive = hip is lower
  const atParallel = hipDepth >= -THRESHOLDS.depthParallelThreshold;

  // Score each checkpoint (0–1)
  const kneeScore = scoreAngle(avgKneeAngle, THRESHOLDS.kneeAngleGood, THRESHOLDS.kneeAngleBorder);
  const hipScore  = scoreAngle(avgHipAngle,  THRESHOLDS.hipAngleGood,  THRESHOLDS.hipAngleBorder);
  const backScore = scoreLean(backLean, THRESHOLDS.backLeanGood, THRESHOLDS.backLeanBorder);
  const kneeToeScore = kneeToeViolation > THRESHOLDS.kneeToeRatioLimit ? 0.3 : 1.0;
  const depthScore = atParallel ? 1.0 : hipDepth > -0.08 ? 0.6 : 0.2;

  const overallScore = Math.round(
    (kneeScore * 0.30 + backScore * 0.25 + kneeToeScore * 0.20 + hipScore * 0.15 + depthScore * 0.10) * 100
  );

  return {
    valid: true,
    phase,                // 'standing' | 'descending' | 'bottom' | 'ascending'
    angles: { knee: avgKneeAngle, hip: avgHipAngle, back: backLean },
    checkpoints: {
      kneeAlignment:  { score: kneeScore,    label: 'Knee alignment',  angle: avgKneeAngle },
      backPosture:    { score: backScore,     label: 'Back posture',    angle: backLean     },
      kneeToe:        { score: kneeToeScore,  label: 'Knee travel',     raw: kneeToeViolation },
      sqaatDepth:     { score: depthScore,    label: 'Squat depth',     hipDepth            },
    },
    overallScore,
    jointColors: {
      leftKnee:   colorFromScore(kneeScore),
      rightKnee:  colorFromScore(kneeScore),
      spine:      colorFromScore(backScore),
      hip:        colorFromScore(hipScore),
    },
    feedbackMessage: buildFeedback({ kneeScore, backScore, kneeToeScore, depthScore }),
  };
}

// ─── Helpers ───────────────────────────────────────────

function scoreAngle(angle, [goodMin, goodMax], [borderMin, borderMax]) {
  if (angle >= goodMin && angle <= goodMax) return 1.0;
  if (angle >= borderMin && angle <= borderMax) return 0.55;
  return 0.15;
}

function scoreLean(lean, [goodMin, goodMax], [borderMin, borderMax]) {
  if (lean <= goodMax) return 1.0;
  if (lean <= borderMax) return 0.55;
  return 0.15;
}

function colorFromScore(score) {
  if (score >= 0.8) return '#00e87d'; // green
  if (score >= 0.5) return '#ffaa00'; // amber
  return '#ff3553';                   // red
}

function buildFeedback({ kneeScore, backScore, kneeToeScore, depthScore }) {
  if (kneeToeScore < 0.5) return 'Knees traveling too far forward. Push hips back and keep weight in your heels.';
  if (backScore < 0.5) return 'Excessive forward lean. Brace your core and keep your chest tall.';
  if (kneeScore < 0.5) return 'Knees collapsing inward. Focus on tracking knees over your 2nd and 3rd toes.';
  if (depthScore < 0.5) return 'Depth too shallow. Aim to get hips parallel to knees or below.';
  return 'Great form! Keep your chest tall and drive through your heels on the way up.';
}
```

---

## Rep counter logic

```js
// src/lib/repCounter.js

const PHASES = { standing: 'standing', descending: 'descending', bottom: 'bottom', ascending: 'ascending' };
const BOTTOM_KNEE_ANGLE_THRESHOLD = 110; // below this = at or near bottom
const STANDING_KNEE_ANGLE_THRESHOLD = 155; // above this = standing

export function createRepCounter() {
  let phase = PHASES.standing;
  let repCount = 0;
  let lastRepScore = 0;

  return function tick(kneeAngle, formScore) {
    const prevPhase = phase;

    if (phase === PHASES.standing && kneeAngle < BOTTOM_KNEE_ANGLE_THRESHOLD) {
      phase = PHASES.descending;
    } else if (phase === PHASES.descending && kneeAngle < BOTTOM_KNEE_ANGLE_THRESHOLD) {
      phase = PHASES.bottom;
    } else if (phase === PHASES.bottom && kneeAngle > BOTTOM_KNEE_ANGLE_THRESHOLD) {
      phase = PHASES.ascending;
    } else if (phase === PHASES.ascending && kneeAngle > STANDING_KNEE_ANGLE_THRESHOLD) {
      phase = PHASES.standing;
      repCount++;  // ← rep completed on return to standing
      lastRepScore = formScore;
    }

    return { phase, repCount, lastRepScore, justCompleted: phase === PHASES.standing && prevPhase === PHASES.ascending };
  };
}
```

---

## Extending to push-ups

Push-up analysis uses the same `getAngle` utility but different keypoints and thresholds:

| Check | Keypoints | Good range |
|---|---|---|
| Elbow angle (bottom) | shoulder → elbow → wrist | 70–100° |
| Body plank angle | shoulder → hip → ankle | 165–180° (straight line) |
| Head position | nose relative to shoulder line | within 10° of neutral |

```js
// Stub for push-up analyzer
export function analyzePushup(landmarks) {
  const elbowAngle = getAngle(landmarks[12], landmarks[14], landmarks[16]); // right side
  const plankAngle = getAngle(landmarks[12], landmarks[24], landmarks[28]);
  // ... same scoring pattern as squatAnalyzer
}
```

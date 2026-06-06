import { getAngle, getMidpoint } from './angleUtils';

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
  if (needed.some(i => !landmarks[i] || landmarks[i].visibility < 0.4)) {
    return { valid: false };
  }

  // Average left+right for sagittal/frontal view midpoint representation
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
  let kneeToeViolation = 0;
  if (landmarks[31] && landmarks[32]) {
    const lKneeToe = lKnee.x - landmarks[31].x;
    const rKneeToe = rKnee.x - landmarks[32].x;
    kneeToeViolation = Math.max(Math.abs(lKneeToe), Math.abs(rKneeToe));
  }

  // Depth: is hip below or at knee level? (lower in frame means larger y value)
  const hipDepth = hip.y - ((lKnee.y + rKnee.y) / 2); // positive = hip is lower (deeper)
  const atParallel = hipDepth >= -THRESHOLDS.depthParallelThreshold;

  // Score each checkpoint (0–1)
  // We evaluate these checkpoints dynamically when the user goes down into the squat (knee angle < 140)
  // If the user is standing, their form is naturally "perfect" but we don't want to penalize shallow depth
  const isSquatting = avgKneeAngle < 140;

  const kneeScore = scoreAngle(avgKneeAngle, THRESHOLDS.kneeAngleGood, THRESHOLDS.kneeAngleBorder);
  const hipScore  = scoreAngle(avgHipAngle,  THRESHOLDS.hipAngleGood,  THRESHOLDS.hipAngleBorder);
  const backScore = scoreLean(backLean, THRESHOLDS.backLeanGood, THRESHOLDS.backLeanBorder);
  
  const kneeToeScore = kneeToeViolation > THRESHOLDS.kneeToeRatioLimit ? 0.3 : 1.0;
  
  // Depth score is only computed or penalised when descending or in bottom phase
  let depthScore = 1.0;
  if (isSquatting) {
    depthScore = atParallel ? 1.0 : hipDepth > -0.08 ? 0.6 : 0.2;
  }

  // overallScore weighted sum
  const overallScore = Math.round(
    (kneeScore * 0.30 + backScore * 0.25 + kneeToeScore * 0.20 + hipScore * 0.15 + depthScore * 0.10) * 100
  );

  return {
    valid: true,
    phase,
    angles: { knee: avgKneeAngle, hip: avgHipAngle, back: backLean },
    checkpoints: {
      kneeAlignment:  { score: kneeScore,    label: 'Knee alignment',  value: `${Math.round(avgKneeAngle)}°` },
      backPosture:    { score: backScore,     label: 'Back posture',    value: `${Math.round(backLean)}° lean` },
      kneeTravel:     { score: kneeToeScore,  label: 'Knee travel',     value: kneeToeScore >= 0.8 ? 'Good' : 'Too far forward' },
      squatDepth:     { score: depthScore,    label: 'Squat depth',     value: atParallel ? 'Parallel / Deep' : 'Shallow' },
    },
    overallScore,
    jointColors: {
      leftKnee:   colorFromScore(kneeScore),
      rightKnee:  colorFromScore(kneeScore),
      spine:      colorFromScore(backScore),
      hip:        colorFromScore(hipScore),
    },
    feedbackMessage: buildFeedback({ kneeScore, backScore, kneeToeScore, depthScore, isSquatting }),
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
  if (score >= 0.8) return '#5db872'; // Success Green
  if (score >= 0.5) return '#d4a017'; // Warning Amber
  return '#c64545';                   // Error Red
}

function buildFeedback({ kneeScore, backScore, kneeToeScore, depthScore, isSquatting }) {
  if (!isSquatting) return 'Stand tall, feet shoulder-width apart, and prepare to squat.';
  if (kneeToeScore < 0.5) return 'Knees traveling too far forward. Push hips back and keep weight in your heels.';
  if (backScore < 0.5) return 'Excessive forward lean. Brace your core and keep your chest tall.';
  if (kneeScore < 0.5) return 'Knees collapsing inward. Focus on tracking knees over your 2nd and 3rd toes.';
  if (depthScore < 0.5) return 'Depth too shallow. Aim to get hips parallel to knees or below.';
  return 'Great form! Keep your chest tall and drive through your heels on the way up.';
}

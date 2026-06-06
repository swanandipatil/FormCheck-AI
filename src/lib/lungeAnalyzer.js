import { getAngle, getMidpoint } from './angleUtils';

const THRESHOLDS = {
  // Knee angle at bottom of lunge: 85–100° is ideal
  kneeAngleGood:     [80, 105],
  kneeAngleBorder:   [65, 120],

  // Back inclination: upright posture (<15° lean)
  backLeanGood:      [0, 15],
  backLeanBorder:    [0, 25],
};

export function analyzeLunge(landmarks, phase) {
  // Guard: check visibility of key landmarks
  const needed = [11, 12, 23, 24, 25, 26, 27, 28];
  if (needed.some(i => !landmarks[i] || landmarks[i].visibility < 0.4)) {
    return { valid: false };
  }

  // Left and right knee angles (hip-knee-ankle)
  const leftKneeAngle = getAngle(landmarks[23], landmarks[25], landmarks[27]);
  const rightKneeAngle = getAngle(landmarks[24], landmarks[26], landmarks[28]);

  // For a lunge, we want to know which leg is in front.
  // The front leg is typically the one with the foot further forward (closer to one side of the frame depending on direction).
  // In a side-on lunge, the distance between the ankles is large.
  // Let's identify the front knee vs back knee by comparing their knee angles.
  // Or we can check which leg is bending more. In a lunge, both legs bend.
  // Let's check both knee scores.
  const leftKneeScore = scoreKnee(leftKneeAngle);
  const rightKneeScore = scoreKnee(rightKneeAngle);

  // Back lean: angle of spine (shoulder midpoint to hip midpoint) vs vertical
  const shoulder = getMidpoint(landmarks[11], landmarks[12]);
  const hip = getMidpoint(landmarks[23], landmarks[24]);
  const spineVec = { x: hip.x - shoulder.x, y: hip.y - shoulder.y };
  const backLean = Math.abs(Math.atan2(spineVec.x, spineVec.y) * (180 / Math.PI));
  const backScore = scoreLean(backLean, THRESHOLDS.backLeanGood, THRESHOLDS.backLeanBorder);

  // Identify which leg is front. In a lunge, both knees should bend to ~90°.
  // The average of left and right knee score represents knee form.
  const kneeScore = (leftKneeScore + rightKneeScore) / 2;

  // Overall Score
  const overallScore = Math.round((kneeScore * 0.6 + backScore * 0.4) * 100);

  // Feedback Message
  const isBending = leftKneeAngle < 140 || rightKneeAngle < 140;
  let feedbackMessage = 'Step forward into a lunge and lower your hips straight down.';
  
  if (isBending) {
    if (backScore < 0.5) {
      feedbackMessage = 'Keep your chest up and torso vertical. Avoid leaning too far forward.';
    } else if (kneeScore < 0.5) {
      feedbackMessage = 'Lower your hips more until both knees are bent at roughly 90 degrees.';
    } else {
      feedbackMessage = 'Good lunge depth and posture. Drive back up through your front heel.';
    }
  }

  return {
    valid: true,
    phase,
    angles: { leftKnee: leftKneeAngle, rightKnee: rightKneeAngle, back: backLean },
    checkpoints: {
      leftKneeFlex: { score: leftKneeScore, label: 'Left knee bend', value: `${Math.round(leftKneeAngle)}°` },
      rightKneeFlex: { score: rightKneeScore, label: 'Right knee bend', value: `${Math.round(rightKneeAngle)}°` },
      backPosture: { score: backScore, label: 'Torso posture', value: `${Math.round(backLean)}° lean` },
    },
    overallScore,
    jointColors: {
      leftKnee: colorFromScore(leftKneeScore),
      rightKnee: colorFromScore(rightKneeScore),
      spine: colorFromScore(backScore),
      hip: colorFromScore(backScore),
    },
    feedbackMessage,
  };
}

// ─── Helpers ───────────────────────────────────────────

function scoreKnee(angle) {
  // If standing, it's fine (straight leg > 145)
  if (angle > 145) return 1.0;
  // If lungeing, 80-105 is ideal
  if (angle >= 80 && angle <= 105) return 1.0;
  if (angle >= 65 && angle <= 120) return 0.6;
  return 0.2;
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

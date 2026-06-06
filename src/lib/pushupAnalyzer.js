import { getAngle, getMidpoint } from './angleUtils';

const THRESHOLDS = {
  // Elbow angle at bottom: 70–100° is ideal
  elbowAngleGood:     [70, 100],
  elbowAngleBorder:   [55, 115],

  // Plank angle: shoulder-hip-ankle line (ideal: 165–180° representing a straight line)
  plankAngleGood:     [160, 180],
  plankAngleBorder:   [145, 180],
};

export function analyzePushup(landmarks, phase) {
  // Guard: check visibility of key landmarks
  const needed = [11, 12, 13, 14, 15, 16, 23, 24, 27, 28];
  if (needed.some(i => !landmarks[i] || landmarks[i].visibility < 0.4)) {
    return { valid: false };
  }

  // Left and right elbow angles (shoulder-elbow-wrist)
  const leftElbowAngle = getAngle(landmarks[11], landmarks[13], landmarks[15]);
  const rightElbowAngle = getAngle(landmarks[12], landmarks[14], landmarks[16]);
  const avgElbowAngle = (leftElbowAngle + rightElbowAngle) / 2;

  // Plank angle: hip alignment between shoulder and ankle
  const leftPlankAngle = getAngle(landmarks[11], landmarks[23], landmarks[27]);
  const rightPlankAngle = getAngle(landmarks[12], landmarks[24], landmarks[28]);
  const avgPlankAngle = (leftPlankAngle + rightPlankAngle) / 2;

  // Let's check if the user is in pushup motion (elbows bent < 155°)
  const isDescending = avgElbowAngle < 155;

  // Scoring
  // Elbow score: during active pushup, if they go low enough it should reach 70-100°.
  // We'll evaluate if they are at the bottom. If they don't bend elbows enough, it's shallow.
  const elbowScore = scoreElbow(avgElbowAngle);
  const plankScore = scorePlank(avgPlankAngle, THRESHOLDS.plankAngleGood, THRESHOLDS.plankAngleBorder);

  // Overall Score
  const overallScore = Math.round((elbowScore * 0.5 + plankScore * 0.5) * 100);

  // Determine feedback message
  let feedbackMessage = 'Get into plank position: hands under shoulders, straight body line.';
  if (isDescending) {
    if (plankScore < 0.5) {
      feedbackMessage = 'Sagging hips or high hips! Keep your core braced and body in a straight line.';
    } else if (elbowScore < 0.5) {
      feedbackMessage = 'Lower your chest more! Aim to bend your elbows to 90 degrees.';
    } else {
      feedbackMessage = 'Excellent plank alignment! Drive back up by pushing the floor away.';
    }
  } else if (phase === 'standing' || avgElbowAngle >= 155) {
    feedbackMessage = 'Start position. Keep your body straight and begin descending.';
  }

  return {
    valid: true,
    phase,
    angles: { elbow: avgElbowAngle, plank: avgPlankAngle },
    checkpoints: {
      elbowFlex: { score: elbowScore, label: 'Push-up depth', value: `${Math.round(avgElbowAngle)}°` },
      plankLine: { score: plankScore, label: 'Plank posture', value: `${Math.round(avgPlankAngle)}°` },
    },
    overallScore,
    jointColors: {
      leftElbow: colorFromScore(elbowScore),
      rightElbow: colorFromScore(elbowScore),
      spine: colorFromScore(plankScore),
      hip: colorFromScore(plankScore),
    },
    feedbackMessage,
  };
}

// ─── Helpers ───────────────────────────────────────────

function scoreElbow(angle) {
  // If elbow is straight (150-180), that's fine for start/end
  if (angle > 145) return 1.0;
  // If at bottom, 70-100 is excellent
  if (angle >= 70 && angle <= 105) return 1.0;
  if (angle >= 55 && angle <= 125) return 0.6;
  return 0.2; // Too shallow or too deep
}

function scorePlank(angle, [goodMin, goodMax], [borderMin, borderMax]) {
  if (angle >= goodMin && angle <= goodMax) return 1.0;
  if (angle >= borderMin && angle <= borderMax) return 0.55;
  return 0.15;
}

function colorFromScore(score) {
  if (score >= 0.8) return '#5db872'; // Success Green
  if (score >= 0.5) return '#d4a017'; // Warning Amber
  return '#c64545';                   // Error Red
}

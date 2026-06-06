export const PHASES = {
  standing: 'standing',
  descending: 'descending',
  bottom: 'bottom',
  ascending: 'ascending'
};

export function createRepCounter(exerciseType) {
  let phase = PHASES.standing;
  let repCount = 0;
  let lastRepScore = 0;

  // Set thresholds based on exercise type
  let bottomThreshold = 110;
  let topThreshold = 145;

  if (exerciseType === 'pushup') {
    // Elbow angle thresholds for push-ups
    bottomThreshold = 105; // bent arms
    topThreshold = 150;    // straight arms
  } else if (exerciseType === 'lunge') {
    bottomThreshold = 110; // bent knees
    topThreshold = 145;    // straight leg standing
  } else {
    // Squat (default)
    bottomThreshold = 110; // hip depth below knee or knee bent
    topThreshold = 145;    // standing straight
  }

  // Keep a running sum of scores during the rep to calculate the average score at the end
  let scoreSum = 0;
  let scoreCount = 0;

  return function tick(angleValue, currentScore) {
    const prevPhase = phase;
    let justCompleted = false;

    // Accumulate score when in active phase (not standing)
    if (phase !== PHASES.standing) {
      scoreSum += currentScore;
      scoreCount++;
    }

    // State machine transitions
    if (phase === PHASES.standing) {
      if (angleValue < topThreshold) {
        phase = PHASES.descending;
        scoreSum = currentScore;
        scoreCount = 1;
      }
    } else if (phase === PHASES.descending) {
      if (angleValue < bottomThreshold) {
        phase = PHASES.bottom;
      } else if (angleValue > topThreshold + 5) {
        // Aborted rep: returned to standing without hitting bottom
        phase = PHASES.standing;
        scoreSum = 0;
        scoreCount = 0;
      }
    } else if (phase === PHASES.bottom) {
      if (angleValue > bottomThreshold) {
        phase = PHASES.ascending;
      }
    } else if (phase === PHASES.ascending) {
      if (angleValue > topThreshold) {
        phase = PHASES.standing;
        repCount++;
        justCompleted = true;
        // Average score of this repetition
        lastRepScore = scoreCount > 0 ? Math.round(scoreSum / scoreCount) : currentScore;
        scoreSum = 0;
        scoreCount = 0;
      }
    }

    return {
      phase,
      repCount,
      lastRepScore,
      justCompleted
    };
  };
}

/**
 * Returns the angle at point B formed by the A–B–C vectors, in degrees.
 * Range: 0–180
 */
export function getAngle(A, B, C) {
  if (!A || !B || !C) return 0;
  
  const AB = { x: A.x - B.x, y: A.y - B.y };
  const CB = { x: C.x - B.x, y: C.y - B.y };

  const dot = AB.x * CB.x + AB.y * CB.y;
  const magAB = Math.sqrt(AB.x ** 2 + AB.y ** 2);
  const magCB = Math.sqrt(CB.x ** 2 + CB.y ** 2);

  if (magAB === 0 || magCB === 0) return 0;

  const cosTheta = Math.max(-1, Math.min(1, dot / (magAB * magCB)));
  return Math.acos(cosTheta) * (180 / Math.PI);
}

/**
 * Midpoint between two keypoints (used to get spine midline)
 */
export function getMidpoint(A, B) {
  if (!A || !B) return { x: 0, y: 0 };
  return { x: (A.x + B.x) / 2, y: (A.y + B.y) / 2 };
}

/**
 * Euclidean distance in normalized space
 */
export function getDistance(A, B) {
  if (!A || !B) return 0;
  return Math.sqrt((A.x - B.x) ** 2 + (A.y - B.y) ** 2);
}

/**
 * Smooths current landmarks coordinates based on previous landmarks using Exponential Moving Average.
 * Smoothed = alpha * current + (1 - alpha) * previous.
 * alpha range: 0.0 to 1.0. Lower values mean smoother tracking but slightly more latency.
 */
export function smoothLandmarks(current, previous, alpha = 0.55) {
  if (!previous || previous.length !== current.length) return current;
  return current.map((currPoint, idx) => {
    const prevPoint = previous[idx];
    if (!currPoint || !prevPoint) return currPoint;
    
    return {
      x: alpha * currPoint.x + (1 - alpha) * prevPoint.x,
      y: alpha * currPoint.y + (1 - alpha) * prevPoint.y,
      z: alpha * currPoint.z + (1 - alpha) * prevPoint.z,
      visibility: currPoint.visibility
    };
  });
}

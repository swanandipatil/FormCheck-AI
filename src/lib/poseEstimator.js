/**
 * Initializes the MediaPipe Pose Estimator using window.Pose and window.Camera
 * loaded from CDN scripts in index.html.
 */
export async function initPoseEstimator(videoEl, onResults, facingMode = 'user') {
  const MPPose = window.Pose;
  const MPCamera = window.Camera;

  if (!MPPose || !MPCamera) {
    throw new Error('MediaPipe scripts are not loaded yet. Please ensure index.html includes the Pose and Camera scripts, and that you have an internet connection.');
  }

  const pose = new MPPose({
    locateFile: (file) =>
      `https://cdn.jsdelivr.net/npm/@mediapipe/pose/${file}`,
  });

  pose.setOptions({
    modelComplexity: 1,          // 0=lite, 1=full, 2=heavy
    smoothLandmarks: true,       // temporal smoothing
    enableSegmentation: false,
    minDetectionConfidence: 0.55,
    minTrackingConfidence: 0.55,
  });

  pose.onResults(onResults);

  const camera = new MPCamera(videoEl, {
    onFrame: async () => {
      if (videoEl && !videoEl.paused) {
        await pose.send({ image: videoEl });
      }
    },
    facingMode: facingMode,
    width: 640,
    height: 480,
  });

  await camera.start();
  
  return { pose, camera };
}

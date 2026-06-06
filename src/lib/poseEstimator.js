let preloadedPose = null;
let preloadPromise = null;

/**
 * Pre-warms the MediaPipe Pose model by downloading WASM assets in the background.
 * Call this as early as possible (e.g. on landing page mount) to eliminate loading latency.
 */
export function preloadPose() {
  if (preloadPromise) return preloadPromise;

  preloadPromise = new Promise((resolve) => {
    // Poll until window.Pose script is injected and available
    const checkInterval = setInterval(() => {
      const MPPose = window.Pose;
      if (MPPose) {
        clearInterval(checkInterval);
        try {
          const pose = new MPPose({
            locateFile: (file) =>
              `https://cdn.jsdelivr.net/npm/@mediapipe/pose/${file}`,
          });

          pose.setOptions({
            modelComplexity: 1, // 0 = Lite (faster, ~3MB), 1 = Full (~8MB)
            smoothLandmarks: true,
            enableSegmentation: false,
            minDetectionConfidence: 0.55,
            minTrackingConfidence: 0.55,
          });

          // Pre-warm the WASM compiler
          if (typeof pose.initialize === 'function') {
            pose.initialize()
              .then(() => {
                preloadedPose = pose;
                resolve(pose);
              })
              .catch((err) => {
                console.warn('MediaPipe Pose preload initialize failed, will try on-demand:', err);
                resolve(null);
              });
          } else {
            // Fallback if initialize() method is not present on this build
            preloadedPose = pose;
            resolve(pose);
          }
        } catch (e) {
          console.warn('Failed to construct preloaded Pose instance:', e);
          resolve(null);
        }
      }
    }, 100);

    // Timeout safety after 8 seconds
    setTimeout(() => {
      clearInterval(checkInterval);
      resolve(null);
    }, 8000);
  });

  return preloadPromise;
}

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

  // Reuse the preloaded instance if it has successfully loaded in the background
  let pose = preloadedPose;
  
  if (!pose) {
    // Trigger preloading immediately if it wasn't preloaded
    await preloadPose();
    pose = preloadedPose;
  }

  // Fallback to on-demand creation if preloading failed
  if (!pose) {
    pose = new MPPose({
      locateFile: (file) =>
        `https://cdn.jsdelivr.net/npm/@mediapipe/pose/${file}`,
    });

    pose.setOptions({
      modelComplexity: 1,
      smoothLandmarks: true,
      enableSegmentation: false,
      minDetectionConfidence: 0.55,
      minTrackingConfidence: 0.55,
    });
  }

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


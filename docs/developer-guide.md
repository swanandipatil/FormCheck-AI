# FormCheck AI — Developer Guide: Extending the Platform

This guide explains the developer-facing architecture of FormCheck AI and provides a step-by-step tutorial on how to extend the system with new exercises, custom rules, and visualization hooks.

---

## Architecture Overview

FormCheck AI uses a clean, decoupled client-side architecture that runs entirely in the user's browser at ~30 FPS:

```mermaid
graph TD
    Camera[CameraFeed.jsx] -->|Raw Video Frames| MediaPipe[initPoseEstimator]
    MediaPipe -->|33 3D Keypoints| Smooth[smoothLandmarks]
    Smooth -->|Smoothed Keypoints| Controller[AnalyzeScreen.jsx]
    Controller -->|Dispatch| Analyzers{Exercise Analyzers}
    Analyzers -->|Squat| Squat[squatAnalyzer.js]
    Analyzers -->|Push-up| Pushup[pushupAnalyzer.js]
    Analyzers -->|Lunge| Lunge[lungeAnalyzer.js]
    
    Squat & Pushup & Lunge -->|Joint Angles, Scores, Cues| State[FormState]
    State -->|Tick with Joint Angle| Reps[createRepCounter]
    Reps -->|Reps & Rep Scores| Store[sessionStore.js]
    
    State & Smoothed Keypoints -->|Draw Overlay| Canvas[CanvasOverlay.jsx]
    State -->|Update HUD| HUD[Metrics Panels]
```

### Component Structure

- **`src/components/`**: UI layer using our warm-editorial custom style system (defined in `index.css`).
  - [App.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/App.jsx): Main application wrapper, navigation, landing screen content, and footer.
  - [Dashboard.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/Dashboard.jsx): Workout stats, exercise selection grid, historical log list, and SVG line chart.
  - [AnalyzeScreen.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/AnalyzeScreen.jsx): Orchestrator of the camera, pose tracking, rep counting, and audio synthesizer cues.
  - [CanvasOverlay.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/CanvasOverlay.jsx): Renders the mirrored webcam frames and draws the skeleton connections with dynamic joint colors.
  - [FormGauge.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/FormGauge.jsx): Animated SVG circle meter reflecting the current frame's overall form score.
  - [CheckpointList.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/CheckpointList.jsx): Displays joint-by-joint score checkpoints.
  - [FeedbackCard.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/FeedbackCard.jsx): Floating text card summarizing real-time coaching tips.
- **`src/lib/`**: Core mathematical rules, MediaPipe wrappers, and hardware synthesizers.
  - [poseEstimator.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/poseEstimator.js): Loads MediaPipe Pose from CDN, binds the camera instance, and fires frame-by-frame inference.
  - [angleUtils.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/angleUtils.js): Vector math calculations (trigonometry, Euclidean distance, midpoints, and temporal Exponential Moving Average smoothing).
  - [squatAnalyzer.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/squatAnalyzer.js): Domain logic for squat posture, depth, and knee travel rules.
  - [pushupAnalyzer.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/pushupAnalyzer.js): Domain logic for body plank line and elbow depth.
  - [lungeAnalyzer.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/lungeAnalyzer.js): Domain logic for lunge front/back knee flexion and upright spine tracking.
  - [repCounter.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/repCounter.js): A state machine ticking off exercise repetitions.
  - [soundUtils.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/soundUtils.js): Audio synthesizer built using the browser's native **Web Audio API** to generate sounds (Success Chimes, Warning Tones, and Calibration clicks) without loading external audio assets.
- **`src/store/`**: Session storage and state management.
  - [sessionStore.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/store/sessionStore.js): Managed by Zustand, stores exercise history in `localStorage`, tracks reps, active screen state, and elapsed timers.

---

## Math & Utilities Reference

### Vector Joint Angle Formula

The core trigonometry function calculates the angle formed by three keypoints: $A$ (point above joint), $B$ (joint center), and $C$ (point below joint).

Mathematically, given vectors $\vec{BA} = A - B$ and $\vec{BC} = C - B$:
$$\theta = \arccos\left(\frac{\vec{BA} \cdot \vec{BC}}{\|\vec{BA}\| \|\vec{BC}\|}\right) \times \frac{180}{\pi}$$

Implemented in [angleUtils.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/angleUtils.js#L3-L17):
```js
export function getAngle(A, B, C) {
  const AB = { x: A.x - B.x, y: A.y - B.y };
  const CB = { x: C.x - B.x, y: C.y - B.y };

  const dot = AB.x * CB.x + AB.y * CB.y;
  const magAB = Math.sqrt(AB.x ** 2 + AB.y ** 2);
  const magCB = Math.sqrt(CB.x ** 2 + CB.y ** 2);

  const cosTheta = Math.max(-1, Math.min(1, dot / (magAB * magCB)));
  return Math.acos(cosTheta) * (180 / Math.PI);
}
```

### Exponential Moving Average (EMA) Temporal Smoothing

To reduce pose jitter caused by camera noise, keypoint coordinates are smoothed using a temporal alpha factor. This weighs the previous frame's coordinates ($P$) against the new raw frame ($N$):
$$S = \alpha \cdot P + (1 - \alpha) \cdot N$$

Implemented in [angleUtils.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/angleUtils.js#L26-L45):
```js
export function smoothLandmarks(currLandmarks, prevLandmarks, alpha = 0.5) {
  if (!prevLandmarks || currLandmarks.length !== prevLandmarks.length) {
    return currLandmarks;
  }
  return currLandmarks.map((lm, idx) => {
    const prev = prevLandmarks[idx];
    return {
      x: alpha * prev.x + (1 - alpha) * lm.x,
      y: alpha * prev.y + (1 - alpha) * lm.y,
      z: alpha * prev.z + (1 - alpha) * lm.z,
      visibility: lm.visibility,
    };
  });
}
```

---

## Step-by-Step Guide: Adding a New Exercise (Bicep Curl)

This tutorial walks through adding a **Bicep Curl** coach to the application.

### Step 1: Create the Analyzer

Create a new file `src/lib/bicepCurlAnalyzer.js` containing the exercise rules:

```javascript
import { getAngle } from './angleUtils';

const THRESHOLDS = {
  // Elbow angle at peak contraction (top of curl): <55° is ideal
  elbowContractionGood: 55,
  // Elbow angle at full extension (bottom of curl): >155° is ideal
  elbowExtensionGood: 150,
  // Body sway: shoulder-hip-ankle angle should be straight (165–180°)
  bodySwayLimit: 15, // degrees of deviation from 180°
};

export function analyzeBicepCurl(landmarks, phase) {
  // 1. Guard: Check visibility of shoulder, elbow, wrist, hip, and ankle
  const needed = [11, 12, 13, 14, 15, 16, 23, 24];
  if (needed.some(i => !landmarks[i] || landmarks[i].visibility < 0.4)) {
    return { valid: false };
  }

  // 2. Compute left and right elbow angles (shoulder -> elbow -> wrist)
  const leftElbowAngle = getAngle(landmarks[11], landmarks[13], landmarks[15]);
  const rightElbowAngle = getAngle(landmarks[12], landmarks[14], landmarks[16]);
  const avgElbowAngle = (leftElbowAngle + rightElbowAngle) / 2;

  // 3. Compute body sway (shoulder -> hip -> knee/ankle to ensure standing straight)
  const leftTorsoAngle = getAngle(landmarks[11], landmarks[23], landmarks[25] || landmarks[27]);
  const rightTorsoAngle = getAngle(landmarks[12], landmarks[24], landmarks[26] || landmarks[28]);
  const avgTorsoAngle = (leftTorsoAngle + rightTorsoAngle) / 2;
  const torsoDeviation = Math.abs(180 - avgTorsoAngle);

  // 4. Score metrics (0.0 to 1.0)
  // Elbow flexion/extension score
  let elbowScore = 1.0;
  if (phase === 'descending' && avgElbowAngle > THRESHOLDS.elbowExtensionGood) {
    elbowScore = 1.0; // fully extended at bottom
  } else if (phase === 'ascending' && avgElbowAngle < THRESHOLDS.elbowContractionGood) {
    elbowScore = 1.0; // fully contracted at top
  } else if (avgElbowAngle < 40 || avgElbowAngle > 170) {
    elbowScore = 1.0; // boundary safety
  } else {
    // intermediate positions are evaluated dynamically
    elbowScore = 0.85;
  }

  // Torso sway score
  const swayScore = torsoDeviation <= THRESHOLDS.bodySwayLimit ? 1.0 : torsoDeviation <= 25 ? 0.6 : 0.2;

  // 5. Compute overall score
  const overallScore = Math.round((elbowScore * 0.7 + swayScore * 0.3) * 100);

  // 6. Generate feedback cues
  let feedbackMessage = 'Keep your elbows tucked at your sides and stand tall.';
  if (torsoDeviation > THRESHOLDS.bodySwayLimit) {
    feedbackMessage = 'Avoid swinging your body! Brace your core and stay still.';
  } else if (phase === 'descending' && avgElbowAngle < 130) {
    feedbackMessage = 'Extend your arms fully at the bottom to work the full range.';
  } else if (phase === 'ascending' && avgElbowAngle > 80) {
    feedbackMessage = 'Squeeze at the top. Curl the weight up towards your shoulders.';
  } else {
    feedbackMessage = 'Good form! Keep your elbows locked in place.';
  }

  return {
    valid: true,
    phase,
    angles: { elbow: avgElbowAngle, torso: avgTorsoAngle },
    checkpoints: {
      elbowAngle: { score: elbowScore, label: 'Elbow flexion', value: `${Math.round(avgElbowAngle)}°` },
      bodySway: { score: swayScore, label: 'Body stability', value: `${Math.round(torsoDeviation)}° sway` }
    },
    overallScore,
    jointColors: {
      leftElbow: colorFromScore(elbowScore),
      rightElbow: colorFromScore(elbowScore),
      hip: colorFromScore(swayScore),
      spine: colorFromScore(swayScore)
    },
    feedbackMessage
  };
}

function colorFromScore(score) {
  if (score >= 0.8) return '#5db872'; // Success Green
  if (score >= 0.5) return '#d4a017'; // Warning Amber
  return '#c64545';                   // Error Red
}
```

### Step 2: Register Thresholds in the Rep Counter

Modify [src/lib/repCounter.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/repCounter.js) to support the bicep curl:

```diff
  if (exerciseType === 'pushup') {
    // Elbow angle thresholds for push-ups
    bottomThreshold = 105; // bent arms
    topThreshold = 150;    // straight arms
  } else if (exerciseType === 'lunge') {
    bottomThreshold = 110; // bent knees
    topThreshold = 145;    // straight leg standing
+ } else if (exerciseType === 'bicep_curl') {
+   // Elbow angle thresholds for curls (descending = straight arms, ascending = fully bent)
+   bottomThreshold = 65;  // fully contracted (elbow bent)
+   topThreshold = 140;    // fully extended (elbow straight)
  } else {
    // Squat (default)
    bottomThreshold = 110;
    topThreshold = 145;
  }
```

> [!NOTE]
> For bicep curls, the direction of motion is inverted compared to squats (you start standing straight with elbows straight $\sim 150^\circ$, flex them to $\sim 50^\circ$ at the top, and return to straight). The rep counter handles this gracefully based on your threshold mappings.

### Step 3: Integrate into AnalyzeScreen

Modify [src/components/AnalyzeScreen.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/AnalyzeScreen.jsx) to import and trigger the new bicep curl analyzer:

1. Import the analyzer:
   ```javascript
   import { analyzeBicepCurl } from '../lib/bicepCurlAnalyzer';
   ```
2. Trigger it inside the frame callback:
   ```javascript
   // Run rules analyzer based on chosen exercise
   let state = { valid: false };
   if (selectedExercise === 'squat') {
     state = analyzeSquat(smoothed, currentPhase);
   } else if (selectedExercise === 'pushup') {
     state = analyzePushup(smoothed, currentPhase);
   } else if (selectedExercise === 'lunge') {
     state = analyzeLunge(smoothed, currentPhase);
   } else if (selectedExercise === 'bicep_curl') {
     state = analyzeBicepCurl(smoothed, currentPhase);
   }
   ```
3. Set the key angle variable for the rep counter:
   ```javascript
   let keyAngle = 180;
   if (selectedExercise === 'squat') keyAngle = state.angles.knee;
   else if (selectedExercise === 'pushup') keyAngle = state.angles.elbow;
   else if (selectedExercise === 'bicep_curl') keyAngle = state.angles.elbow;
   else if (selectedExercise === 'lunge') {
     keyAngle = Math.min(state.angles.leftKnee, state.angles.rightKnee);
   }
   ```
4. Map the display label:
   ```javascript
   const getExerciseLabel = (ex) => {
     if (ex === 'pushup') return 'Push-up';
     if (ex === 'lunge') return 'Lunge';
     if (ex === 'bicep_curl') return 'Bicep Curl';
     return 'Squat';
   };
   ```

### Step 4: Update the Dashboard Selector

Modify [src/components/Dashboard.jsx](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/components/Dashboard.jsx) to add the Bicep Curl selector card:

1. Add the display name helper mapping:
   ```javascript
   const getExerciseName = (ex) => {
     if (ex === 'pushup') return 'Push-up';
     if (ex === 'lunge') return 'Lunge';
     if (ex === 'bicep_curl') return 'Bicep Curl';
     return 'Squat';
   };
   ```
2. Add Bicep Curl button card in the selection grid:
   ```jsx
   {/* Bicep Curl Card */}
   <button 
     onClick={() => selectAndStart('bicep_curl')}
     className="group text-left bg-surface-card border border-hairline hover:border-primary/50 hover:bg-surface-cream-strong rounded-xl p-6 transition-all duration-300 shadow-sm hover:shadow-md cursor-pointer hover:-translate-y-1"
   >
     <div className="bg-primary/10 group-hover:bg-primary/15 text-primary p-3.5 rounded-lg w-fit mb-4 transition-colors">
       <svg width="24" height="24" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
         <path strokeLinecap="round" strokeLinejoin="round" d="M12 4v1m0 11v2m-6-6h12m-9 3h6" />
       </svg>
     </div>
     <h3 className="font-display text-2xl text-ink font-normal mb-2 group-hover:text-primary transition-colors">
       Bicep Curls
     </h3>
     <p className="text-body text-sm leading-relaxed">
       Monitors elbow extension, peak biceps contraction, and body sway control.
     </p>
   </button>
   ```

---

## Best Practices for Custom Rules

1. **Visibility Guards**: Always implement a landmark confidence check (e.g. `visibility > 0.4`) before running vector math to avoid mathematical division-by-zero errors when landmarks flicker out of view.
2. **Debounced Cues**: To avoid flickering feedback text, use the debouncer buffer built into `AnalyzeScreen.jsx` (`getDebouncedFeedback`), which extracts the mode (most common feedback cue) over a rolling 15-frame window.
3. **Adaptive Thresholds**: Calibrate thresholds dynamically if needed (e.g. tracking hip height relative to ankle distance rather than assuming absolute pixel positions) to make the code resilient to users standing closer/further from the camera.

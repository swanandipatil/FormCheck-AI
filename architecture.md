# FormCheck AI — System Architecture

## High-level data flow

```
┌─────────────────────────────────────────────────────────────────────┐
│                       Browser (client-only)                          │
│                                                                       │
│   ┌──────────┐    ┌──────────────────┐    ┌──────────────────────┐  │
│   │  Webcam  │───▶│  MediaPipe Pose  │───▶│   Form Analyzer      │  │
│   │ (30 FPS) │    │  (WASM + WebGL)  │    │  (Rules Engine)      │  │
│   └──────────┘    └──────────────────┘    └──────────┬───────────┘  │
│                          33 keypoints                  │              │
│                          [x, y, z, visibility]         │ FormState   │
│                                                        ▼              │
│   ┌─────────────────────────────────────────────────────────────┐    │
│   │                    React UI Layer                            │    │
│   │                                                              │    │
│   │  ┌─────────────┐  ┌──────────────┐  ┌───────────────────┐  │    │
│   │  │   Canvas    │  │ Form Gauge + │  │   Feedback Card   │  │    │
│   │  │   Overlay   │  │  Checkpoints │  │   (Coaching cue)  │  │    │
│   │  │ (skeleton)  │  │              │  │                   │  │    │
│   │  └─────────────┘  └──────────────┘  └───────────────────┘  │    │
│   └─────────────────────────────────────────────────────────────┘    │
└───────────────────────────────────────────────────────────────────────┘
                         Zero network calls after initial load
```

---

## Component architecture

### React component tree

```
<App>
├── <LandingScreen>               # Hero + CTA, exercise selection
│
└── <AnalyzeScreen>
    ├── <CameraPanel>
    │   ├── <video> (hidden)      # Raw webcam stream
    │   └── <CanvasOverlay>       # Skeleton + angle labels drawn on top
    │
    └── <MetricsPanel>
        ├── <ExerciseSelector>    # Squat / Push-up / Lunge pills
        ├── <FormGauge>           # SVG circular progress (0–100)
        ├── <CheckpointList>      # Per-joint green/red status rows
        ├── <FeedbackCard>        # Natural-language coaching cue
        └── <SessionStats>        # Rep count + elapsed time
```

### Key files and responsibilities

| File | Responsibility |
|---|---|
| `poseEstimator.js` | Initialize MediaPipe, start inference loop, emit keypoints via callback |
| `angleUtils.js` | Pure functions: `getAngle(a,b,c)`, `getDistance(a,b)`, `getMidpoint(a,b)` |
| `squatAnalyzer.js` | Map keypoints → FormState (knee angle, back angle, depth %, scores) |
| `repCounter.js` | Track phase transitions (standing → descending → bottom → ascending) |
| `sessionStore.js` | Zustand store: current FormState, rep array, session metadata |
| `CanvasOverlay.jsx` | Read FormState + keypoints → draw skeleton with correct colors |

---

## MediaPipe integration

### Initialization (runs once on mount)

```js
// src/lib/poseEstimator.js
import { Pose } from '@mediapipe/pose';
import { Camera } from '@mediapipe/camera_utils';

export async function initPoseEstimator(videoEl, onResults) {
  const pose = new Pose({
    locateFile: (file) =>
      `https://cdn.jsdelivr.net/npm/@mediapipe/pose/${file}`,
  });

  pose.setOptions({
    modelComplexity: 1,          // 0=lite, 1=full, 2=heavy
    smoothLandmarks: true,       // temporal smoothing across frames
    enableSegmentation: false,   // not needed for form analysis
    minDetectionConfidence: 0.6,
    minTrackingConfidence: 0.5,
  });

  pose.onResults(onResults);

  const camera = new Camera(videoEl, {
    onFrame: async () => { await pose.send({ image: videoEl }); },
    width: 640,
    height: 480,
  });

  await camera.start();
  return { pose, camera };
}
```

### The onResults callback

Every frame, MediaPipe fires `onResults` with:
```js
{
  poseLandmarks: [            // 33 keypoints, normalized [0,1]
    { x, y, z, visibility }, // each point
    ...
  ],
  poseWorldLandmarks: [       // same but in metric space (meters)
    { x, y, z, visibility },
    ...
  ],
  segmentationMask: null      // disabled
}
```

The callback pipeline:
```
onResults(results)
  → squatAnalyzer(results.poseLandmarks)   → FormState
  → repCounter(FormState.hipDepth)          → repCount
  → sessionStore.update(FormState, repCount)
  → drawSkeleton(canvas, results.poseLandmarks, FormState)
```

---

## Canvas rendering pipeline

The `<video>` element is hidden. A `<canvas>` of identical dimensions sits on top.

**Every frame (via `requestAnimationFrame` synchronized with MediaPipe):**

```
1. ctx.clearRect(0, 0, w, h)
2. ctx.drawImage(videoEl, 0, 0)         ← draw raw webcam frame
3. drawSkeleton(ctx, keypoints, state)  ← overlay skeleton + colors
4. drawAngles(ctx, keypoints, state)    ← overlay angle labels
5. drawWarnings(ctx, keypoints, state)  ← overlay "⚠ knee forward" etc.
```

Color logic in `drawSkeleton`:
```js
function getJointColor(jointName, formState) {
  const score = formState.jointScores[jointName];
  if (score >= 0.8) return '#00e87d'; // green — good
  if (score >= 0.5) return '#ffaa00'; // amber — borderline
  return '#ff3553';                   // red — problem
}
```

---

## State management (Zustand)

```js
// src/store/sessionStore.js
import { create } from 'zustand';

export const useSessionStore = create((set, get) => ({
  // Current frame state
  formState: null,
  keypoints: null,

  // Session aggregates
  repCount: 0,
  repHistory: [],   // [{timestamp, avgScore}]
  sessionStart: null,

  // Actions
  updateFrame: (formState, keypoints) => set({ formState, keypoints }),

  incrementRep: (score) => set((s) => ({
    repCount: s.repCount + 1,
    repHistory: [...s.repHistory, { timestamp: Date.now(), avgScore: score }],
  })),

  startSession: () => set({ sessionStart: Date.now(), repCount: 0, repHistory: [] }),
}));
```

---

## Performance profile

| Concern | Target | Approach |
|---|---|---|
| Inference latency | < 33ms/frame | MediaPipe runs on GPU via WebGL |
| Canvas draw latency | < 5ms/frame | Minimal canvas operations, no image scaling |
| Bundle size | < 500 KB JS (excl. models) | Tree-shaking, lazy-load MediaPipe |
| Model download | ~8 MB (cached after first load) | CDN delivery + `Cache-Control` |
| CPU usage | < 25% on modern laptop | MediaPipe delegates to GPU |

---

## Browser compatibility

| Browser | Support |
|---|---|
| Chrome 90+ | ✅ Full |
| Edge 90+ | ✅ Full |
| Firefox 89+ | ✅ Full |
| Safari 15.4+ | ✅ Full (WebAssembly + getUserMedia) |
| Mobile Chrome | ✅ (rear camera, landscape mode) |
| Mobile Safari | ⚠️ Partial (WASM performance limited) |

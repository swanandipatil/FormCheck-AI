# FormCheck AI — Implementation Guide

## Phase 0 — Project setup (30 min)

```bash
npm create vite@latest formcheck-ai -- --template react
cd formcheck-ai
npm install

# Core dependencies
npm install @mediapipe/pose @mediapipe/camera_utils
npm install zustand

# Dev/style dependencies
npm install -D tailwindcss postcss autoprefixer
npx tailwindcss init -p
```

`vite.config.js` — WASM requires a specific MIME type, so we need a header:

```js
export default {
  server: {
    headers: { 'Cross-Origin-Opener-Policy': 'same-origin', 'Cross-Origin-Embedder-Policy': 'require-corp' },
  },
};
```

---

## Phase 1 — Camera access (1 hour)

### `CameraFeed.jsx`

```jsx
import { useEffect, useRef } from 'react';

export function CameraFeed({ onVideoReady }) {
  const videoRef = useRef(null);

  useEffect(() => {
    async function startCamera() {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: { width: 640, height: 480, facingMode: 'user' },
          audio: false,
        });
        videoRef.current.srcObject = stream;
        videoRef.current.onloadedmetadata = () => {
          videoRef.current.play();
          onVideoReady(videoRef.current);
        };
      } catch (err) {
        console.error('Camera access denied:', err);
      }
    }
    startCamera();

    return () => {
      const stream = videoRef.current?.srcObject;
      stream?.getTracks().forEach(t => t.stop());
    };
  }, []);

  // Video is hidden — canvas overlay is shown instead
  return <video ref={videoRef} style={{ display: 'none' }} playsInline muted />;
}
```

---

## Phase 2 — Pose estimation loop (2 hours)

### `AnalyzeScreen.jsx` (orchestrator)

```jsx
import { useEffect, useRef, useState } from 'react';
import { CameraFeed } from './CameraFeed';
import { CanvasOverlay } from './CanvasOverlay';
import { initPoseEstimator } from '../lib/poseEstimator';
import { analyzeSquat } from '../lib/squatAnalyzer';
import { createRepCounter } from '../lib/repCounter';
import { useSessionStore } from '../store/sessionStore';

export function AnalyzeScreen() {
  const videoRef = useRef(null);
  const [formState, setFormState] = useState(null);
  const [keypoints, setKeypoints] = useState(null);
  const repCounterRef = useRef(createRepCounter());
  const { updateFrame, incrementRep } = useSessionStore();

  function handleVideoReady(videoEl) {
    videoRef.current = videoEl;

    initPoseEstimator(videoEl, (results) => {
      if (!results.poseLandmarks) return;

      const lm = results.poseLandmarks;
      const state = analyzeSquat(lm, 'standing'); // phase detection is internal

      if (state.valid) {
        const repResult = repCounterRef.current(state.angles.knee, state.overallScore);
        if (repResult.justCompleted) incrementRep(repResult.lastRepScore);

        setKeypoints(lm);
        setFormState(state);
        updateFrame(state, lm);
      }
    });
  }

  return (
    <div className="flex h-screen bg-neutral-950">
      <div className="flex-1 relative">
        <CameraFeed onVideoReady={handleVideoReady} />
        <CanvasOverlay
          videoRef={videoRef}
          keypoints={keypoints}
          formState={formState}
        />
      </div>
      <MetricsPanel formState={formState} />
    </div>
  );
}
```

---

## Phase 3 — Canvas overlay (2 hours)

### `CanvasOverlay.jsx`

```jsx
import { useEffect, useRef } from 'react';

// MediaPipe Pose connections (pairs of landmark indices)
const CONNECTIONS = [
  [11,12],[11,13],[13,15],[12,14],[14,16],  // arms
  [11,23],[12,24],[23,24],                   // torso
  [23,25],[25,27],[24,26],[26,28],           // legs
  [27,31],[28,32],                           // feet
];

export function CanvasOverlay({ videoRef, keypoints, formState }) {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || !keypoints || !formState) return;

    const ctx = canvas.getContext('2d');
    const { width: W, height: H } = canvas;

    ctx.clearRect(0, 0, W, H);

    // Mirror the video onto canvas
    ctx.save();
    ctx.scale(-1, 1);
    ctx.drawImage(videoRef.current, -W, 0, W, H);
    ctx.restore();

    // Helper: normalized → pixel coords
    const px = (lm) => ({ x: (1 - lm.x) * W, y: lm.y * H }); // mirrored

    // Draw skeleton connections
    CONNECTIONS.forEach(([a, b]) => {
      const ptA = px(keypoints[a]);
      const ptB = px(keypoints[b]);
      const color = formState.jointColors[getJointGroup(a, b)] ?? '#888';

      ctx.beginPath();
      ctx.moveTo(ptA.x, ptA.y);
      ctx.lineTo(ptB.x, ptB.y);
      ctx.strokeStyle = color;
      ctx.lineWidth = 3;
      ctx.lineCap = 'round';
      ctx.stroke();
    });

    // Draw joint dots
    keypoints.forEach((lm, i) => {
      if (lm.visibility < 0.5) return;
      const { x, y } = px(lm);
      ctx.beginPath();
      ctx.arc(x, y, 5, 0, Math.PI * 2);
      ctx.fillStyle = formState.jointColors[getJointGroup(i)] ?? '#888';
      ctx.fill();
    });

    // Draw knee angle label
    const rKneePx = px(keypoints[26]);
    ctx.font = 'bold 14px monospace';
    ctx.fillStyle = '#fff';
    ctx.fillText(`${Math.round(formState.angles.knee)}°`, rKneePx.x + 12, rKneePx.y);

  }, [keypoints, formState]);

  return (
    <canvas
      ref={canvasRef}
      width={640}
      height={480}
      style={{ width: '100%', height: '100%', objectFit: 'cover' }}
    />
  );
}

function getJointGroup(a, b) {
  const isLeg = [23, 24, 25, 26, 27, 28, 29, 30, 31, 32].includes(a);
  const isSpine = [11, 12, 23, 24].includes(a);
  if (isLeg) return b >= 25 ? 'leftKnee' : 'rightKnee';
  if (isSpine) return 'spine';
  return null;
}
```

---

## Phase 4 — Metrics panel UI (1.5 hours)

See `FormGauge.jsx`, `CheckpointList.jsx`, `FeedbackCard.jsx` in the project structure.

Key implementation notes:
- `FormGauge` uses an SVG `<circle>` with `stroke-dasharray` to animate the score ring
- Transition the score with CSS `transition: stroke-dasharray 0.4s ease`
- Feedback text should update with a debounce of ~1.5s to avoid flickering
- Use `formState.overallScore` for the gauge and `formState.checkpoints` for the list

---

## Phase 5 — Polish (1 hour)

### Positioning guide overlay

Before tracking starts, show a silhouette outline to help the user position themselves:

```jsx
{!keypoints && (
  <div className="absolute inset-0 flex items-center justify-center">
    <div className="border-2 border-dashed border-green-400/50 rounded-full w-48 h-96 opacity-50" />
    <p className="absolute bottom-8 text-white/60 text-sm font-mono">Step back until your full body is visible</p>
  </div>
)}
```

### Visibility guard

Fade the form score when body is not fully visible:

```jsx
const isBodyVisible = formState?.valid &&
  [11, 12, 23, 24, 25, 26, 27, 28].every(i => keypoints[i].visibility > 0.6);
```

---

## Implementation checklist

### Hackathon MVP (8 hours total)
- [ ] Project scaffold (Vite + React + Tailwind)
- [ ] Camera access + permissions flow
- [ ] MediaPipe Pose initialized and running
- [ ] Canvas overlay with colored skeleton
- [ ] Squat form analyzer (knee angle + back angle + depth)
- [ ] Form score gauge (SVG circular progress)
- [ ] Checkpoint list (green/red per joint group)
- [ ] Feedback text card
- [ ] Rep counter
- [ ] Session timer

### Phase 2 additions
- [ ] Push-up analyzer
- [ ] Lunge analyzer
- [ ] Session summary screen
- [ ] Local storage for session history

### Phase 3 additions
- [ ] Streak tracking
- [ ] Side-by-side comparison (recorded vs live)
- [ ] Export session as PDF report

# FormCheck AI — Project Overview

## What it is

FormCheck AI is a **browser-native exercise form coach** that uses your laptop webcam and real-time pose estimation to give instant visual feedback on exercise technique — no app download, no wearable, no cloud processing required.

---

## The problem

Starting a workout without a coach leads to three failure modes:
1. **Injury** — poor mechanics load joints incorrectly (e.g., knees caving on squats)
2. **No results** — compensatory movement patterns rob the target muscle of load
3. **Invisible mistakes** — the person has no idea anything is wrong

Personal trainers solve this but cost $60–150/session. Video review is async and manual. Existing apps require iPhone LIDAR or proprietary hardware.

---

## The solution (MVP)

A single-page web app that:
- Accesses the webcam via the browser's `getUserMedia` API
- Runs **MediaPipe Pose** in-browser (WASM + WebGL) to track 33 body keypoints at ~30 FPS
- Computes key joint angles frame-by-frame using vector math
- Overlays a color-coded skeleton on a `<canvas>` element — **green** for correct joints, **red** for problem joints
- Shows a live **form score**, per-checkpoint breakdown, and natural-language coaching cues
- Counts reps automatically by detecting squat depth crossings

Zero data ever leaves the device.

---

## MVP feature set

| Feature | Status |
|---|---|
| Webcam access + live video feed | ✅ Core |
| MediaPipe Pose 33-keypoint tracking | ✅ Core |
| Squat form analysis (knee angle, back angle, depth) | ✅ Core |
| Push-up analysis (chest depth, plank alignment) | ✅ Core |
| Lunge analysis (dual knee angle, spine alignment) | ✅ Core |
| Color-coded skeleton overlay (green/red/amber joints) | ✅ Core |
| Form score (0–100) + checkpoint breakdown | ✅ Core |
| Automatic rep counting | ✅ Core |
| Real-time coaching text | ✅ Core |
| Audio synthesis cues (Web Audio API) | ✅ Core |
| Session history & SVG progress charts (localStorage) | ✅ Core |
| Multi-person tracking | 🔜 Phase 3 |

---

## Tech stack

```
Frontend framework    React 18 + Vite
Pose estimation       MediaPipe Pose (WASM/WebGL, runs in-browser)
Rendering overlay     HTML5 Canvas 2D API
State management      Zustand (lightweight, no boilerplate)
Styling               Tailwind CSS + CSS custom properties
Build tool            Vite 5
Hosting               Netlify / Vercel (static deploy, no server needed)
```

**Key constraint:** Everything runs client-side. The MediaPipe WASM bundle (~8 MB) downloads once and is then cached. No backend server is required or used.

---

## User journey (MVP)

```
1. User opens browser → landing page loads
2. Clicks "Start session" → selects exercise (Squat)
3. Grants camera permission
4. Positions themselves in frame (guided by skeleton outline)
5. Performs exercise → sees real-time skeleton overlay
   - Green joints = correct mechanics
   - Red joints = problem detected
   - Text cue updates every 2 seconds
6. Rep counter increments automatically
7. After set: sees summary (reps, avg form score, top issues)
```

---

## Why it wins at a hackathon

- **Live demo-able** — runs in any modern browser, no install, judges see it work in 30 seconds
- **Genuinely useful** — solves a real, relatable problem everyone in the room has faced
- **Tech credibility** — WASM pose estimation in the browser is non-trivial and impressive
- **Story arc** — "a personal trainer in your browser for free" is an instantly understandable pitch

---

## Project structure

```
formcheck-ai/
├── docs/                     # Guides and user documentation
│   ├── developer-guide.md    # Guide for adding exercises and system architecture
│   └── user-guide.md         # Guide for camera setup, lighting, and HUD definitions
├── src/
│   ├── components/
│   │   ├── App.jsx            # Top Navigation, footer, and landing pages
│   │   ├── Dashboard.jsx      # Stats dashboard, exercise selectors, history log, SVG chart
│   │   ├── AnalyzeScreen.jsx  # Live evaluation page orchestrator
│   │   ├── CameraFeed.jsx     # MediaStream camera access layer
│   │   ├── CanvasOverlay.jsx  # Canvas drawing layer for skeleton overlays
│   │   ├── FormGauge.jsx      # Live circular score gauge (SVG)
│   │   ├── CheckpointList.jsx # Parameter status checklist
│   │   ├── FeedbackCard.jsx   # coaching cues card
│   │   └── SummaryModal.jsx   # Workout completion summary and save flow
│   ├── lib/
│   │   ├── poseEstimator.js   # MediaPipe Pose loader and framework hook
│   │   ├── angleUtils.js      # Vector algebra, EMA smoothing filters
│   │   ├── squatAnalyzer.js   # Squats checklist scoring and joint mapping
│   │   ├── pushupAnalyzer.js  # Push-ups checklist scoring and joint mapping
│   │   ├── lungeAnalyzer.js   # Lunges checklist scoring and joint mapping
│   │   ├── repCounter.js      # State machine-driven rep triggers
│   │   └── soundUtils.js      # Web Audio API synthesizers
│   ├── store/
│   │   └── sessionStore.js    # Zustand store (reps, score, history logs)
│   ├── App.jsx
│   ├── main.jsx
│   └── index.css              # Custom Tailwind variables and theme config
├── index.html
├── vite.config.js
└── package.json
```

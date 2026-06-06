# FormCheck AI — In-Browser Exercise Form Coach

FormCheck AI is a **browser-native workout form coach** that uses your webcam and client-side pose estimation to deliver real-time visual correction on exercise techniques — with zero data ever leaving your device.

The interface is built using a **warm editorial design language** (cream canvas, slab-serif typography, and navy surfaces) to provide a premium, humanist alternative to standard tech-heavy fitness trackers.

---

## Key Features

- 🏋️‍♂️ **Multi-Exercise Tracking**: Built-in support for **Squats**, **Lunges**, and **Push-ups**.
- 🤖 **Local ML Inference**: Runs Google MediaPipe Pose (WASM + WebGL) in-browser at ~30 FPS.
- 📐 **Vector Geometry**: Calculates dynamic joint angles (knee flexion, elbow flexion, body plank line) frame-by-frame.
- 🎨 **Skeletal HUD Overlay**: Interactive HTML5 Canvas overlay displaying color-coded bone connections (Green = Excellent, Amber = Borderline, Red = Action Required).
- 🔊 **Web Audio Synthesizer**: Uses native audio oscillators to chirp success chimes on good reps (Form Score $\ge 75$) or warning tones on poor reps, eliminating the need for sound file assets.
- 📊 **Progress Trends**: Interactive SVG line charts tracking session history in local storage.

---

## Documentation Index

The following project documents cover all aspects of development and setup:

| Document | Purpose | Key Contents |
|---|---|---|
| 📖 [Overview](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/overview.md) | High-level project summary | MVP status table, tech stack, and user journey. |
| 🏗️ [System Architecture](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/architecture.md) | Component blueprints & data flow | React tree, MediaPipe callback pipeline, and state variables. |
| 🛠️ [Implementation Guide](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/implementation.md) | Phase-by-phase development log | Hackathon roadmap, file setups, and testing checklists. |
| 📐 [AI & Pose Context](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/ai-context.md) | Model & mathematics reference | Landmark indices, joint angle vector formulas, and squat thresholds. |
| 💻 [Developer Guide](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/docs/developer-guide.md) | Core developer guide | Code patterns, EMA filters, and a step-by-step tutorial on adding new exercises. |
| 📋 [API & Code Reference](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/docs/api-reference.md) | Detailed API signatures | Parameters, state structures, interfaces, and audio cues. |
| 🧍‍♂️ [User & Setup Guide](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/docs/user-guide.md) | Practical camera setup guide | Camera height, lighting rules, clothing guides, and HUD overlays. |
| 🎨 [Design Specifications](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/DESIGN(1).md) | Visual design blueprint | Base colors (cream/coral/navy), typography scales, and responsive menus. |

---

## Technical Architecture & Flow

```
┌───────────────────────────────────────────────────────────────────────┐
│                          Browser Context (Offline)                    │
│                                                                       │
│  ┌────────────┐     ┌────────────────┐     ┌─────────────────────┐    │
│  │   Webcam   │ ──▶ │ MediaPipe Pose │ ──▶ │    Form Analyzer    │    │
│  │  (30 FPS)  │     │ (WASM / GPU)   │     │ (Vector Geometry)   │    │
│  └────────────┘     └────────────────┘     └──────────┬──────────┘    │
│                            33 Keypoints               │               │
│                            [x, y, z, vis]             ▼               │
│                                            ┌─────────────────────┐    │
│                                            │  Zustand State Store│    │
│                                            └──────────┬──────────┘    │
│                                                       │ FormState     │
│                                                       ▼               │
│  ┌────────────────────────────────────────────────────────────────┐   │
│  │                        React UI Layer                          │   │
│  │                                                                │   │
│  │  ┌─────────────┐   ┌──────────────┐   ┌─────────────────────┐  │   │
│  │  │ Canvas HUD  │   │ Form Gauge & │   │    Feedback Card    │  │   │
│  │  │ (Skeleton)  │   │ Checkpoints  │   │ (Coaching Cues/Tones)│  │   │
│  │  └─────────────┘   └──────────────┘   └─────────────────────┘  │   │
│  └────────────────────────────────────────────────────────────────┘   │
└───────────────────────────────────────────────────────────────────────┘
```

---

## Quick Start & Installation

Ensure you have [Node.js](https://nodejs.org/) installed (v18+ recommended).

### 1. Install Dependencies
```bash
npm install
```

### 2. Start Dev Server
```bash
npm run dev
```

The application will launch locally at `http://localhost:5173/`.

### 3. Build for Production
To bundle the static assets for deployment:
```bash
npm run build
npm run preview
```

---

## Technology Stack

- **Core**: React 19, Vite 8
- **Pose Estimation**: Google MediaPipe Pose (`@mediapipe/pose`, `@mediapipe/camera_utils`)
- **Graphics**: HTML5 Canvas 2D API (Mirrored skeletal overlay)
- **Audio synthesis**: HTML5 Web Audio API
- **State Management**: Zustand
- **Styling**: Tailwind CSS v4 (Custom color variables matching design spec)

---

## Premium Design System (Claude-like Aesthetic)

The project implements a humanist "editorial" visual layout that avoids clinical, sci-fi styles:
- **Canvas (`#faf9f5`)**: Warm, tinted cream base surface.
- **Ink (`#141413`)**: Dark charcoal text (never pure black) for readable running body copy.
- **Primary Coral (`#cc785c`)**: Signature highlight color for primary CTAs and active skeleton indicators.
- **Surface Dark (`#181715`)**: Deep charcoal-navy used for code surfaces, product mockup blocks, and the footer.
- **Typography**: Display headlines run a slab-serif stack (`"Cormorant Garamond", Garamond, Georgia, serif`) with negative tracking, while controls and body run `"Inter"`.

For details on styling custom components, see [DESIGN(1).md](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/DESIGN(1).md).

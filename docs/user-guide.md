# FormCheck AI — User & Setup Guide

Get the most out of FormCheck AI! Since the pose estimation models run entirely inside your browser using client-side computer vision (WebAssembly + WebGL), proper camera setup, lighting, and placement are essential to get the most accurate, real-time coaching feedback.

---

## 1. Camera Placement & Framing

For the ML models to track your joints accurately, the camera needs a clear, unobstructed line of sight to your body.

### General Framing Rules
- **Full Body Visibility**: Step back until your entire body is in the frame. Your head, shoulders, hips, knees, and ankles must all be visible to the camera.
- **Silhouette Overlay Guide**: When starting a session, position yourself so your body fits inside the dashed silhouette guide displayed on screen. Once the tracking locks on, you will hear a **calibration click sound** and the HUD indicators will fade in.
- **Camera Height**: 
  - Place your laptop or phone on a stable surface (like a chair, table, or desk) about **hip to chest height**.
  - Avoid putting the camera directly on the floor pointing upwards, as this distorts the perspective and introduces joint angle calculation skew.

### Exercise-Specific Positions

| Exercise | Ideal Camera Position | Rationale |
|---|---|---|
| **Squats** | **Profile / Side-on View** (45° to 90° angle) | Allows the coach to measure hip depth (whether hips go parallel to knees) and back lean angle correctly. |
| **Push-ups** | **Profile / Side-on View** (parallel to your mat) | Essential for evaluating body alignment (plank posture) and chest-to-ground depth. |
| **Lunges** | **Profile / Side-on View** | Needed to verify that both front and back knees flex to roughly 90 degrees and torso remains upright. |

---

## 2. Environment & Lighting

Since pose estimation relies on pixel analysis, good contrast between you and your surroundings improves joint keypoint stability.

- **Lighting**: Bright, even room lighting is best. Avoid strong backlighting (e.g. standing directly in front of a bright window or lamp pointing at the camera). This silhouettes your body and makes it hard for the model to detect joints.
- **Contrast**: Stand against a relatively plain background. Busy backgrounds (e.g., cluttered rooms, moving pets, or patterned wallpaper) can cause the pose tracker to jitter.
- **Clothing**:
  - Wear **form-fitting** athletic clothing if possible. Baggy shirts or loose sweatpants obscure your actual joints (hips and knees), making angle calculation less precise.
  - Choose clothes that contrast in color with your background (e.g., don't wear a dark shirt against a black wall).

---

## 3. Understanding the HUD & Feedback

The real-time interface provides multiple layers of feedback:

### Interactive Skeleton Overlay
- **Green Joints/Lines**: Correct posture and optimal joint alignment.
- **Amber Joints/Lines**: Borderline posture. Worth adjusting slightly.
- **Red Joints/Lines**: Action required. The joint is out of the safe threshold.
- **Angle Displays**: Visual labels are printed directly on the canvas near active joints (e.g., knee bend in squats, elbow bend in push-ups) to show exact angle measurements.

### HUD Widgets
- **Circular Form Gauge**: A real-time score from `0` to `100` that averages your form metrics. Keep it above `80` (Green) for optimal movement efficiency!
- **Feedback Card**: Displays immediate, actionable coaching tips (e.g., *"Excessive forward lean. Brace your core and keep your chest tall."*). It uses temporal debouncing to ensure cues remain readable and do not flicker.
- **Checkpoints List**: Displays a breakdown of each measured parameter so you know exactly which joint needs adjustment.
- **Timer & Reps Counter**: Tracks the duration of your session and counts completed reps using a physical phase state machine.

### Audio Synthesized Feedback
To keep you focused on your exercise without constantly staring at the screen, the coach provides synthesized Audio Cues using the browser's Web Audio API:
- **Calibration Click**: Fired once when your entire body is successfully tracked and the coach locks on.
- **Success Chime (High-pitch)**: Fired when you complete a high-quality rep (Form Score $\ge 75$).
- **Warning Tone (Low-pitch)**: Fired when a rep is completed with poor mechanics (Form Score $< 75$). Pay attention to the coaching cue on the next rep!

---

## 4. Privacy & Off-Line Security

> [!IMPORTANT]
> **FormCheck AI is 100% private.**
> 
> Because we use Google MediaPipe Pose compiled to WebAssembly (WASM) running via WebGL in your browser, all image frames are processed in local memory and instantly discarded.
> - No video stream is ever uploaded to a server.
> - No photos or personal data leave your device.
> - The application does not require sign-up or internet access after the initial page load.

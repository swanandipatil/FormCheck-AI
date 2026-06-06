# FormCheck AI — API & Code Reference

This document provides a detailed API and function reference for the libraries, stores, and utilities inside the FormCheck AI codebase.

---

## 1. Store Management (`src/store/`)

### [sessionStore.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/store/sessionStore.js)

Uses **Zustand** to manage application state and persists history logs in the browser's `localStorage`.

#### State Structure
- `activeScreen`: `'dashboard' | 'workout'` - Determines which primary screen is rendered in the viewport.
- `selectedExercise`: `'squat' | 'pushup' | 'lunge'` - The currently active exercise coach.
- `repCount`: `number` - Number of completed repetitions in the active session.
- `sessionStart`: `number | null` - Epoch timestamp (ms) when the active workout session was started.
- `repHistory`: `Array<{ timestamp: number, avgScore: number }>` - Roll of repetitions completed during the current active session.
- `history`: `Array<WorkoutSession>` - Persisted history log. Each `WorkoutSession` contains:
  ```typescript
  interface WorkoutSession {
    id: string;        // Unique random ID
    exercise: string;   // 'squat' | 'pushup' | 'lunge'
    reps: number;       // Final rep count
    avgScore: number;   // Average form score across all reps
    duration: number;   // Session duration in seconds
    date: string;       // Formatted local date string
  }
  ```
- `formState`: `FormState | null` - The evaluation result of the current frame.
- `keypoints`: `Array<Landmark> | null` - 33 keypoints of the current frame.

#### Actions
- `setScreen(screen: 'dashboard' | 'workout') => void`: Switches the current view screen.
- `setExercise(exercise: 'squat' | 'pushup' | 'lunge') => void`: Changes the selected workout.
- `startSession() => void`: Resets the active session metrics (`repCount = 0`, `repHistory = []`) and stamps `sessionStart`.
- `incrementRep(score: number) => void`: Increments the current session's rep count and adds the rep score to `repHistory`.
- `updateFrame(formState: FormState, keypoints: Array<Landmark>) => void`: Updates the frame-by-frame HUD states.
- `saveSession(duration: number) => void`: Aggregates the completed session, appends it to `history` (storing to `localStorage`), and returns to the dashboard.
- `discardSession() => void`: Aborts the current session and returns to the dashboard without saving.
- `clearHistory() => void`: Purges the history array and clears local storage records.

---

## 2. Mathematical Utilities (`src/lib/angleUtils.js`)

### [angleUtils.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/angleUtils.js)

Provides pure functions for coordinates algebra.

#### `getAngle(A, B, C)`
Calculates the angle formed at joint vertex `B` between points `A` and `C`.
* **Arguments**:
  - `A`: `{ x: number, y: number }` - Vector source point (e.g. shoulder).
  - `B`: `{ x: number, y: number }` - Joint vertex point (e.g. elbow).
  - `C`: `{ x: number, y: number }` - Vector terminal point (e.g. wrist).
* **Returns**: `number` - Angle in degrees (range `[0, 180]`).

#### `getDistance(A, B)`
Calculates the Euclidean distance between two points in normalized 2D space.
* **Arguments**:
  - `A`, `B`: `{ x: number, y: number }`
* **Returns**: `number` - Straight-line distance.

#### `getMidpoint(A, B)`
Calculates the midpoint coordinate between two points (often used to locate the center of the spine midline between the two shoulders or two hips).
* **Arguments**:
  - `A`, `B`: `{ x: number, y: number }`
* **Returns**: `{ x: number, y: number }` - Midpoint coordinate.

#### `smoothLandmarks(currLandmarks, prevLandmarks, alpha)`
Applies an Exponential Moving Average (EMA) smoothing factor to keypoint coordinates to mitigate camera frame noise.
* **Arguments**:
  - `currLandmarks`: `Array<Landmark>` - Keypoints returned in the latest frame.
  - `prevLandmarks`: `Array<Landmark> | null` - Smoothed keypoints from the previous frame.
  - `alpha`: `number` (Default: `0.55`) - Smoothing coefficient. Higher values weigh previous positions more, reducing jitter but increasing latency.
* **Returns**: `Array<Landmark>` - Smoothed landmark array.

---

## 3. Form Rules Analyzers (`src/lib/`)

Each analyzer conforms to the same interface:
```typescript
interface FormState {
  valid: boolean;                       // False if needed landmarks are obscured
  phase?: string;                       // Active rep state ('standing' | 'descending' | etc.)
  angles?: Record<string, number>;      // Key computed joint angles in degrees
  checkpoints?: Record<string, Checkpoint>; // Per-joint score breakdowns
  overallScore?: number;                // Aggregated frame score [0, 100]
  jointColors?: Record<string, string>; // Hex colors for canvas lines mapping
  feedbackMessage?: string;             // Active debounced coaching cue text
}

interface Checkpoint {
  score: number;       // Normalized status score [0.0, 1.0]
  label: string;       // Human-readable title
  value?: string;      // Formatted angle or value text
  angle?: number;
  raw?: number;
}
```

### [squatAnalyzer.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/squatAnalyzer.js)
Evaluates squat performance.
* **Function**: `analyzeSquat(landmarks: Array<Landmark>, phase: string) => FormState`
* **Monitored Parameters**:
  - Knee joint flex angle (Ideal: $70^\circ \text{ to } 100^\circ$ at bottom).
  - Spine inclination lean (Ideal: $<40^\circ$ forward tilt relative to vertical).
  - Knee forward travel (Ideal: knee x-coordinate does not exceed toe x-coordinate by $>0.06$).
  - Squat depth (Ideal: hip y-coordinate sits parallel or below knee midpoint level).

### [pushupAnalyzer.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/pushupAnalyzer.js)
Evaluates push-up performance.
* **Function**: `analyzePushup(landmarks: Array<Landmark>, phase: string) => FormState`
* **Monitored Parameters**:
  - Elbow flexion (Ideal: $70^\circ \text{ to } 100^\circ$ at bottom, $>145^\circ$ when arms are fully locked).
  - Body plank straight line (Ideal: shoulder-hip-ankle alignment within $160^\circ \text{ to } 180^\circ$).

### [lungeAnalyzer.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/lungeAnalyzer.js)
Evaluates lunge performance.
* **Function**: `analyzeLunge(landmarks: Array<Landmark>, phase: string) => FormState`
* **Monitored Parameters**:
  - Left & Right knee flexions (Ideal: both knees bend to $\sim 90^\circ$ ($80^\circ \text{ to } 105^\circ$) at depth).
  - Torso alignment (Ideal: vertical spine lean $<15^\circ$ from vertical).

---

## 4. Repetition Detection state machine (`src/lib/repCounter.js`)

### [repCounter.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/repCounter.js)

Creates a closure-based state machine checking joint angle thresholds to detect reps.

#### `createRepCounter(exerciseType)`
Instantiates and configures a rep counter state machine.
* **Arguments**:
  - `exerciseType`: `'squat' | 'pushup' | 'lunge'`
* **Returns**: `(angleValue: number, currentScore: number) => RepResult`
  - The returned function is invoked on every frame.
  - `angleValue`: The core joint angle (e.g. knee for squats, elbow for push-ups).
  - `currentScore`: The overall frame score.
  - `RepResult`:
    ```typescript
    interface RepResult {
      phase: 'standing' | 'descending' | 'bottom' | 'ascending';
      repCount: number;        // Total completed reps
      lastRepScore: number;    // Average form score of the last completed rep
      justCompleted: boolean;  // True on the single frame when a rep finishes
    }
    ```

---

## 5. Web Audio Synthesis (`src/lib/soundUtils.js`)

### [soundUtils.js](file:///home/deu/CodingRepos/WorkoutFormCheck-AI/src/lib/soundUtils.js)

Synthesizes audio feedback. Avoids loading static audio assets over the network.

#### `playSuccessChime()`
Generates a double-note chime (D5 $\rightarrow$ A5, then A5 $\rightarrow$ D6) using a sine oscillator over $0.22$ seconds. Fired when a rep is completed with a score $\ge 75$.

#### `playWarningTone()`
Generates a downward-bending tone (A3 $\rightarrow$ 180Hz) using a triangle oscillator over $0.35$ seconds. Fired when a rep is completed with a score $< 75$.

#### `playCalibrationBeep()`
Generates a very short high-frequency beep (B5) using a sine oscillator over $0.06$ seconds. Fired when the pose tracker successfully locks onto the user's full body.

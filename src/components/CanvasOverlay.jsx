import { useEffect, useRef } from 'react';

// MediaPipe Pose connections (pairs of landmark indices)
const CONNECTIONS = [
  // Arms
  [11, 13], [13, 15],
  [12, 14], [14, 16],
  // Torso
  [11, 12], [23, 24],
  [11, 23], [12, 24],
  // Legs
  [23, 25], [25, 27],
  [24, 26], [26, 28],
  // Feet
  [27, 31], [28, 32],
  [27, 29], [28, 30],
  [29, 31], [30, 32]
];

export function CanvasOverlay({ videoRef, keypoints, formState, exerciseType }) {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || !videoRef.current) return;

    const ctx = canvas.getContext('2d');
    const { width: W, height: H } = canvas;

    // Clear canvas
    ctx.clearRect(0, 0, W, H);

    // 1. Draw mirrored raw video frame onto canvas
    ctx.save();
    ctx.scale(-1, 1);
    ctx.drawImage(videoRef.current, -W, 0, W, H);
    ctx.restore();

    // If keypoints and formState are not available, skip drawing skeleton
    if (!keypoints || !formState) return;

    // Helper: translate normalized coord [0..1] to mirrored pixel coordinate
    const px = (lm) => {
      if (!lm) return { x: 0, y: 0 };
      return { x: (1 - lm.x) * W, y: lm.y * H };
    };

    // Helper: Determine connection color based on analyzer output
    const getJointColor = (a, b) => {
      const colors = formState.jointColors || {};
      
      if (exerciseType === 'squat') {
        const isLeg = [23, 24, 25, 26, 27, 28].includes(a) || [23, 24, 25, 26, 27, 28].includes(b);
        const isSpine = [11, 12, 23, 24].includes(a) && [11, 12, 23, 24].includes(b);
        if (isLeg) {
          return a >= 25 || b >= 25 ? (colors.leftKnee || '#8e8b82') : (colors.rightKnee || '#8e8b82');
        }
        if (isSpine) return colors.spine || '#8e8b82';
      } else if (exerciseType === 'pushup') {
        const isArm = [11, 12, 13, 14, 15, 16].includes(a) || [11, 12, 13, 14, 15, 16].includes(b);
        const isPlank = [11, 12, 23, 24, 27, 28].includes(a) || [11, 12, 23, 24, 27, 28].includes(b);
        if (isArm) return colors.leftElbow || colors.rightElbow || '#8e8b82';
        if (isPlank) return colors.spine || colors.hip || '#8e8b82';
      } else if (exerciseType === 'lunge') {
        const isLeftLeg = [23, 25, 27].includes(a) || [23, 25, 27].includes(b);
        const isRightLeg = [24, 26, 28].includes(a) || [24, 26, 28].includes(b);
        const isSpine = [11, 12, 23, 24].includes(a);
        if (isLeftLeg) return colors.leftKnee || '#8e8b82';
        if (isRightLeg) return colors.rightKnee || '#8e8b82';
        if (isSpine) return colors.spine || '#8e8b82';
      }

      return 'rgba(239, 233, 222, 0.35)'; // Neutral soft skeleton
    };

    // 2. Draw connections (Bones)
    CONNECTIONS.forEach(([a, b]) => {
      const lmA = keypoints[a];
      const lmB = keypoints[b];

      if (!lmA || !lmB || lmA.visibility < 0.45 || lmB.visibility < 0.45) return;

      const ptA = px(lmA);
      const ptB = px(lmB);
      const color = getJointColor(a, b);

      ctx.save();
      ctx.beginPath();
      ctx.moveTo(ptA.x, ptA.y);
      ctx.lineTo(ptB.x, ptB.y);
      ctx.strokeStyle = color;
      ctx.lineWidth = 4;
      ctx.lineCap = 'round';
      
      // Glowing outlines
      ctx.shadowColor = color;
      ctx.shadowBlur = 8;
      
      ctx.stroke();
      ctx.restore();
    });

    // 3. Draw joint dots & error warnings
    keypoints.forEach((lm, i) => {
      const keyJoints = [11, 12, 13, 14, 15, 16, 23, 24, 25, 26, 27, 28];
      if (!keyJoints.includes(i) || lm.visibility < 0.45) return;

      const { x, y } = px(lm);
      const colors = formState.jointColors || {};
      
      let color = '#efe9de'; // Default cream
      let score = 1.0;

      if (exerciseType === 'squat') {
        if ([25, 26].includes(i)) {
          color = colors.leftKnee || '#efe9de';
          score = formState.checkpoints.kneeAlignment?.score || 1.0;
        } else if ([23, 24].includes(i)) {
          color = colors.hip || '#efe9de';
        } else if ([11, 12].includes(i)) {
          color = colors.spine || '#efe9de';
          score = formState.checkpoints.backPosture?.score || 1.0;
        }
      } else if (exerciseType === 'pushup') {
        if ([13, 14].includes(i)) {
          color = colors.leftElbow || '#efe9de';
          score = formState.checkpoints.elbowFlex?.score || 1.0;
        } else if ([23, 24].includes(i)) {
          color = colors.hip || '#efe9de';
          score = formState.checkpoints.plankLine?.score || 1.0;
        }
      } else if (exerciseType === 'lunge') {
        if (i === 25) {
          color = colors.leftKnee || '#efe9de';
          score = formState.checkpoints.leftKneeFlex?.score || 1.0;
        }
        if (i === 26) {
          color = colors.rightKnee || '#efe9de';
          score = formState.checkpoints.rightKneeFlex?.score || 1.0;
        }
        if ([11, 12, 23, 24].includes(i)) {
          color = colors.spine || '#efe9de';
          score = formState.checkpoints.backPosture?.score || 1.0;
        }
      }

      ctx.save();
      // Draw warning pulse if joint score is very low
      if (score < 0.5) {
        ctx.beginPath();
        ctx.arc(x, y, 14 + Math.sin(Date.now() / 100) * 3, 0, Math.PI * 2);
        ctx.strokeStyle = 'rgba(198, 69, 69, 0.45)';
        ctx.lineWidth = 2;
        ctx.stroke();
      }

      ctx.beginPath();
      ctx.arc(x, y, 6, 0, Math.PI * 2);
      ctx.fillStyle = color;
      ctx.lineWidth = 2;
      ctx.strokeStyle = '#faf9f5';
      ctx.shadowColor = color;
      ctx.shadowBlur = 10;
      ctx.fill();
      ctx.stroke();
      ctx.restore();
    });

    // 4. Draw Custom Interactive Form Guidelines
    ctx.save();
    ctx.lineWidth = 1.5;
    ctx.setLineDash([5, 5]);

    if (exerciseType === 'squat' && keypoints[25] && keypoints[26] && keypoints[23] && keypoints[24]) {
      // Calculate average knee y-height
      const kneeHeight = px(getMidpoint(keypoints[25], keypoints[26])).y;
      
      // Draw Squat Target Depth line at knee height
      ctx.strokeStyle = 'rgba(93, 184, 114, 0.6)'; // Success Green
      ctx.beginPath();
      ctx.moveTo(30, kneeHeight);
      ctx.lineTo(W - 30, kneeHeight);
      ctx.stroke();

      ctx.font = 'bold 9px "JetBrains Mono", monospace';
      ctx.fillStyle = '#5db872';
      ctx.fillText('TARGET DEPTH (HIP LEVEL)', 35, kneeHeight - 6);

      // Draw current hip height line
      const hipHeight = px(getMidpoint(keypoints[23], keypoints[24])).y;
      ctx.strokeStyle = formState.checkpoints.squatDepth?.score >= 0.8 ? 'rgba(93, 184, 114, 0.5)' : 'rgba(198, 69, 69, 0.5)';
      ctx.beginPath();
      ctx.moveTo(30, hipHeight);
      ctx.lineTo(W - 30, hipHeight);
      ctx.stroke();

      ctx.fillStyle = formState.checkpoints.squatDepth?.score >= 0.8 ? '#5db872' : '#c64545';
      ctx.fillText('CURRENT HIP LEVEL', 35, hipHeight - 6);
    } else if (exerciseType === 'pushup' && keypoints[11] && keypoints[12] && keypoints[27] && keypoints[28]) {
      // Draw target plank baseline line (shoulder to ankle)
      const sh = px(getMidpoint(keypoints[11], keypoints[12]));
      const ank = px(getMidpoint(keypoints[27], keypoints[28]));

      ctx.strokeStyle = 'rgba(232, 165, 90, 0.45)'; // Amber
      ctx.beginPath();
      ctx.moveTo(sh.x, sh.y);
      ctx.lineTo(ank.x, ank.y);
      ctx.stroke();
      
      ctx.font = 'bold 9px "JetBrains Mono", monospace';
      ctx.fillStyle = '#e8a55a';
      ctx.fillText('PLANK ALIGNMENT LINE', Math.min(sh.x, ank.x) + 10, (sh.y + ank.y) / 2 - 6);
    }
    ctx.restore();

    // 5. Draw Angle Text Overlays
    ctx.save();
    ctx.font = 'bold 12px "JetBrains Mono", monospace';
    ctx.fillStyle = '#faf9f5';
    ctx.shadowColor = '#141413';
    ctx.shadowBlur = 4;

    if (exerciseType === 'squat' && keypoints[26] && keypoints[26].visibility > 0.5) {
      const kneePos = px(keypoints[26]);
      ctx.fillText(`${Math.round(formState.angles.knee)}°`, kneePos.x + 14, kneePos.y + 4);
      
      if (keypoints[24] && keypoints[24].visibility > 0.5) {
        const hipPos = px(keypoints[24]);
        ctx.fillText(`Lean: ${Math.round(formState.angles.back)}°`, hipPos.x + 14, hipPos.y + 4);
      }
    } else if (exerciseType === 'pushup' && keypoints[14] && keypoints[14].visibility > 0.5) {
      const elbowPos = px(keypoints[14]);
      ctx.fillText(`${Math.round(formState.angles.elbow)}°`, elbowPos.x + 14, elbowPos.y + 4);
      
      if (keypoints[24] && keypoints[24].visibility > 0.5) {
        const hipPos = px(keypoints[24]);
        ctx.fillText(`Plank: ${Math.round(formState.angles.plank)}°`, hipPos.x + 14, hipPos.y + 4);
      }
    } else if (exerciseType === 'lunge') {
      if (keypoints[25] && keypoints[25].visibility > 0.5) {
        const lKneePos = px(keypoints[25]);
        ctx.fillText(`L: ${Math.round(formState.angles.leftKnee)}°`, lKneePos.x - 45, lKneePos.y + 4);
      }
      if (keypoints[26] && keypoints[26].visibility > 0.5) {
        const rKneePos = px(keypoints[26]);
        ctx.fillText(`R: ${Math.round(formState.angles.rightKnee)}°`, rKneePos.x + 14, rKneePos.y + 4);
      }
    }
    ctx.restore();

  }, [keypoints, formState, exerciseType, videoRef]);

  // Helper midpoint calculation
  function getMidpoint(A, B) {
    if (!A || !B) return { x: 0, y: 0 };
    return { x: (A.x + B.x) / 2, y: (A.y + B.y) / 2 };
  }

  // Determine if body landmarks are visible enough
  const isConfident = keypoints && 
    [11, 12, 23, 24, 25, 26, 27, 28].every(i => keypoints[i] && keypoints[i].visibility > 0.5);

  return (
    <div className="relative w-full h-full rounded-2xl overflow-hidden border border-hairline-soft/10 bg-surface-dark select-none aspect-[4/3] max-w-2xl mx-auto shadow-2xl">
      <canvas
        ref={canvasRef}
        width={640}
        height={480}
        className="w-full h-full object-cover"
      />
      
      {/* Position silhouette overlay if not confident/tracking yet */}
      {!isConfident && (
        <div className="absolute inset-0 flex flex-col items-center justify-center bg-surface-dark/65 backdrop-blur-[2px] transition-all duration-300">
          <div className="border-3 border-dashed border-primary/50 rounded-[45px] w-52 h-88 opacity-80 animate-pulse flex items-center justify-center bg-surface-dark-soft/20">
            <svg width="110" height="210" viewBox="0 0 100 200" className="text-primary/75 fill-none stroke-current" strokeWidth="2.5">
              {/* Head */}
              <circle cx="50" cy="30" r="16" />
              {/* Spine */}
              <line x1="50" y1="46" x2="50" y2="120" />
              {/* Shoulders */}
              <line x1="25" y1="55" x2="75" y2="55" />
              {/* Arms */}
              <line x1="25" y1="55" x2="20" y2="100" />
              <line x1="75" y1="55" x2="80" y2="100" />
              {/* Hips */}
              <line x1="35" y1="120" x2="65" y2="120" />
              {/* Legs */}
              <line x1="35" y1="120" x2="35" y2="180" />
              <line x1="65" y1="120" x2="65" y2="180" />
            </svg>
          </div>
          <p className="mt-8 text-on-dark font-display text-xl tracking-wider bg-surface-dark/90 px-6 py-3 rounded-xl border border-hairline-soft/15 max-w-sm text-center shadow-xl backdrop-blur-md">
            Step back until your entire body is visible in the frame
          </p>
        </div>
      )}

      {/* Glassmorphic Frame Status HUD */}
      {isConfident && formState && formState.valid && (
        <div className="absolute top-4 left-4 flex items-center gap-2.5 bg-surface-dark/80 backdrop-blur-md border border-hairline-soft/15 px-4 py-2 rounded-full shadow-lg">
          <span className="w-2.5 h-2.5 rounded-full bg-success animate-ping" />
          <span className="w-2.5 h-2.5 rounded-full bg-success absolute" />
          <span className="text-on-dark text-xs font-mono uppercase tracking-widest pl-2">
            Live Coach: {formState.phase ? formState.phase : 'Detecting'}
          </span>
        </div>
      )}
    </div>
  );
}

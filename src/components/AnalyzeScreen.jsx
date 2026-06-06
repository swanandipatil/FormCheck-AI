import { useEffect, useRef, useState } from 'react';
import { CameraFeed } from './CameraFeed';
import { CanvasOverlay } from './CanvasOverlay';
import { initPoseEstimator } from '../lib/poseEstimator';
import { analyzeSquat } from '../lib/squatAnalyzer';
import { analyzePushup } from '../lib/pushupAnalyzer';
import { analyzeLunge } from '../lib/lungeAnalyzer';
import { createRepCounter } from '../lib/repCounter';
import { useSessionStore } from '../store/sessionStore';
import { FormGauge } from './FormGauge';
import { CheckpointList } from './CheckpointList';
import { FeedbackCard } from './FeedbackCard';
import { SummaryModal } from './SummaryModal';
import { smoothLandmarks } from '../lib/angleUtils';
import { playSuccessChime, playWarningTone, playCalibrationBeep } from '../lib/soundUtils';

export function AnalyzeScreen() {
  const { 
    selectedExercise, 
    repCount, 
    updateFrame, 
    incrementRep, 
    saveSession, 
    discardSession 
  } = useSessionStore();

  const videoRef = useRef(null);
  const estimatorRef = useRef(null);
  const repCounterRef = useRef(null);
  
  // Ref to track async sessions
  const sessionIdRef = useRef(0);
  
  // Refs for tracking stabilization & feedback debouncing
  const prevLandmarksRef = useRef(null);
  const feedbackHistoryRef = useRef([]);
  const wasConfidentRef = useRef(false);

  // Local screen states
  const [formState, setFormState] = useState(null);
  const [keypoints, setKeypoints] = useState(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');
  const [isCameraStreaming, setIsCameraStreaming] = useState(false);
  const [elapsedTime, setElapsedTime] = useState(0);
  const [showSummary, setShowSummary] = useState(false);
  const [facingMode, setFacingMode] = useState('user'); // 'user' | 'environment'

  // Initialize rep counter and reset history when selectedExercise or facingMode changes
  useEffect(() => {
    repCounterRef.current = createRepCounter(selectedExercise);
    wasConfidentRef.current = false;
    prevLandmarksRef.current = null;
    feedbackHistoryRef.current = [];
  }, [selectedExercise, facingMode]);

  // Elapsed time timer
  useEffect(() => {
    let interval = null;
    if (isCameraStreaming && !showSummary) {
      interval = setInterval(() => {
        setElapsedTime(prev => prev + 1);
      }, 1000);
    }
    return () => {
      if (interval) clearInterval(interval);
    };
  }, [isCameraStreaming, showSummary]);

  // Safely stop pose estimator and camera helper
  const stopEstimator = () => {
    if (estimatorRef.current) {
      const { camera, pose } = estimatorRef.current;
      if (camera) {
        try {
          camera.stop();
        } catch (e) {
          console.error("Error stopping MediaPipe camera:", e);
        }
      }
      if (pose) {
        try {
          pose.close();
        } catch (e) {
          console.error("Error closing MediaPipe pose:", e);
        }
      }
      estimatorRef.current = null;
    }
  };

  // Cleanup on unmount
  useEffect(() => {
    return () => {
      stopEstimator();
    };
  }, []);

  // Mode helper to find the most frequent coaching cue in our debounce buffer
  const getDebouncedFeedback = (newFeedback, bufferSize = 15) => {
    const history = feedbackHistoryRef.current;
    history.push(newFeedback);
    if (history.length > bufferSize) {
      history.shift();
    }

    const counts = {};
    let maxCount = 0;
    let modeFeedback = newFeedback;

    history.forEach(msg => {
      counts[msg] = (counts[msg] || 0) + 1;
      if (counts[msg] > maxCount) {
        maxCount = counts[msg];
        modeFeedback = msg;
      }
    });

    return modeFeedback;
  };

  // Callback when camera video element is ready
  async function handleVideoReady(videoEl) {
    videoRef.current = videoEl;
    setLoading(true);
    setErrorMsg('');
    setIsCameraStreaming(false);

    // Tear down any existing estimator before creating a new session
    stopEstimator();

    // Increment session ID to invalidate previous async frame loops
    const currentSession = ++sessionIdRef.current;

    try {
      const { pose, camera } = await initPoseEstimator(videoEl, (results) => {
        // Safe Guard: Check if this callback belongs to the current active session
        if (currentSession !== sessionIdRef.current) return;

        setLoading(false);
        if (!results || !results.poseLandmarks) return;

        const rawLandmarks = results.poseLandmarks;
        
        // Calibration Check: Check if body landmarks are visible
        const isConfident = rawLandmarks && 
          [11, 12, 23, 24, 25, 26, 27, 28].every(i => rawLandmarks[i] && rawLandmarks[i].visibility > 0.5);

        // Play calibration audio cue exactly once when tracking locks on
        if (isConfident && !wasConfidentRef.current) {
          playCalibrationBeep();
          wasConfidentRef.current = true;
        } else if (!isConfident && wasConfidentRef.current) {
          wasConfidentRef.current = false;
        }

        // Apply temporal Exponential Moving Average smoothing on landmarks
        const smoothed = smoothLandmarks(rawLandmarks, prevLandmarksRef.current, 0.55);
        prevLandmarksRef.current = smoothed;

        const currentPhase = repCounterRef.current ? repCounterRef.current.phase : 'standing';

        // Run rules analyzer based on chosen exercise
        let state = { valid: false };
        if (selectedExercise === 'squat') {
          state = analyzeSquat(smoothed, currentPhase);
        } else if (selectedExercise === 'pushup') {
          state = analyzePushup(smoothed, currentPhase);
        } else if (selectedExercise === 'lunge') {
          state = analyzeLunge(smoothed, currentPhase);
        }

        if (state.valid) {
          // Identify key joint angle for rep counter tick
          let keyAngle = 180;
          if (selectedExercise === 'squat') keyAngle = state.angles.knee;
          else if (selectedExercise === 'pushup') keyAngle = state.angles.elbow;
          else if (selectedExercise === 'lunge') {
            keyAngle = Math.min(state.angles.leftKnee, state.angles.rightKnee);
          }

          // Tick rep counter
          if (repCounterRef.current) {
            const repResult = repCounterRef.current(keyAngle, state.overallScore);
            state.phase = repResult.phase;
            
            if (repResult.justCompleted) {
              incrementRep(repResult.lastRepScore);
              
              // Audio synthesis feedback
              if (repResult.lastRepScore >= 75) {
                playSuccessChime();
              } else {
                playWarningTone();
              }
            }
          }

          // Apply low-pass debouncing to the coaching feedback cues
          state.feedbackMessage = getDebouncedFeedback(state.feedbackMessage);

          setKeypoints(smoothed);
          setFormState(state);
          updateFrame(state, smoothed);
          setIsCameraStreaming(true);
        }
      }, facingMode);

      estimatorRef.current = { pose, camera };
    } catch (err) {
      console.error(err);
      setErrorMsg('Failed to initialize MediaPipe pose estimator. Please check console logs.');
      setLoading(false);
    }
  }

  // Handle camera errors (e.g. permission denied)
  function handleCameraError(err) {
    console.error("Camera error:", err);
    setErrorMsg('Camera access denied or unavailable. Please grant webcam permissions to use this app.');
    setLoading(false);
  }

  // Camera flip toggle
  const handleFlipCamera = () => {
    setFacingMode(prev => prev === 'user' ? 'environment' : 'user');
  };

  // Format exercise name
  const getExerciseLabel = (ex) => {
    if (ex === 'pushup') return 'Push-up';
    if (ex === 'lunge') return 'Lunge';
    return 'Squat';
  };

  // Format elapsed timer
  const formatTime = (secs) => {
    const mins = Math.floor(secs / 60);
    const remainingSecs = secs % 60;
    return `${mins.toString().padStart(2, '0')}:${remainingSecs.toString().padStart(2, '0')}`;
  };

  const handleFinishWorkout = () => {
    stopEstimator();
    setShowSummary(true);
  };

  const onSave = () => {
    saveSession(elapsedTime);
  };

  const onDiscard = () => {
    discardSession();
  };

  // Determine if body landmarks are visible enough for HUD display
  const isConfident = keypoints && 
    [11, 12, 23, 24, 25, 26, 27, 28].every(i => keypoints[i] && keypoints[i].visibility > 0.5);

  return (
    <div className="flex flex-col lg:flex-row min-h-[calc(100vh-64px)] bg-surface-dark select-none animate-in fade-in duration-300">
      
      {/* 1. Camera Panel (Left Column) */}
      <div className="flex-1 p-6 flex flex-col justify-center items-center relative">
        <CameraFeed 
          onVideoReady={handleVideoReady} 
          onError={handleCameraError} 
          facingMode={facingMode}
        />
        
        {loading && (
          <div className="absolute inset-0 z-10 flex flex-col items-center justify-center bg-surface-dark/90 text-on-dark p-6 text-center">
            <span className="w-10 h-10 rounded-full border-4 border-primary border-t-transparent animate-spin mb-4" />
            <h3 className="font-display text-2xl font-light mb-2">Loading Pose Coach</h3>
            <p className="text-on-dark-soft text-sm max-w-xs leading-relaxed">
              Downloading Google MediaPipe WebAssembly assets (~8MB). This runs entirely in your browser.
            </p>
          </div>
        )}

        {errorMsg && (
          <div className="absolute inset-0 z-10 flex flex-col items-center justify-center bg-surface-dark text-on-dark p-6 text-center">
            <div className="bg-error/15 border border-error/45 text-error p-4 rounded-lg max-w-sm mb-6">
              <h3 className="font-sans font-bold text-lg mb-2">Camera / ML Error</h3>
              <p className="text-sm leading-relaxed">{errorMsg}</p>
            </div>
            <button 
              onClick={onDiscard}
              className="bg-surface-dark-elevated hover:bg-surface-dark-elevated/80 border border-hairline text-on-dark px-6 py-2.5 rounded-lg text-sm font-sans font-medium transition-all"
            >
              Back to Dashboard
            </button>
          </div>
        )}

        {/* Video feed overlaid with skeleton */}
        <CanvasOverlay
          videoRef={videoRef}
          keypoints={keypoints}
          formState={formState}
          exerciseType={selectedExercise}
        />

        {/* HUD Glassmorphism overlays inside the Camera Panel */}
        {isConfident && (
          <>
            {/* Top Left HUD: Flip Camera Button */}
            <button
              onClick={handleFlipCamera}
              className="absolute top-8 left-8 flex items-center gap-2 bg-surface-dark/75 hover:bg-surface-dark-elevated border border-hairline-soft/10 px-4 py-2.5 rounded-xl shadow-lg backdrop-blur-md cursor-pointer text-on-dark transition-all duration-200"
            >
              <svg width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M16.023 9.348h4.992v-.001M2.985 19.644v-4.992m0 0h4.992m-4.993 0l3.181 3.183a8.25 8.25 0 0013.803-3.7M4.031 9.865a8.25 8.25 0 0113.803-3.7l3.181 3.182m0-4.991v4.99" />
              </svg>
              <span className="text-[9px] font-mono uppercase tracking-widest font-semibold">Flip Camera</span>
            </button>

            {/* Top Right HUD: Timer */}
            <div className="absolute top-8 right-8 bg-surface-dark/75 border border-hairline-soft/10 px-4 py-2.5 rounded-xl shadow-lg backdrop-blur-md text-right min-w-[90px]">
              <span className="text-on-dark-soft text-[9px] font-mono uppercase tracking-widest block mb-0.5">Timer</span>
              <span className="font-mono text-xl text-on-dark font-medium leading-none">{formatTime(elapsedTime)}</span>
            </div>

            {/* Bottom Left HUD: Active Exercise */}
            <div className="absolute bottom-8 left-8 bg-surface-dark/75 border border-hairline-soft/10 px-4 py-2.5 rounded-xl shadow-lg backdrop-blur-md">
              <span className="text-primary text-[9px] font-mono uppercase tracking-widest block mb-0.5">Exercise</span>
              <span className="font-display text-md text-on-dark font-medium leading-none uppercase tracking-wider">{getExerciseLabel(selectedExercise)}</span>
            </div>

            {/* Bottom Right HUD: Reps Count */}
            <div className="absolute bottom-8 right-8 bg-surface-dark/75 border border-hairline-soft/10 px-5 py-3 rounded-xl shadow-lg backdrop-blur-md text-right min-w-[100px]">
              <span className="text-on-dark-soft text-[9px] font-mono uppercase tracking-widest block mb-0.5">Reps</span>
              <span className="font-mono text-3xl text-on-dark font-bold leading-none">{repCount}</span>
            </div>
          </>
        )}
      </div>

      {/* 2. Metrics Panel (Right Column / Sidebar) */}
      <div className="w-full lg:w-[420px] bg-surface-dark border-t lg:border-t-0 lg:border-l border-hairline-soft/10 p-6 flex flex-col justify-between overflow-y-auto">
        
        <div className="space-y-6">
          
          {/* Header */}
          <div className="border-b border-hairline-soft/10 pb-4">
            <span className="text-primary text-[10px] font-mono uppercase tracking-widest block mb-0.5">
              Live Evaluation
            </span>
            <h2 className="font-display text-3xl text-on-dark font-light leading-none">
              Coach Panel
            </h2>
          </div>

          {/* SVG Score Gauge */}
          <div className="flex justify-center py-4 bg-surface-dark-soft rounded-xl border border-hairline-soft/5">
            <FormGauge score={formState && formState.valid ? formState.overallScore : 0} />
          </div>

          {/* Real-time coaching message */}
          <FeedbackCard 
            message={formState && formState.valid ? formState.feedbackMessage : ''} 
            overallScore={formState && formState.valid ? formState.overallScore : 0}
          />

          {/* Form parameters checkpoints list */}
          <CheckpointList checkpoints={formState && formState.valid ? formState.checkpoints : {}} />

        </div>

        {/* Bottom controls */}
        <div className="mt-8 pt-6 border-t border-hairline-soft/10">
          
          {/* Finish Button */}
          <button
            onClick={handleFinishWorkout}
            className="w-full bg-primary hover:bg-primary-active text-on-primary font-sans font-medium text-sm py-3.5 rounded-lg shadow-lg hover:shadow-xl transition-all cursor-pointer text-center block"
          >
            Finish Workout
          </button>
        </div>

      </div>

      {/* Summary Dialog overlay */}
      {showSummary && (
        <SummaryModal 
          duration={elapsedTime}
          onSave={onSave}
          onDiscard={onDiscard}
        />
      )}

    </div>
  );
}

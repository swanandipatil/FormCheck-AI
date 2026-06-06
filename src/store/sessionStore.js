import { create } from 'zustand';

// Load past sessions from localStorage
const loadHistory = () => {
  try {
    const data = localStorage.getItem('formcheck_history');
    return data ? JSON.parse(data) : [];
  } catch (err) {
    console.error('Failed to load history:', err);
    return [];
  }
};

export const useSessionStore = create((set, get) => ({
  // Screen and Exercise states
  activeScreen: 'dashboard', // 'dashboard' | 'workout'
  selectedExercise: 'squat', // 'squat' | 'pushup' | 'lunge'

  // Current session states
  formState: null,
  keypoints: null,
  repCount: 0,
  repHistory: [], // [{ timestamp, score }]
  sessionStart: null,
  isTracking: false,

  // Global history
  history: loadHistory(),

  // Actions
  setScreen: (screen) => set({ activeScreen: screen }),
  
  setExercise: (exercise) => set({ selectedExercise: exercise }),

  startSession: () => set({ 
    sessionStart: Date.now(), 
    repCount: 0, 
    repHistory: [], 
    formState: null,
    keypoints: null,
    isTracking: true
  }),

  stopTracking: () => set({ isTracking: false }),

  updateFrame: (formState, keypoints) => set({ formState, keypoints }),

  incrementRep: (score) => set((s) => ({
    repCount: s.repCount + 1,
    repHistory: [...s.repHistory, { timestamp: Date.now(), score }],
  })),

  saveSession: (durationSeconds) => {
    const { selectedExercise, repCount, repHistory, history } = get();
    
    // Calculate average score across all reps
    const avgScore = repHistory.length > 0 
      ? Math.round(repHistory.reduce((sum, r) => sum + r.score, 0) / repHistory.length)
      : 0;

    const newSession = {
      id: Math.random().toString(36).substring(2, 9),
      exercise: selectedExercise,
      reps: repCount,
      avgScore,
      duration: durationSeconds,
      date: new Date().toLocaleDateString('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      })
    };

    const updatedHistory = [newSession, ...history];
    
    try {
      localStorage.setItem('formcheck_history', JSON.stringify(updatedHistory));
    } catch (err) {
      console.error('Failed to save history:', err);
    }

    set({ 
      history: updatedHistory, 
      repCount: 0, 
      repHistory: [], 
      formState: null,
      keypoints: null,
      sessionStart: null,
      isTracking: false,
      activeScreen: 'dashboard'
    });

    return newSession;
  },

  discardSession: () => set({
    repCount: 0, 
    repHistory: [], 
    formState: null,
    keypoints: null,
    sessionStart: null,
    isTracking: false,
    activeScreen: 'dashboard'
  }),

  clearHistory: () => {
    try {
      localStorage.removeItem('formcheck_history');
    } catch (err) {
      console.error(err);
    }
    set({ history: [] });
  }
}));

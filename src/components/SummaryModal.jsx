import { useSessionStore } from '../store/sessionStore';

export function SummaryModal({ duration, onSave, onDiscard }) {
  const { repCount, repHistory, selectedExercise } = useSessionStore();

  // Calculate average score across the session reps
  const avgScore = repHistory.length > 0
    ? Math.round(repHistory.reduce((sum, r) => sum + r.score, 0) / repHistory.length)
    : 0;

  // Format exercise name
  const formatExerciseName = (ex) => {
    if (ex === 'pushup') return 'Push-up';
    if (ex === 'lunge') return 'Lunge';
    return 'Squat';
  };

  // Format duration
  const formatTime = (secs) => {
    const mins = Math.floor(secs / 60);
    const remainingSecs = secs % 60;
    return `${mins.toString().padStart(2, '0')}:${remainingSecs.toString().padStart(2, '0')}`;
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-surface-dark/60 backdrop-blur-sm p-4">
      <div className="bg-canvas border border-hairline w-full max-w-lg rounded-xl shadow-2xl p-8 overflow-hidden select-none animate-in fade-in zoom-in-95 duration-200">
        
        {/* Header */}
        <div className="text-center mb-6">
          <span className="text-primary text-xs uppercase tracking-widest font-mono font-bold block mb-1">
            Workout Completed
          </span>
          <h2 className="font-display text-4xl text-ink font-light">
            Set Summary
          </h2>
        </div>

        {/* Stats Grid */}
        <div className="grid grid-cols-3 gap-4 mb-8">
          <div className="bg-surface-card rounded-lg p-4 text-center border border-hairline-soft">
            <span className="text-muted text-xs uppercase tracking-wider font-sans block mb-1">
              Reps
            </span>
            <span className="text-3xl font-display font-light text-ink">
              {repCount}
            </span>
          </div>

          <div className="bg-surface-card rounded-lg p-4 text-center border border-hairline-soft">
            <span className="text-muted text-xs uppercase tracking-wider font-sans block mb-1">
              Duration
            </span>
            <span className="text-2xl font-mono text-ink">
              {formatTime(duration)}
            </span>
          </div>

          <div className="bg-surface-card rounded-lg p-4 text-center border border-hairline-soft">
            <span className="text-muted text-xs uppercase tracking-wider font-sans block mb-1">
              Avg Score
            </span>
            <span 
              className="text-3xl font-display font-light transition-colors"
              style={{
                color: avgScore >= 80 ? '#5db872' : avgScore >= 50 ? '#d4a017' : '#c64545'
              }}
            >
              {avgScore}
            </span>
          </div>
        </div>

        {/* Exercise info */}
        <div className="mb-6 pb-6 border-b border-hairline-soft flex justify-between items-center text-sm font-sans">
          <span className="text-muted font-medium">Exercise:</span>
          <span className="text-ink font-semibold bg-surface-card border border-hairline-soft px-3 py-1 rounded-full uppercase tracking-wider text-xs">
            {formatExerciseName(selectedExercise)}
          </span>
        </div>

        {/* Details list */}
        {repHistory.length > 0 ? (
          <div className="mb-8 max-h-48 overflow-y-auto pr-1">
            <h4 className="text-xs font-mono uppercase tracking-widest text-muted mb-3">
              Rep History
            </h4>
            <div className="space-y-2">
              {repHistory.map((rep, index) => (
                <div 
                  key={index} 
                  className="flex items-center justify-between py-2 px-3 bg-surface-soft rounded border border-hairline-soft/40 text-sm font-mono"
                >
                  <span className="text-body font-medium">Rep {index + 1}</span>
                  <span 
                    className="font-bold"
                    style={{
                      color: rep.score >= 80 ? '#5db872' : rep.score >= 50 ? '#d4a017' : '#c64545'
                    }}
                  >
                    Score: {rep.score}
                  </span>
                </div>
              ))}
            </div>
          </div>
        ) : (
          <div className="text-center py-6 text-muted text-sm italic mb-8 bg-surface-soft rounded-lg border border-hairline-soft/45">
            No repetitions completed.
          </div>
        )}

        {/* Action Buttons */}
        <div className="flex gap-4">
          <button
            onClick={onDiscard}
            className="flex-1 bg-surface-card border border-hairline hover:bg-surface-cream-strong text-ink rounded-lg py-3 text-sm font-sans font-medium transition-all"
          >
            Discard
          </button>
          <button
            onClick={onSave}
            className="flex-1 bg-primary hover:bg-primary-active text-on-primary rounded-lg py-3 text-sm font-sans font-medium transition-all shadow-md"
          >
            Save Workout
          </button>
        </div>

      </div>
    </div>
  );
}

import { useState } from 'react';
import { useSessionStore } from '../store/sessionStore';

export function Dashboard() {
  const { history, setExercise, setScreen, startSession, clearHistory } = useSessionStore();
  const [hoveredPoint, setHoveredPoint] = useState(null);

  // Calculate aggregates
  const totalWorkouts = history.length;
  const totalReps = history.reduce((sum, h) => sum + h.reps, 0);
  const avgFormScore = totalWorkouts > 0
    ? Math.round(history.reduce((sum, h) => sum + h.avgScore, 0) / totalWorkouts)
    : 0;

  // Format exercise names
  const getExerciseName = (ex) => {
    if (ex === 'pushup') return 'Push-up';
    if (ex === 'lunge') return 'Lunge';
    return 'Squat';
  };

  // Launch session
  const selectAndStart = (ex) => {
    setExercise(ex);
    startSession();
    setScreen('workout');
  };

  // Prepare data for the SVG line chart with hover capability
  const renderTrendChart = () => {
    if (history.length < 2) return null;

    // Take up to 7 past sessions in chronological order (reverse of history array)
    const chartSessions = [...history].slice(0, 7).reverse();
    
    const width = 600;
    const height = 180;
    const padding = 30;
    const chartWidth = width - padding * 2;
    const chartHeight = height - padding * 2;

    // Map scores to coordinates
    const points = chartSessions.map((session, index) => {
      const x = padding + (index / (chartSessions.length - 1)) * chartWidth;
      // Invert Y because SVG 0,0 is top-left
      const y = padding + chartHeight - (session.avgScore / 100) * chartHeight;
      return { 
        x, 
        y, 
        score: session.avgScore,
        exercise: getExerciseName(session.exercise),
        reps: session.reps,
        date: session.date.split(',')[0]
      };
    });

    // Create SVG path string
    let pathD = `M ${points[0].x} ${points[0].y}`;
    for (let i = 1; i < points.length; i++) {
      // Draw smooth curves (simple cubic bezier midpoint smoothing)
      const p0 = points[i - 1];
      const p1 = points[i];
      const cpX1 = p0.x + (p1.x - p0.x) / 2;
      const cpY1 = p0.y;
      const cpX2 = p0.x + (p1.x - p0.x) / 2;
      const cpY2 = p1.y;
      pathD += ` C ${cpX1} ${cpY1}, ${cpX2} ${cpY2}, ${p1.x} ${p1.y}`;
    }

    // Create path for the gradient area under the curve
    const areaD = `${pathD} L ${points[points.length - 1].x} ${height - padding} L ${points[0].x} ${height - padding} Z`;

    return (
      <div className="bg-surface-card rounded-xl p-6 border border-hairline w-full mb-8 relative">
        <div className="flex justify-between items-center mb-4">
          <h3 className="text-muted text-xs uppercase tracking-widest font-mono font-medium">
            Form Score Trend (Last {chartSessions.length} Sessions)
          </h3>
          <span className="text-[10px] text-muted-soft font-mono">
            Hover points for session details
          </span>
        </div>
        
        <div className="relative w-full overflow-visible">
          <svg viewBox={`0 0 ${width} ${height}`} className="w-full overflow-visible">
            <defs>
              <linearGradient id="chartGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#cc785c" stopOpacity="0.25" />
                <stop offset="100%" stopColor="#cc785c" stopOpacity="0.00" />
              </linearGradient>
            </defs>
            
            {/* Grid lines */}
            <line x1={padding} y1={padding} x2={width - padding} y2={padding} stroke="#e6dfd8" strokeWidth="1" strokeDasharray="4 4" />
            <line x1={padding} y1={padding + chartHeight / 2} x2={width - padding} y2={padding + chartHeight / 2} stroke="#e6dfd8" strokeWidth="1" strokeDasharray="4 4" />
            <line x1={padding} y1={padding + chartHeight} x2={width - padding} y2={padding + chartHeight} stroke="#e6dfd8" strokeWidth="1" />

            {/* Score labels */}
            <text x={padding - 8} y={padding + 4} textAnchor="end" className="text-[10px] font-mono fill-muted-soft">100</text>
            <text x={padding - 8} y={padding + chartHeight / 2 + 4} textAnchor="end" className="text-[10px] font-mono fill-muted-soft">50</text>
            <text x={padding - 8} y={padding + chartHeight + 4} textAnchor="end" className="text-[10px] font-mono fill-muted-soft">0</text>

            {/* Gradient Area under Curve */}
            <path d={areaD} fill="url(#chartGrad)" />

            {/* Score Line */}
            <path d={pathD} fill="none" stroke="#cc785c" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" />

            {/* Data Points */}
            {points.map((pt, i) => (
              <g key={i}>
                <circle cx={pt.x} cy={pt.y} r="5" fill="#faf9f5" stroke="#cc785c" strokeWidth="2.5" />
                <circle 
                  cx={pt.x} 
                  cy={pt.y} 
                  r="14" 
                  fill="transparent" 
                  className="cursor-pointer"
                  onMouseEnter={() => setHoveredPoint(pt)}
                  onMouseLeave={() => setHoveredPoint(null)}
                />
                {/* Date sub-label below x-axis */}
                <text 
                  x={pt.x} 
                  y={height - 10} 
                  textAnchor="middle" 
                  className="text-[9px] font-mono fill-muted"
                >
                  {pt.date}
                </text>
              </g>
            ))}
          </svg>

          {/* Interactive HTML Tooltip overlay inside the relative container */}
          {hoveredPoint && (
            <div 
              className="absolute z-10 bg-surface-dark/95 border border-hairline-soft/10 text-on-dark p-3 rounded-lg shadow-xl backdrop-blur-md text-xs font-sans pointer-events-none transition-all duration-150 animate-in fade-in zoom-in-95"
              style={{
                left: `${(hoveredPoint.x / width) * 100}%`,
                top: `${(hoveredPoint.y / height) * 100 - 45}%`,
                transform: 'translateX(-50%)'
              }}
            >
              <div className="font-bold border-b border-hairline-soft/15 pb-1 mb-1">
                {hoveredPoint.exercise}s ({hoveredPoint.reps} Reps)
              </div>
              <div>Form Score: <span className="font-mono font-bold text-primary">{hoveredPoint.score}</span></div>
              <div className="text-[10px] text-on-dark-soft">{hoveredPoint.date}</div>
            </div>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="max-w-5xl mx-auto py-10 px-6 select-none animate-in fade-in duration-300">
      
      {/* 1. Refined Premium Two-Column Hero layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 items-center mb-12 border-b border-hairline pb-12">
        <div className="lg:col-span-7 text-center lg:text-left space-y-6">
          <span className="bg-primary/15 text-primary text-xs font-mono font-semibold uppercase tracking-widest px-3.5 py-1.5 rounded-full border border-primary/25 inline-block">
            In-Browser Computer Vision
          </span>
          <h1 className="font-display text-5xl md:text-6xl text-ink font-light tracking-tight leading-[1.05]">
            Meet your thinking partner for exercise form.
          </h1>
          <p className="font-sans text-body text-base md:text-lg leading-relaxed max-w-xl">
            FormCheck AI transforms your web camera into an interactive fitness coach. Get instant visual guidelines, joint angles tracking, and audible training advice without sending any data off-device.
          </p>
          <div className="pt-2 flex flex-col sm:flex-row items-center justify-center lg:justify-start gap-4">
            <button
              onClick={() => selectAndStart('squat')}
              className="w-full sm:w-auto bg-primary hover:bg-primary-active text-on-primary text-sm font-sans font-medium px-8 py-3 rounded-lg transition-all shadow-md hover:shadow-lg cursor-pointer text-center"
            >
              Try Squat Coach
            </button>
            <a
              href="#how-it-works"
              className="w-full sm:w-auto bg-surface-card border border-hairline hover:bg-surface-cream-strong text-ink text-sm font-sans font-medium px-8 py-3 rounded-lg transition-all text-center"
            >
              See How It Works
            </a>
          </div>
        </div>

        {/* Right side: Loaded generated graphics illustration */}
        <div className="lg:col-span-5 flex justify-center">
          <div className="border border-hairline bg-surface-card p-2 rounded-2xl shadow-xl hover:shadow-2xl transition-all duration-300 max-w-sm">
            <img 
              src="/hero_illustration.png" 
              alt="Squat Mechanics Illustration"
              className="rounded-xl object-cover"
            />
          </div>
        </div>
      </div>

      {/* Aggregate Stats Section */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-12">
        <div className="bg-surface-card rounded-xl p-6 border border-hairline flex flex-col justify-between hover:shadow-md transition-all duration-300">
          <span className="text-muted text-xs uppercase tracking-widest font-mono mb-2 block">
            Total Sessions
          </span>
          <span className="text-4xl font-display font-light text-ink">
            {totalWorkouts}
          </span>
        </div>

        <div className="bg-surface-card rounded-xl p-6 border border-hairline flex flex-col justify-between hover:shadow-md transition-all duration-300">
          <span className="text-muted text-xs uppercase tracking-widest font-mono mb-2 block">
            Total Reps
          </span>
          <span className="text-4xl font-display font-light text-ink">
            {totalReps}
          </span>
        </div>

        <div className="bg-surface-card rounded-xl p-6 border border-hairline flex flex-col justify-between hover:shadow-md transition-all duration-300">
          <span className="text-muted text-xs uppercase tracking-widest font-mono mb-2 block">
            Average Score
          </span>
          <span 
            className="text-4xl font-display font-light"
            style={{
              color: avgFormScore >= 80 ? '#5db872' : avgFormScore >= 50 ? '#d4a017' : avgFormScore > 0 ? '#c64545' : '#141413'
            }}
          >
            {totalWorkouts > 0 ? `${avgFormScore}` : '—'}
          </span>
        </div>
      </div>

      {/* Exercise Selection Grid with Refined visuals */}
      <div className="mb-12">
        <h2 className="font-display text-3xl text-ink font-light mb-6 border-b border-hairline-soft pb-2">
          Select an Exercise
        </h2>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          
          {/* Squat Card */}
          <button 
            onClick={() => selectAndStart('squat')}
            className="group text-left bg-surface-card border border-hairline hover:border-primary/50 hover:bg-surface-cream-strong rounded-xl p-6 transition-all duration-300 shadow-sm hover:shadow-md cursor-pointer hover:-translate-y-1"
          >
            <div className="bg-primary/10 group-hover:bg-primary/15 text-primary p-3.5 rounded-lg w-fit mb-4 transition-colors">
              <svg width="24" height="24" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M19 14l-7 7m0 0l-7-7m7 7V3" />
              </svg>
            </div>
            <h3 className="font-display text-2xl text-ink font-normal mb-2 group-hover:text-primary transition-colors">
              Squats
            </h3>
            <p className="text-body text-sm leading-relaxed">
              Analyzes knee alignment, torso tilt, and dynamic depth markers.
            </p>
          </button>

          {/* Push-up Card */}
          <button 
            onClick={() => selectAndStart('pushup')}
            className="group text-left bg-surface-card border border-hairline hover:border-primary/50 hover:bg-surface-cream-strong rounded-xl p-6 transition-all duration-300 shadow-sm hover:shadow-md cursor-pointer hover:-translate-y-1"
          >
            <div className="bg-primary/10 group-hover:bg-primary/15 text-primary p-3.5 rounded-lg w-fit mb-4 transition-colors">
              <svg width="24" height="24" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M8 7h12m0 0l-4-4m4 4l-4 4m0 6H4m0 0l4 4m-4-4l4-4" />
              </svg>
            </div>
            <h3 className="font-display text-2xl text-ink font-normal mb-2 group-hover:text-primary transition-colors">
              Push-ups
            </h3>
            <p className="text-body text-sm leading-relaxed">
              Tracks chest depth, elbow flexion, and straight plank alignments.
            </p>
          </button>

          {/* Lunge Card */}
          <button 
            onClick={() => selectAndStart('lunge')}
            className="group text-left bg-surface-card border border-hairline hover:border-primary/50 hover:bg-surface-cream-strong rounded-xl p-6 transition-all duration-300 shadow-sm hover:shadow-md cursor-pointer hover:-translate-y-1"
          >
            <div className="bg-primary/10 group-hover:bg-primary/15 text-primary p-3.5 rounded-lg w-fit mb-4 transition-colors">
              <svg width="24" height="24" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v5h.582m15.356 2A8.001 8.001 0 1121.21 8H18" />
              </svg>
            </div>
            <h3 className="font-display text-2xl text-ink font-normal mb-2 group-hover:text-primary transition-colors">
              Lunges
            </h3>
            <p className="text-body text-sm leading-relaxed">
              Verifies dual knee angles and keeps spine inclination tall.
            </p>
          </button>

        </div>
      </div>

      {/* SVG Trend Chart */}
      {renderTrendChart()}

      {/* Workout History Log */}
      <div>
        <div className="flex justify-between items-center mb-6 border-b border-hairline-soft pb-2">
          <h2 className="font-display text-3xl text-ink font-light">
            Workout History Log
          </h2>
          {history.length > 0 && (
            <button
              onClick={clearHistory}
              className="text-xs font-mono uppercase tracking-widest text-error hover:underline bg-transparent border-none cursor-pointer"
            >
              Clear Log
            </button>
          )}
        </div>

        {history.length > 0 ? (
          <div className="bg-surface-card rounded-xl border border-hairline overflow-hidden shadow-sm">
            <div className="divide-y divide-hairline">
              {history.map((session) => (
                <div key={session.id} className="p-5 flex flex-col md:flex-row md:items-center justify-between gap-4 bg-transparent hover:bg-surface-cream-strong/30 transition-colors">
                  <div>
                    <div className="flex items-center gap-2 mb-1">
                      <span className="font-display text-xl text-ink font-normal">
                        {getExerciseName(session.exercise)}s
                      </span>
                      <span className="text-[10px] font-mono font-bold uppercase tracking-wider text-muted-soft bg-surface-cream-strong px-2 py-0.5 rounded border border-hairline-soft">
                        {session.reps} reps
                      </span>
                    </div>
                    <div className="text-xs text-muted font-sans">
                      {session.date} • Duration: {Math.floor(session.duration / 60)}m {session.duration % 60}s
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    <span className="text-xs font-sans text-muted">
                      Avg Score
                    </span>
                    <span 
                      className="text-2xl font-display font-medium px-3 py-1 rounded-lg bg-canvas border border-hairline"
                      style={{
                        color: session.avgScore >= 80 ? '#5db872' : session.avgScore >= 50 ? '#d4a017' : '#c64545'
                      }}
                    >
                      {session.avgScore}
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        ) : (
          <div className="text-center py-12 bg-surface-card border border-hairline rounded-xl text-muted italic font-sans text-sm">
            No workouts completed yet. Your logs will appear here.
          </div>
        )}
      </div>

    </div>
  );
}

import { useEffect } from 'react';
import { useSessionStore } from './store/sessionStore';
import { Dashboard } from './components/Dashboard';
import { AnalyzeScreen } from './components/AnalyzeScreen';
import { preloadPose } from './lib/poseEstimator';

function App() {
  const { activeScreen, setScreen, startSession, setExercise } = useSessionStore();

  // Preload MediaPipe Pose models in the background on initial application mount
  useEffect(() => {
    preloadPose();
  }, []);

  const handleStartDefault = () => {
    setExercise('squat');
    startSession();
    setScreen('workout');
  };

  return (
    <div className="min-h-screen bg-canvas text-ink flex flex-col font-sans">
      
      {/* 1. Top Navigation Bar (Claude.com Style) */}
      <header className="h-16 border-b border-hairline bg-canvas sticky top-0 z-40 select-none px-6 md:px-12 flex items-center justify-between">
        <div 
          onClick={() => setScreen('dashboard')}
          className="flex items-center gap-2.5 cursor-pointer"
        >
          {/* Anthropic/Claude Spike-mark Asterisk SVG in Primary Coral */}
          <svg width="22" height="22" viewBox="0 0 24 24" className="text-primary fill-current transition-transform duration-300 hover:rotate-45">
            <path d="M12 2v20M2 12h20M5 5l14 14M5 19L19 5" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" />
          </svg>
          <span className="font-display text-2xl font-light text-ink tracking-tight">
            FormCheck <span className="font-normal text-primary">AI</span>
          </span>
        </div>

        {/* Navigation Menu */}
        <nav className="hidden md:flex items-center gap-8 text-sm font-sans font-medium text-muted">
          <button 
            onClick={() => setScreen('dashboard')}
            className={`hover:text-ink transition-colors cursor-pointer ${activeScreen === 'dashboard' ? 'text-ink font-semibold' : ''}`}
          >
            Dashboard
          </button>
          <a href="#how-it-works" className="hover:text-ink transition-colors">How it Works</a>
          <a href="#about" className="hover:text-ink transition-colors">Privacy</a>
        </nav>

        {/* Action Button */}
        <div>
          {activeScreen === 'dashboard' ? (
            <button
              onClick={handleStartDefault}
              className="bg-primary hover:bg-primary-active text-on-primary text-sm font-sans font-medium px-5 py-2 rounded-lg transition-all shadow-sm hover:shadow cursor-pointer"
            >
              Start Session
            </button>
          ) : (
            <button
              onClick={() => setScreen('dashboard')}
              className="bg-surface-card border border-hairline hover:bg-surface-cream-strong text-ink text-sm font-sans font-medium px-5 py-2 rounded-lg transition-all cursor-pointer"
            >
              Dashboard
            </button>
          )}
        </div>
      </header>

      {/* 2. Main Content Area */}
      <main className="flex-grow">
        {activeScreen === 'dashboard' ? (
          <div>
            <Dashboard />
            
            {/* How It Works Section */}
            <section id="how-it-works" className="bg-surface-card border-t border-b border-hairline py-16 px-6 md:px-12 select-none">
              <div className="max-w-4xl mx-auto">
                <div className="text-center mb-12">
                  <span className="text-primary text-xs uppercase tracking-widest font-mono font-bold block mb-1">
                    Technology & Science
                  </span>
                  <h2 className="font-display text-4xl text-ink font-light">
                    How FormCheck AI works
                  </h2>
                </div>

                <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
                  <div className="space-y-3">
                    <span className="text-primary font-display text-2xl font-light">01 /</span>
                    <h3 className="font-display text-xl text-ink font-normal">Real-time Vision</h3>
                    <p className="text-body text-sm leading-relaxed">
                      Google MediaPipe Pose tracks 33 3D skeletal keypoints through your camera at 30 FPS.
                    </p>
                  </div>

                  <div className="space-y-3">
                    <span className="text-primary font-display text-2xl font-light">02 /</span>
                    <h3 className="font-display text-xl text-ink font-normal">Vector Trigonometry</h3>
                    <p className="text-body text-sm leading-relaxed">
                      Our custom rules engine calculates joint angles frame-by-frame (e.g. knees, hips, elbow alignment).
                    </p>
                  </div>

                  <div className="space-y-3">
                    <span className="text-primary font-display text-2xl font-light">03 /</span>
                    <h3 className="font-display text-xl text-ink font-normal">Instant Guidance</h3>
                    <p className="text-body text-sm leading-relaxed">
                      Get real-time feedback with color-coded skeleton overlays (green/red) and immediate verbal cues.
                    </p>
                  </div>
                </div>
              </div>
            </section>

            {/* Privacy / About Section */}
            <section id="about" className="py-16 px-6 md:px-12 select-none">
              <div className="max-w-xl mx-auto text-center space-y-4">
                <h2 className="font-display text-3xl text-ink font-light">
                  Strictly Private. Client-side Only.
                </h2>
                <p className="text-body text-sm leading-relaxed">
                  Your privacy is our priority. FormCheck AI executes all pose estimation models in your browser memory using WebAssembly. No video stream, image frame, or personal identifier is ever uploaded to any server.
                </p>
              </div>
            </section>
          </div>
        ) : (
          <AnalyzeScreen />
        )}
      </main>

      {/* 3. Dark Navy Footer (Claude.com style) */}
      <footer className="bg-surface-dark text-on-dark-soft border-t border-hairline-soft/10 py-12 px-6 md:px-12 select-none">
        <div className="max-w-4xl mx-auto flex flex-col md:flex-row justify-between items-center gap-6">
          <div className="flex items-center gap-2">
            <svg width="18" height="18" viewBox="0 0 24 24" className="text-primary fill-current">
              <path d="M12 2v20M2 12h20M5 5l14 14M5 19L19 5" stroke="currentColor" strokeWidth="2.5" />
            </svg>
            <span className="font-display text-lg text-on-dark font-light tracking-tight">
              FormCheck <span className="text-primary">AI</span>
            </span>
          </div>
          <div className="text-xs text-on-dark-soft font-mono">
            &copy; {new Date().getFullYear()} FormCheck AI. Designed for maximum visual excellence and privacy.
          </div>
        </div>
      </footer>

    </div>
  );
}

export default App;

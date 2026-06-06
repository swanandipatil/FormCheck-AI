export function CheckpointList({ checkpoints = {} }) {
  const items = Object.entries(checkpoints);

  if (items.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center py-6 text-on-dark-soft text-sm italic font-sans">
        Waiting for pose tracking...
      </div>
    );
  }

  // Helper for status icon and colors
  const getStatusInfo = (score) => {
    if (score >= 0.8) {
      return {
        bg: 'bg-success/15 border-success/35',
        text: 'text-success',
        icon: (
          <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
          </svg>
        )
      };
    } else if (score >= 0.5) {
      return {
        bg: 'bg-warning/15 border-warning/35',
        text: 'text-warning',
        icon: (
          <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
          </svg>
        )
      };
    } else {
      return {
        bg: 'bg-error/15 border-error/35',
        text: 'text-error',
        icon: (
          <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth="2.5" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
          </svg>
        )
      };
    }
  };

  return (
    <div className="space-y-3 w-full select-none">
      <h3 className="text-on-dark-soft text-xs font-mono uppercase tracking-widest mb-2 border-b border-hairline-soft/10 pb-1">
        Form Checkpoints
      </h3>
      {items.map(([key, item]) => {
        const status = getStatusInfo(item.score);
        return (
          <div
            key={key}
            className={`flex items-center justify-between p-3.5 rounded-lg border transition-all duration-300 ${status.bg}`}
          >
            <div className="flex items-center gap-3">
              <div className={`p-1 rounded-full ${status.text}`}>
                {status.icon}
              </div>
              <span className="text-on-dark font-sans text-sm font-medium">
                {item.label}
              </span>
            </div>
            <div className="flex flex-col items-end">
              <span className={`text-sm font-mono font-medium ${status.text}`}>
                {item.value || (item.score >= 0.8 ? 'Good' : 'Needs Work')}
              </span>
            </div>
          </div>
        );
      })}
    </div>
  );
}

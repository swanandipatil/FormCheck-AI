export function FeedbackCard({ message, overallScore }) {
  // Determine card highlight border/shadow color based on score
  const getBorderColor = () => {
    if (overallScore >= 80) return 'border-l-success';
    if (overallScore >= 50) return 'border-l-warning';
    return 'border-l-error';
  };

  const getIcon = () => {
    if (overallScore >= 80) {
      return (
        <span className="flex h-3 w-3 relative">
          <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-success opacity-75"></span>
          <span className="relative inline-flex rounded-full h-3 w-3 bg-success"></span>
        </span>
      );
    }
    if (overallScore >= 50) {
      return (
        <span className="flex h-3 w-3 relative">
          <span className="relative inline-flex rounded-full h-3 w-3 bg-warning"></span>
        </span>
      );
    }
    return (
      <span className="flex h-3 w-3 relative">
        <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-error opacity-75"></span>
        <span className="relative inline-flex rounded-full h-3 w-3 bg-error"></span>
      </span>
    );
  };

  return (
    <div className={`bg-surface-dark-elevated rounded-lg p-5 border-l-4 ${getBorderColor()} shadow-md select-none transition-all duration-300`}>
      <div className="flex items-center gap-2 mb-2">
        {getIcon()}
        <span className="text-on-dark-soft text-xs uppercase tracking-widest font-mono font-medium">
          Coaching Cue
        </span>
      </div>
      <p className="text-on-dark font-display text-lg leading-relaxed italic">
        "{message || 'Align yourself in the frame and begin your reps.'}"
      </p>
    </div>
  );
}

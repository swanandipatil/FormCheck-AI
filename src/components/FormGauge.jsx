import { useEffect, useState } from 'react';

export function FormGauge({ score = 0, size = 180 }) {
  const [animatedScore, setAnimatedScore] = useState(0);

  useEffect(() => {
    // Smooth transition
    const timeout = setTimeout(() => {
      setAnimatedScore(score);
    }, 50);
    return () => clearTimeout(timeout);
  }, [score]);

  // SVG parameters
  const strokeWidth = 14;
  const radius = (size - strokeWidth) / 2;
  const circumference = radius * 2 * Math.PI;
  const strokeDashoffset = circumference - (animatedScore / 100) * circumference;

  // Determine color based on score
  const getGaugeColor = (val) => {
    if (val >= 80) return '#5db872'; // Success Green
    if (val >= 50) return '#d4a017'; // Warning Amber
    return '#c64545';                   // Error Red
  };

  const currentColor = getGaugeColor(score);

  return (
    <div className="flex flex-col items-center justify-center relative select-none">
      <svg
        width={size}
        height={size}
        className="transform -rotate-90 transition-transform duration-500 ease-out"
      >
        {/* Background Circle */}
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          className="stroke-surface-dark-elevated fill-none"
          strokeWidth={strokeWidth}
        />
        {/* Progress Circle */}
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          className="fill-none transition-all duration-300 ease-out"
          stroke={currentColor}
          strokeWidth={strokeWidth}
          strokeDasharray={circumference}
          strokeDashoffset={strokeDashoffset}
          strokeLinecap="round"
        />
      </svg>

      {/* Internal Value */}
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span 
          className="text-5xl font-display font-light transition-colors duration-300"
          style={{ color: currentColor }}
        >
          {Math.round(score)}
        </span>
        <span className="text-on-dark-soft text-xs uppercase tracking-widest font-sans mt-1">
          Form Score
        </span>
      </div>
    </div>
  );
}

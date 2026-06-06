import { useEffect, useRef } from 'react';

export function CameraFeed({ onVideoReady, onError, facingMode = 'user' }) {
  const videoRef = useRef(null);

  useEffect(() => {
    let activeStream = null;

    async function startCamera() {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: {
            width: { ideal: 640 },
            height: { ideal: 480 },
            facingMode: facingMode
          },
          audio: false,
        });
        
        activeStream = stream;
        
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          videoRef.current.onloadedmetadata = () => {
            if (videoRef.current) {
              videoRef.current.play().catch(e => console.error("Error playing video:", e));
              onVideoReady(videoRef.current);
            }
          };
        }
      } catch (err) {
        console.error('Camera access denied:', err);
        if (onError) onError(err);
      }
    }

    startCamera();

    return () => {
      if (activeStream) {
        activeStream.getTracks().forEach(t => t.stop());
      }
    };
  }, [onVideoReady, onError, facingMode]);

  // Video is hidden — canvas overlay is shown instead
  return (
    <video 
      ref={videoRef} 
      style={{ display: 'none' }} 
      playsInline 
      muted 
    />
  );
}

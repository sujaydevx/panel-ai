import React, { useState, useEffect, useRef } from 'react';
import { motion } from 'framer-motion';
import { Mic, Send, Square } from 'lucide-react';

interface MicControlProps {
  onSubmitAnswer: (answer: string) => void;
  onSubmitAudio: (audioBlob: Blob) => void;
  isLoading: boolean;
  isInterviewCompleted: boolean;
}

export const MicControl: React.FC<MicControlProps> = ({ 
  onSubmitAnswer, 
  onSubmitAudio, 
  isLoading, 
  isInterviewCompleted 
}) => {
  const [text, setText] = useState('');
  const [isRecording, setIsRecording] = useState(false);
  const [volume, setVolume] = useState(0);
  
  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const audioChunksRef = useRef<BlobPart[]>([]);
  const audioContextRef = useRef<AudioContext | null>(null);
  const analyserRef = useRef<AnalyserNode | null>(null);
  const animationFrameRef = useRef<number | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (text.trim() && !isLoading && !isRecording) {
      onSubmitAnswer(text);
      setText('');
    }
  };

  const startRecording = async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      
      // Setup Web Audio API for visualization
      const audioContext = new AudioContext();
      const source = audioContext.createMediaStreamSource(stream);
      const analyser = audioContext.createAnalyser();
      analyser.fftSize = 256;
      source.connect(analyser);
      
      audioContextRef.current = audioContext;
      analyserRef.current = analyser;
      
      const dataArray = new Uint8Array(analyser.frequencyBinCount);
      
      const updateVolume = () => {
        if (!analyserRef.current) return;
        analyserRef.current.getByteFrequencyData(dataArray);
        
        // Calculate average volume
        let sum = 0;
        for (let i = 0; i < dataArray.length; i++) {
          sum += dataArray[i];
        }
        const avg = sum / dataArray.length;
        
        // Map 0-255 to a 1.0 - 1.5 scale for the ring animation
        const scale = 1 + (avg / 255) * 0.5;
        setVolume(scale);
        
        animationFrameRef.current = requestAnimationFrame(updateVolume);
      };
      updateVolume();

      // Setup MediaRecorder
      const mediaRecorder = new MediaRecorder(stream);
      mediaRecorderRef.current = mediaRecorder;
      audioChunksRef.current = [];

      mediaRecorder.ondataavailable = (e) => {
        if (e.data.size > 0) {
          audioChunksRef.current.push(e.data);
        }
      };

      mediaRecorder.onstop = () => {
        const audioBlob = new Blob(audioChunksRef.current, { type: 'audio/webm' });
        onSubmitAudio(audioBlob);
        
        // Cleanup stream
        stream.getTracks().forEach(track => track.stop());
      };

      mediaRecorder.start();
      setIsRecording(true);
    } catch (err) {
      console.error("Error accessing microphone:", err);
      alert("Could not access microphone. Please check permissions.");
    }
  };

  const stopRecording = () => {
    if (mediaRecorderRef.current && isRecording) {
      mediaRecorderRef.current.stop();
      setIsRecording(false);
      setVolume(0);
      
      if (animationFrameRef.current) {
        cancelAnimationFrame(animationFrameRef.current);
      }
      if (audioContextRef.current) {
        audioContextRef.current.close();
      }
    }
  };

  const toggleRecording = () => {
    if (isRecording) {
      stopRecording();
    } else {
      startRecording();
    }
  };

  // Cleanup on unmount
  useEffect(() => {
    return () => {
      if (animationFrameRef.current) cancelAnimationFrame(animationFrameRef.current);
      if (audioContextRef.current) audioContextRef.current.close();
      if (mediaRecorderRef.current && mediaRecorderRef.current.state === 'recording') {
        mediaRecorderRef.current.stop();
      }
    };
  }, []);

  if (isInterviewCompleted) {
    return (
      <div className="flex h-24 items-center justify-center border-t border-muted/20 bg-bg p-6">
        <p className="text-muted">Interview completed. Generating verdicts...</p>
      </div>
    );
  }

  return (
    <div className="flex items-center justify-center border-t border-muted/20 bg-bg p-6 pb-8">
      <div className="flex w-full max-w-3xl items-center gap-6">
        
        {/* The Signature Mic Element */}
        <div className="relative flex h-16 w-16 items-center justify-center shrink-0">
          {/* Idle breathing ring */}
          {!isRecording && !isLoading && (
            <div className="absolute inset-0 rounded-full border-2 border-accent animate-breath" />
          )}
          
          {/* Active Voice Visualization Ring */}
          {isRecording && (
            <motion.div
              animate={{ scale: volume }}
              transition={{ type: "tween", ease: "linear", duration: 0.1 }}
              className="absolute inset-0 rounded-full bg-active/40 blur-sm"
            />
          )}

          <button
            type="button"
            disabled={isLoading && !isRecording}
            className={`relative z-10 flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
              isRecording ? 'bg-active text-bg' : 'bg-accent text-bg'
            } disabled:opacity-50 disabled:cursor-not-allowed`}
            onClick={toggleRecording}
          >
            {isRecording ? <Square size={18} fill="currentColor" /> : <Mic size={20} />}
          </button>
        </div>

        {/* Text Input */}
        <form onSubmit={handleSubmit} className="flex flex-1 items-center gap-2">
          <input
            type="text"
            value={text}
            onChange={(e) => setText(e.target.value)}
            disabled={isLoading || isRecording}
            placeholder={
              isRecording 
                ? "Recording... Click square to stop and send" 
                : isLoading 
                  ? "Agent is typing..." 
                  : "Type your answer or use the mic..."
            }
            className="flex-1 rounded-md border border-muted/30 bg-bg/50 px-4 py-3 text-text placeholder-muted focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent disabled:opacity-50"
          />
          <button
            type="submit"
            disabled={!text.trim() || isLoading || isRecording}
            className="flex h-12 w-12 shrink-0 items-center justify-center rounded-md bg-accent text-bg transition-colors hover:bg-accent/90 disabled:opacity-50"
          >
            <Send size={18} />
          </button>
        </form>
      </div>
    </div>
  );
};

import React, { useEffect, useRef } from 'react';
import { motion } from 'framer-motion';

export interface TranscriptEntry {
  id: string;
  speaker: 'AGENT' | 'CANDIDATE';
  agentName?: string;
  content: string;
  latencyMs?: number;
  tokens?: number;
}

interface TranscriptViewProps {
  entries: TranscriptEntry[];
}

export const TranscriptView: React.FC<TranscriptViewProps> = ({ entries }) => {
  const containerRef = useRef<HTMLDivElement>(null);

  // Auto-scroll to bottom on new entries
  useEffect(() => {
    if (containerRef.current) {
      containerRef.current.scrollTop = containerRef.current.scrollHeight;
    }
  }, [entries]);

  return (
    <div 
      ref={containerRef}
      className="flex-1 overflow-y-auto px-6 py-4 scroll-smooth"
    >
      <div className="mx-auto flex max-w-3xl flex-col gap-8">
        {entries.map((entry) => (
          <motion.div
            key={entry.id}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            className={`flex flex-col ${
              entry.speaker === 'AGENT' ? 'items-start' : 'items-end'
            }`}
          >
            <div className="mb-1 flex items-center gap-2">
              <span className="text-xs font-medium text-muted">
                {entry.speaker === 'AGENT' ? entry.agentName : 'You'}
              </span>
              {entry.speaker === 'AGENT' && entry.latencyMs && (
                <span className="font-mono text-[10px] text-muted/60">
                  {entry.latencyMs}ms • {entry.tokens}tok
                </span>
              )}
            </div>
            
            <div className={`max-w-[85%] rounded-md p-4 text-[15px] leading-relaxed ${
              entry.speaker === 'AGENT' 
                ? 'bg-bg text-text border border-muted/10 shadow-sm' 
                : 'bg-muted/10 text-text/90'
            }`}>
              {entry.content}
            </div>
          </motion.div>
        ))}
        {entries.length === 0 && (
          <div className="flex h-full items-center justify-center text-muted">
            Waiting for interview to begin...
          </div>
        )}
      </div>
    </div>
  );
};

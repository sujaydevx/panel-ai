import React from 'react';
import { motion } from 'framer-motion';

export interface Agent {
  name: string;
  type: 'TECHNICAL' | 'BEHAVIORAL' | 'HIRING_MANAGER';
}

interface InterviewPanelProps {
  agents: Agent[];
  activeAgentType: string | null;
}

export const InterviewPanel: React.FC<InterviewPanelProps> = ({ agents, activeAgentType }) => {
  return (
    <div className="flex w-full justify-between gap-4 p-6">
      {agents.map((agent) => {
        const isActive = activeAgentType === agent.type;
        
        return (
          <div
            key={agent.type}
            className={`relative flex flex-1 flex-col rounded-lg border p-4 transition-colors duration-500 ${
              isActive ? 'border-accent bg-accent/10' : 'border-muted/20 bg-bg'
            }`}
          >
            {/* Active Highlight Glow */}
            {isActive && (
              <motion.div
                layoutId="activeAgentGlow"
                className="absolute inset-0 rounded-lg border-2 border-accent"
                initial={false}
                transition={{ type: "spring", stiffness: 300, damping: 30 }}
              />
            )}
            
            <div className="z-10 flex items-center justify-between">
              <div>
                <h3 className="font-display font-medium text-text">{agent.name}</h3>
                <p className="text-xs text-muted mt-1">{agent.type.replace('_', ' ')}</p>
              </div>
              
              {/* Speaking Indicator */}
              {isActive && (
                <div className="flex items-center gap-1">
                  <motion.div
                    animate={{ height: ["8px", "16px", "8px"] }}
                    transition={{ repeat: Infinity, duration: 1, ease: "easeInOut" }}
                    className="w-1 rounded-full bg-accent"
                  />
                  <motion.div
                    animate={{ height: ["12px", "24px", "12px"] }}
                    transition={{ repeat: Infinity, duration: 1, ease: "easeInOut", delay: 0.2 }}
                    className="w-1 rounded-full bg-accent"
                  />
                  <motion.div
                    animate={{ height: ["8px", "16px", "8px"] }}
                    transition={{ repeat: Infinity, duration: 1, ease: "easeInOut", delay: 0.4 }}
                    className="w-1 rounded-full bg-accent"
                  />
                </div>
              )}
            </div>
          </div>
        );
      })}
    </div>
  );
};

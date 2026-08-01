import React, { useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import axios from 'axios';

interface VerdictData {
  verdictId: string;
  agentName: string;
  agentType: string;
  decision: 'HIRE' | 'NO_HIRE' | 'MAYBE';
  reasoning: string;
  confidenceScore: number;
  latencyMs: number;
}

interface VerdictsData {
  interviewId: string;
  role: string;
  domain: string;
  overallDecision: 'HIRE' | 'NO_HIRE' | 'MAYBE';
  verdicts: VerdictData[];
}

interface VerdictDashboardProps {
  interviewId: string;
  onRestart: () => void;
}

const DECISION_CONFIG = {
  HIRE: {
    label: 'HIRE',
    color: 'text-success',
    bgColor: 'bg-success/10',
    borderColor: 'border-success/30',
    barColor: 'bg-success',
  },
  NO_HIRE: {
    label: 'NO HIRE',
    color: 'text-active',
    bgColor: 'bg-active/10',
    borderColor: 'border-active/30',
    barColor: 'bg-active',
  },
  MAYBE: {
    label: 'MAYBE',
    color: 'text-muted',
    bgColor: 'bg-muted/10',
    borderColor: 'border-muted/30',
    barColor: 'bg-muted',
  },
};

const AGENT_ICON: Record<string, string> = {
  TECHNICAL: 'T',
  BEHAVIORAL: 'B',
  HIRING_MANAGER: 'H',
};

export const VerdictDashboard: React.FC<VerdictDashboardProps> = ({ interviewId, onRestart }) => {
  const [data, setData] = useState<VerdictsData | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const fetchVerdicts = async () => {
      try {
        const response = await axios.get(`/api/v1/interview/${interviewId}/verdicts`);
        setData(response.data);
      } catch (err) {
        setError('Failed to load verdict analysis. The server may still be processing.');
        console.error(err);
      } finally {
        setIsLoading(false);
      }
    };
    fetchVerdicts();
  }, [interviewId]);

  if (isLoading) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-6 bg-bg">
        <div className="flex gap-2">
          {[0, 1, 2].map((i) => (
            <motion.div
              key={i}
              animate={{ opacity: [0.2, 1, 0.2] }}
              transition={{ duration: 1.4, repeat: Infinity, delay: i * 0.2 }}
              className="h-2 w-2 rounded-full bg-accent"
            />
          ))}
        </div>
        <p className="text-sm text-muted">Panel is deliberating...</p>
        <p className="text-xs text-muted/60">Each interviewer is reviewing the full transcript. This may take 15–20 seconds.</p>
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-4 bg-bg">
        <p className="text-text/70">{error}</p>
        <button
          onClick={() => { setIsLoading(true); setError(null); }}
          className="rounded-md border border-muted/30 px-4 py-2 text-sm text-muted hover:text-text"
        >
          Retry
        </button>
      </div>
    );
  }

  const overall = DECISION_CONFIG[data.overallDecision];

  return (
    <div className="flex h-screen flex-col overflow-y-auto bg-bg font-sans text-text">
      {/* Header */}
      <div className="sticky top-0 z-10 border-b border-muted/10 bg-bg/95 backdrop-blur-sm px-8 py-4 flex items-center justify-between">
        <div>
          <p className="text-xs font-medium uppercase tracking-widest text-muted">Panel Analysis</p>
          <h1 className="text-lg font-semibold text-text">{data.role} · {data.domain}</h1>
        </div>
        <button
          onClick={onRestart}
          className="rounded-md border border-muted/20 px-4 py-2 text-sm text-muted transition-colors hover:border-accent/40 hover:text-text"
        >
          New Interview
        </button>
      </div>

      <div className="mx-auto w-full max-w-4xl px-8 py-10 flex flex-col gap-10">

        {/* Overall Verdict Hero */}
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5 }}
          className={`rounded-xl border ${overall.borderColor} ${overall.bgColor} p-8 text-center`}
        >
          <p className="mb-2 text-xs font-medium uppercase tracking-widest text-muted">Panel Consensus</p>
          <p className={`text-5xl font-bold tracking-tight ${overall.color}`}>{overall.label}</p>
          <p className="mt-3 text-sm text-muted">
            {data.verdicts.filter(v => v.decision === data.overallDecision).length} of {data.verdicts.length} panelists agreed
          </p>
        </motion.div>

        {/* Individual Agent Verdicts */}
        <div>
          <h2 className="mb-5 text-xs font-medium uppercase tracking-widest text-muted">Individual Evaluations</h2>
          <div className="flex flex-col gap-5">
            {data.verdicts.map((verdict, i) => {
              const cfg = DECISION_CONFIG[verdict.decision];
              const confidencePct = Math.round((verdict.confidenceScore ?? 0.5) * 100);
              return (
                <motion.div
                  key={verdict.verdictId}
                  initial={{ opacity: 0, x: -20 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ duration: 0.4, delay: i * 0.12 }}
                  className="rounded-lg border border-muted/10 bg-bg p-6"
                >
                  <div className="flex items-start justify-between gap-4 mb-4">
                    <div className="flex items-center gap-3">
                      <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full border border-muted/20 bg-muted/10 text-xs font-bold text-muted">
                        {AGENT_ICON[verdict.agentType] ?? '?'}
                      </div>
                      <div>
                        <p className="text-sm font-medium text-text">{verdict.agentName}</p>
                        <p className="text-xs text-muted capitalize">{verdict.agentType.replace('_', ' ').toLowerCase()} interviewer</p>
                      </div>
                    </div>
                    <span className={`shrink-0 rounded-md border px-3 py-1 text-xs font-semibold ${cfg.borderColor} ${cfg.color} ${cfg.bgColor}`}>
                      {cfg.label}
                    </span>
                  </div>

                  {/* Confidence bar */}
                  <div className="mb-4">
                    <div className="mb-1 flex items-center justify-between">
                      <span className="text-xs text-muted">Confidence</span>
                      <span className="text-xs font-mono text-muted">{confidencePct}%</span>
                    </div>
                    <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted/10">
                      <motion.div
                        initial={{ width: 0 }}
                        animate={{ width: `${confidencePct}%` }}
                        transition={{ duration: 0.8, delay: i * 0.12 + 0.3, ease: 'easeOut' }}
                        className={`h-full rounded-full ${cfg.barColor}`}
                      />
                    </div>
                  </div>

                  {/* Reasoning */}
                  <p className="text-sm leading-relaxed text-text/80">{verdict.reasoning}</p>

                  <p className="mt-3 text-[11px] font-mono text-muted/50">{verdict.latencyMs}ms</p>
                </motion.div>
              );
            })}
          </div>
        </div>

        {/* Score summary row */}
        <div>
          <h2 className="mb-5 text-xs font-medium uppercase tracking-widest text-muted">Score Summary</h2>
          <div className="grid grid-cols-3 gap-4">
            {(['HIRE', 'MAYBE', 'NO_HIRE'] as const).map((d) => {
              const count = data.verdicts.filter(v => v.decision === d).length;
              const cfg = DECISION_CONFIG[d];
              return (
                <div key={d} className={`rounded-lg border ${cfg.borderColor} ${cfg.bgColor} p-5 text-center`}>
                  <p className={`text-3xl font-bold ${cfg.color}`}>{count}</p>
                  <p className="mt-1 text-xs text-muted">{cfg.label}</p>
                </div>
              );
            })}
          </div>
        </div>

        <div className="flex justify-center pb-8">
          <button
            onClick={onRestart}
            className="rounded-md bg-accent px-8 py-3 text-sm font-medium text-bg transition-colors hover:bg-accent/90"
          >
            Start New Interview
          </button>
        </div>
      </div>
    </div>
  );
};

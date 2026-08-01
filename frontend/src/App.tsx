import React, { useState } from 'react';
import axios from 'axios';
import { SetupScreen } from './components/SetupScreen';
import { InterviewPanel, type Agent } from './components/InterviewPanel';
import { TranscriptView, type TranscriptEntry } from './components/TranscriptView';
import { MicControl } from './components/MicControl';
import { VerdictDashboard } from './components/VerdictDashboard';

function App() {
  const [interviewId, setInterviewId] = useState<string | null>(null);
  const [agents, setAgents] = useState<Agent[]>([]);
  const [transcript, setTranscript] = useState<TranscriptEntry[]>([]);
  const [activeAgentType, setActiveAgentType] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isCompleted, setIsCompleted] = useState(false);

  const playTTS = (text: string, agentType: string) => {
    if (!('speechSynthesis' in window)) return;
    
    // Cancel any ongoing speech
    window.speechSynthesis.cancel();
    
    const utterance = new SpeechSynthesisUtterance(text);
    
    // Tweak pitch/rate to give them distinct personas
    if (agentType === 'TECHNICAL') {
      utterance.pitch = 0.9;
      utterance.rate = 1.0;
    } else if (agentType === 'BEHAVIORAL') {
      utterance.pitch = 1.2;
      utterance.rate = 1.05;
    } else {
      utterance.pitch = 0.8;
      utterance.rate = 0.95;
    }
    
    window.speechSynthesis.speak(utterance);
  };

  const handleStart = async (role: string, domain: string, experienceLevel: string) => {
    setIsLoading(true);
    try {
      const response = await axios.post('/api/v1/interview/start', { role, domain, experienceLevel });
      const data = response.data;
      
      setInterviewId(data.interviewId);
      
      setAgents([
        { name: 'Alex (Technical Lead)', type: 'TECHNICAL' },
        { name: 'Maya (HR & Culture)', type: 'BEHAVIORAL' },
        { name: 'Rajan (Hiring Manager)', type: 'HIRING_MANAGER' }
      ]);
      
      setActiveAgentType(data.agentType);
      
      setTranscript([
        {
          id: crypto.randomUUID(),
          speaker: 'AGENT',
          agentName: data.agentName,
          content: data.openingQuestion,
          latencyMs: data.latencyMs,
          tokens: data.promptTokens + data.completionTokens
        }
      ]);

      // Speak the opening question
      playTTS(data.openingQuestion, data.agentType);
      
    } catch (error) {
      console.error("Failed to start interview:", error);
      alert("Failed to start interview. Is the backend running?");
    } finally {
      setIsLoading(false);
    }
  };

  const handleRestart = () => {
    setInterviewId(null);
    setAgents([]);
    setTranscript([]);
    setActiveAgentType(null);
    setIsLoading(false);
    setIsCompleted(false);
    window.speechSynthesis.cancel();
  };

  const processResponse = (data: any) => {
    if (data.interviewCompleted) {
      setIsCompleted(true);
      window.speechSynthesis.cancel();
      return;
    }

    setActiveAgentType(data.agentType);
    setTranscript(prev => [
      ...prev,
      {
        id: crypto.randomUUID(),
        speaker: 'AGENT',
        agentName: data.agentName,
        content: data.question,
        latencyMs: data.latencyMs,
        tokens: data.promptTokens + data.completionTokens
      }
    ]);

    // Speak the next question
    playTTS(data.question, data.agentType);
  };

  const handleSubmitAnswer = async (answer: string) => {
    if (!interviewId) return;

    setTranscript(prev => [
      ...prev,
      { id: crypto.randomUUID(), speaker: 'CANDIDATE', content: answer }
    ]);

    setIsLoading(true);
    setActiveAgentType(null);

    try {
      const response = await axios.post(`/api/v1/interview/${interviewId}/ask`, { 
        candidateAnswer: answer 
      });
      processResponse(response.data);
    } catch (error) {
      console.error("Failed to submit answer:", error);
      alert("Failed to submit answer.");
    } finally {
      setIsLoading(false);
    }
  };

  const handleSubmitAudio = async (audioBlob: Blob) => {
    if (!interviewId) return;

    setTranscript(prev => [
      ...prev,
      { id: crypto.randomUUID(), speaker: 'CANDIDATE', content: "🎙️ (Audio Recording Submitted)" }
    ]);

    setIsLoading(true);
    setActiveAgentType(null);

    try {
      const formData = new FormData();
      formData.append('audio', audioBlob, 'recording.webm');

      const response = await axios.post(`/api/v1/interview/${interviewId}/ask-audio`, formData, {
        headers: {
          'Content-Type': 'multipart/form-data'
        }
      });
      processResponse(response.data);
    } catch (error) {
      console.error("Failed to submit audio:", error);
      alert("Failed to submit audio recording.");
    } finally {
      setIsLoading(false);
    }
  };

  if (!interviewId) {
    return <SetupScreen onStart={handleStart} isLoading={isLoading} />;
  }

  if (isCompleted && interviewId) {
    return <VerdictDashboard interviewId={interviewId} onRestart={handleRestart} />;
  }

  return (
    <div className="flex h-screen flex-col bg-bg font-sans text-text">
      <InterviewPanel agents={agents} activeAgentType={activeAgentType} />
      
      <div className="flex flex-1 flex-col overflow-hidden border-t border-muted/10 bg-bg/50">
        <TranscriptView entries={transcript} />
      </div>
      
      <MicControl 
        onSubmitAnswer={handleSubmitAnswer} 
        onSubmitAudio={handleSubmitAudio}
        isLoading={isLoading} 
        isInterviewCompleted={isCompleted}
      />
    </div>
  );
}

export default App;

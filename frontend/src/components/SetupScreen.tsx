import React, { useState, useRef } from 'react';
import axios from 'axios';

interface SetupScreenProps {
  onStart: (role: string, domain: string, experienceLevel: string) => void;
  isLoading: boolean;
}

export const SetupScreen: React.FC<SetupScreenProps> = ({ onStart, isLoading }) => {
  const [role, setRole] = useState('Backend Developer');
  const [domain, setDomain] = useState('Java/Spring');
  const [experienceLevel, setExperienceLevel] = useState('MID');
  
  const [jdFile, setJdFile] = useState<File | null>(null);
  const [resumeFile, setResumeFile] = useState<File | null>(null);
  const [isExtracting, setIsExtracting] = useState(false);
  const [extractionSummary, setExtractionSummary] = useState<string | null>(null);

  const jdInputRef = useRef<HTMLInputElement>(null);
  const resumeInputRef = useRef<HTMLInputElement>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (role.trim() && domain.trim()) {
      onStart(role, domain, experienceLevel);
    }
  };

  const handleExtract = async () => {
    if (!jdFile && !resumeFile) return;
    
    setIsExtracting(true);
    setExtractionSummary(null);

    try {
      const formData = new FormData();
      if (jdFile) formData.append('jdFile', jdFile);
      if (resumeFile) formData.append('resumeFile', resumeFile);

      const response = await axios.post('/api/v1/interview/extract-context', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      
      const { role: extractedRole, domain: extractedDomain, experienceLevel: extractedExp, summary } = response.data;
      
      if (extractedRole) setRole(extractedRole);
      if (extractedDomain) setDomain(extractedDomain);
      if (extractedExp) setExperienceLevel(extractedExp);
      if (summary) setExtractionSummary(summary);
      
    } catch (error) {
      console.error("Extraction failed", error);
      alert("Failed to extract context from PDFs.");
    } finally {
      setIsExtracting(false);
    }
  };

  return (
    <div className="flex h-screen items-center justify-center bg-bg p-4 font-sans overflow-y-auto">
      <div className="w-full max-w-xl rounded-xl border border-muted/20 bg-bg p-8 shadow-2xl my-8">
        <h1 className="mb-2 font-display text-2xl font-semibold text-text">AI Interview Panel</h1>
        <p className="mb-8 text-sm text-muted">Configure the candidate profile manually, or auto-fill using PDFs.</p>

        {/* Auto-Extract Section */}
        <div className="mb-8 rounded-lg border border-accent/30 bg-accent/5 p-5">
          <h2 className="mb-4 text-xs font-semibold uppercase tracking-wider text-accent">Smart Auto-Fill</h2>
          <div className="flex flex-col sm:flex-row gap-4 mb-4">
            <div className="flex-1">
              <label className="block text-xs font-medium text-muted mb-2">Job Description (PDF)</label>
              <input 
                type="file" 
                accept=".pdf" 
                className="hidden" 
                ref={jdInputRef}
                onChange={(e) => setJdFile(e.target.files?.[0] || null)}
              />
              <button 
                type="button"
                onClick={() => jdInputRef.current?.click()}
                className="w-full rounded border border-muted/30 px-3 py-2 text-sm text-text bg-bg hover:border-accent"
              >
                {jdFile ? jdFile.name : 'Upload JD'}
              </button>
            </div>
            <div className="flex-1">
              <label className="block text-xs font-medium text-muted mb-2">Resume (PDF)</label>
              <input 
                type="file" 
                accept=".pdf" 
                className="hidden" 
                ref={resumeInputRef}
                onChange={(e) => setResumeFile(e.target.files?.[0] || null)}
              />
              <button 
                type="button"
                onClick={() => resumeInputRef.current?.click()}
                className="w-full rounded border border-muted/30 px-3 py-2 text-sm text-text bg-bg hover:border-accent"
              >
                {resumeFile ? resumeFile.name : 'Upload Resume'}
              </button>
            </div>
          </div>
          <button
            type="button"
            onClick={handleExtract}
            disabled={(!jdFile && !resumeFile) || isExtracting || isLoading}
            className="w-full rounded bg-muted/20 px-4 py-2 text-sm font-medium text-text transition-colors hover:bg-muted/30 disabled:opacity-50"
          >
            {isExtracting ? 'Extracting via AI...' : 'Auto-Fill Fields'}
          </button>
          {extractionSummary && (
            <p className="mt-3 text-xs text-success/90">{extractionSummary}</p>
          )}
        </div>

        {/* Manual Form */}
        <form onSubmit={handleSubmit} className="space-y-6">
          <div className="grid grid-cols-2 gap-4">
            <div className="col-span-2">
              <label className="block text-sm font-medium text-muted mb-2">Target Role</label>
              <input
                type="text"
                value={role}
                onChange={(e) => setRole(e.target.value)}
                className="w-full rounded-md border border-muted/30 bg-bg/50 px-4 py-2 text-text placeholder-muted focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent"
                placeholder="e.g. Backend Developer"
                disabled={isLoading}
              />
            </div>
            
            <div className="col-span-2">
              <label className="block text-sm font-medium text-muted mb-2">Domain / Tech Stack</label>
              <input
                type="text"
                value={domain}
                onChange={(e) => setDomain(e.target.value)}
                className="w-full rounded-md border border-muted/30 bg-bg/50 px-4 py-2 text-text placeholder-muted focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent"
                placeholder="e.g. Java/Spring"
                disabled={isLoading}
              />
            </div>

            <div className="col-span-2">
              <label className="block text-sm font-medium text-muted mb-2">Experience Level</label>
              <select
                value={experienceLevel}
                onChange={(e) => setExperienceLevel(e.target.value)}
                className="w-full rounded-md border border-muted/30 bg-bg/50 px-4 py-2 text-text focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent"
                disabled={isLoading}
              >
                <option value="FRESHER">Fresher (0 years)</option>
                <option value="JUNIOR">Junior (1-2 years)</option>
                <option value="MID">Mid-Level (3-5 years)</option>
                <option value="SENIOR">Senior (5-8 years)</option>
                <option value="LEAD">Lead (8+ years)</option>
              </select>
            </div>
          </div>

          <button
            type="submit"
            disabled={isLoading}
            className="w-full rounded-md bg-accent px-4 py-3 font-medium text-text transition-colors hover:bg-accent/90 disabled:opacity-50 mt-4"
          >
            {isLoading ? 'Initializing Panel...' : 'Start Interview'}
          </button>
        </form>
      </div>
    </div>
  );
};

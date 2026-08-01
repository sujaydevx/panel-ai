# 🎙️ AI Mock Interview Panel

An advanced, voice-based multi-agent mock interview system built to simulate realistic, high-pressure panel interviews. 

Unlike standard "chatbot" interviewers, this system uses three distinct AI personas (Technical Lead, HR, and Hiring Manager) who take turns asking questions, react to your actual spoken answers, and ultimately deliberate to reach a consensus **Hire / No Hire** verdict.

## ✨ Features

- **Multi-Agent Panel**: Face a 3-person interview panel.
  - 🛠️ **Alex (Technical Lead)**: Grills you on system design, architecture, and coding fundamentals.
  - 🤝 **Maya (HR & Culture)**: Evaluates soft skills using STAR-format behavioral questions.
  - 💼 **Rajan (Hiring Manager)**: Assesses leadership, career goals, and cross-cutting skills.
- **Dynamic Voice Interface**: Speak your answers directly into the microphone. A custom Web Audio API integration visualizes your voice volume in real-time.
- **Whisper & Text-to-Speech**: Your audio is transcribed instantly using Groq's `whisper-large-v3`, and the agents speak their questions out loud using browser-native Speech Synthesis (with distinct pitches/rates for each persona).
- **Smart PDF Auto-Fill**: Upload a Job Description (JD) and Resume PDF. The backend uses Apache PDFBox and LLM inference to automatically extract the target role, domain, and candidate experience level.
- **Calibrated Difficulty**: The system automatically scales the difficulty of the interview based on whether the candidate is a Fresher, Mid-Level, or Senior/Lead engineer.
- **Post-Interview Analysis Board**: After 15 questions, all three agents evaluate the full conversation transcript and generate independent verdicts (Hire/Maybe/No Hire) with written reasoning, culminating in a final panel consensus.

## 🛠️ Tech Stack

### Backend (Java / Spring Boot)
- **Spring Boot 3.3**: Core framework, REST APIs, and Dependency Injection.
- **Spring Data JPA & PostgreSQL**: Persistent storage for Interviews, Agents, Transcripts, and Verdicts.
- **Flyway**: Automated database schema migrations.
- **Spring WebFlux (WebClient)**: Non-blocking HTTP client used to interact with Groq's APIs.
- **Apache PDFBox**: Server-side text extraction from uploaded PDF documents.
- **Groq API**: Blazing fast LLM inference (Llama 3.1 8B for fast conversational turns, Llama 3.3 70B for deep analysis, and Whisper for transcription).

### Frontend (React / Vite)
- **React + TypeScript**: Built with Vite for rapid development.
- **TailwindCSS**: Fully custom graphite "panel-room" design system (no standard colors).
- **Framer Motion**: Smooth entry animations and dynamic mic-breathing effects.
- **Web Audio API**: Real-time microphone frequency analysis.

## 🚀 Architecture & Turn-Sequencing

This project solves the engineering challenge of **latency compounding in multi-agent systems**. Because each agent's next question depends on hearing both the candidate's last answer *and* the other agents' prior questions, LLM calls must happen in strict sequence. 
- The backend tracks the conversation state in a relational database.
- It dynamically builds a specialized conversation history for whichever agent is "up next", inserting context from the other agents.
- **Groq's LPU inference engine** is used to ensure these sequential LLM calls happen in milliseconds, preventing awkward pauses in the voice conversation.

## ⚙️ Local Setup Instructions

### 1. Prerequisites
- Java 21+
- Node.js 18+
- PostgreSQL (running on port 5432)
- A [Groq API Key](https://console.groq.com/)

### 2. Database Setup
Create a PostgreSQL database named `ai_interviewer`:
```sql
CREATE DATABASE ai_interviewer;
```

### 3. Environment Variables
Create a `.env` file in the root directory (using `.env.example` as a template) and add your Groq API key:
```env
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/ai_interviewer
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=postgres
GROQ_API_KEY=your_groq_api_key_here
```

### 4. Start the Backend
From the root directory, run the Spring Boot application:
```bash
mvn spring-boot:run
```
*Flyway will automatically create the necessary database tables on startup.*

### 5. Start the Frontend
Open a new terminal, navigate to the `frontend` folder, install dependencies, and start Vite:
```bash
cd frontend
npm install
npm run dev
```

### 6. Run the App
Navigate to `http://localhost:5173` in your browser. Upload your JD and Resume, allow microphone permissions, and start the interview!

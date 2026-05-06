# AI-Powered Document & Multimedia Q&A Web Application

## Overview
This is a Full-Stack True RAG (Retrieval-Augmented Generation) application designed to seamlessly process, analyze, and answer questions across multiple file formats, bridging the gap between static documents and dynamic multimedia.

## Key Features
- **PDF Text Extraction:** Reliably parses and indexes textual content from uploaded PDF documents.
- **Audio/Video Transcription:** Leverages the Whisper API to generate high-accuracy, timestamped transcripts from media files.
- **Semantic Vector Search:** Employs `pgvector` for highly efficient semantic storage and contextual retrieval, driving the True RAG architecture.
- **Dynamic UI Playback:** Features a rich frontend interface providing dynamic UI playback using exact extracted timestamps for seamless media navigation.
- **High Reliability:** Engineered with **>95% automated unit test coverage** across backend services to guarantee production-grade stability.

## Tech Stack
- **Backend:** Spring Boot (Java)
- **Frontend:** React
- **Database:** PostgreSQL with `pgvector` extension
- **AI/LLM Framework:** LangChain4j
- **Media Processing:** JAVE2
- **External APIs:** Groq API (Llama 3 for LLM Chat & Whisper for media transcription)

## Setup Instructions

### Prerequisites
- Java 17+
- Node.js & pnpm
- Docker (for PostgreSQL database)

### Environment Variables
1. Backend: Create an `.env` file in the root or set the environment variables (e.g., `OPENAI_API_KEY`).
2. Frontend: Create a `.env` file in the `frontend` directory with `VITE_API_BASE_URL=http://localhost:8080/api` if needed.

---

## Running Instructions

### 1. Start the Database
You can quickly spin up the PostgreSQL database with the `pgvector` extension using Docker. Run the following command from the root directory:
```bash
docker compose up -d
```

### 2. Start the Backend
Open a terminal, navigate to the backend directory, and run the Spring Boot application using the Maven wrapper:
```bash
cd backend
./mvnw spring-boot:run
```

### 3. Start the Frontend
Open a new terminal, navigate to the frontend directory, install the dependencies, and start the development server:
```bash
cd frontend
pnpm install
pnpm run dev
```

---

## Testing Instructions

The backend is built with extensive automated unit tests aiming for **>95% test coverage**.
To run the tests and generate a coverage report:

```bash
cd backend
./mvnw clean test jacoco:report
```

You can view the test coverage report by opening `backend/target/site/jacoco/index.html` in your browser.

---

## API Documentation

### Authentication Endpoints
- `POST /api/auth/register` - Register a new user. Body: `{ "username": "user", "password": "password" }`
- `POST /api/auth/login` - Login and receive JWT. Body: `{ "username": "user", "password": "password" }`

### Media & Document Endpoints (Requires JWT)
- `POST /api/media/upload` - Upload PDF/Audio/Video file. Returns file metadata and starts async processing.

### Chat Endpoints (Requires JWT)
- `POST /api/chat/ask` - Ask a question against the processed knowledge base. Body: `{ "question": "your question" }`

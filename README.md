# Vahicle Assisent  AI Chatbot 🚗

A multilingual vehicle-maintenance assistant for a Sri Lankan vehicle services platform. Users describe a car problem (in **English, Sinhala, Tamil or Singlish**) and the bot gives short, preliminary guidance, urgency level, estimated cost in LKR, and the type of service centre to visit.

## Features
- Chat sessions with login / sign up (token-based auth)
- Understands English, Sinhala (සිංහල), Tamil (தமிழ்) and Singlish (e.g. *"brake eka weda nae"*)
- Symptom classifier + knowledge base of maintenance guides (engine noise, brakes, battery, overheating, etc.)
- Urgency levels (LOW / MEDIUM / HIGH) and cost estimates in LKR
- Optional local LLM through [Ollama](https://ollama.com) (free, no API key) with automatic fallback to the rule-based engine
- Safety policy: never gives a confirmed diagnosis, recommends a mechanic when safety is involved
- Frontend mock mode, so the UI runs without the backend

## Tech stack
| Part | Tech |
|---|---|
| Backend | Java 17, Spring Boot, Spring Security, Spring Data JPA, MySQL, Lombok |
| Frontend | React 18, Vite 5 |
| AI (optional) | Ollama (`llama3.2:3b`) |

## Project structure
```
chat-boat/
├── chatboat-backend/boat/     # Spring Boot API (port 8080)
│   └── src/main/
│       ├── java/com/ai/boat/  # controller, service, engine, entity, security, config
│       └── resources/ai/      # knowledge base (.md) + training-data.csv
└── chatbot-frontend/          # React + Vite UI (port 5173)
```

## Getting started

### Prerequisites
- JDK 17+
- Node.js 18+
- MySQL 8+ running on `localhost:3306`

### 1. Backend
```bash
cd chatboat-backend/boat

# set your DB password (Linux/macOS)
export DB_PASSWORD=your_mysql_password
# Windows PowerShell:  $env:DB_PASSWORD="your_mysql_password"

./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```
The database `boat_ai` is created automatically and the knowledge base is seeded on startup. API runs at `http://localhost:8080`.

**Environment variables**

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/boat_ai?...` | MySQL URL |
| `DB_USERNAME` | `root` | MySQL user |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `AI_PROVIDER` | `rule-based` | `rule-based` or `ollama` |
| `CORS_ORIGINS` | `http://localhost:5173` | Allowed frontend origin |
| `APP_SECRET` | placeholder | Token signing secret – **change in production** |

### 2. Frontend
```bash
cd chatbot-frontend
npm install
cp .env.example .env
npm run dev                   # http://localhost:5173
```
- `VITE_MOCK=true` → fake replies, no backend or login needed
- For the real backend set `VITE_MOCK=false` and `VITE_API_URL=http://localhost:8080`, then restart `npm run dev`

### 3. (Optional) Ollama
```bash
ollama pull llama3.2:3b
export AI_PROVIDER=ollama
```
If Ollama isn't running, the app falls back to the knowledge-base engine automatically.

## API
| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | Create account |
| POST | `/api/auth/login` | Log in, returns token |
| GET | `/api/assistant/sessions` | List chat sessions |
| POST | `/api/assistant/sessions` | Start a new session |
| GET | `/api/assistant/sessions/{id}` | Get a session with messages |
| POST | `/api/assistant/sessions/{id}/messages` | Send a message |
| DELETE | `/api/assistant/sessions/{id}` | Delete a session |

## Improving the bot
- Add guides in `config/DataSeeder.java` (English / Sinhala / Tamil)
- Add training phrases in `src/main/resources/ai/training-data.csv` (`guide-slug,example sentence`), then restart

## Disclaimer
The bot gives preliminary guidance only, not a confirmed diagnosis. Always have a qualified mechanic inspect the vehicle.

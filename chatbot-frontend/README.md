# Vahana AI Chatbot – Frontend (React + Vite)

    npm install
    cp .env.example .env      # VITE_MOCK=true = fake replies, no backend, no login
    npm run dev               # http://localhost:5173

Real backend: set VITE_MOCK=false and VITE_API_URL=http://localhost:8080, restart `npm run dev`.
You will see a Sign up / Log in screen first (the backend has /api/auth/register and /api/auth/login).

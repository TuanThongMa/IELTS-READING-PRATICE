# IELTS Academic Reading Practice

Project source for the IELTS Academic Reading practice system. Product and data decisions are recorded in [`docs/`](docs/).

## Local development

- Frontend: `cd frontend` then `npm install` and `npm run dev`
- Backend and PostgreSQL: `docker compose up --build`
- Health check: `http://localhost:8080/actuator/health`

Docker Compose supplies the backend database connection using the same `POSTGRES_DB`, `POSTGRES_USER`, and `POSTGRES_PASSWORD` values as PostgreSQL. The defaults are for local development only. Flyway runs migrations from `backend/src/main/resources/db/migration` when the backend starts. For pgAdmin, connect to `localhost:5433` using the configured database and credentials. Change the schema through new migration files, not manual pgAdmin edits; never edit a migration already applied to a persistent database.

The development frontend uses Vite's proxy for `/auth`, `/me`, and `/api` so requests and session cookies share the browser origin. Visit the URL printed by Vite. For email verification, set `SPRING_MAIL_USERNAME` and `SPRING_MAIL_PASSWORD` in the root `.env` to the sending Gmail address and its app password. Compose passes these values to the backend. The registration screen sends a six-digit code valid for ten minutes. Users can request another code after sixty seconds. Confirming the code creates a learner account; login uses a server session and CSRF token. For HTTPS deployments set `SESSION_COOKIE_SECURE=true`; deployment hardening, login rate limiting, and password reset remain future work.

The app includes passage and full-test practice, results and history, admin authoring and publishing, vocabulary notes, and PDF import review.

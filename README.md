# Signboard — AI Builds My Website

A small-business owner types a business name and city, adds links, notes and photos, and Signboard
researches the business, writes the site with Gemini, and publishes it at `/s/{slug}`.

Stack: React 18 + Vite 5 + react-bootstrap (frontend), Spring Boot 3.5 on Java 21 (backend), MySQL 8.4 with Flyway,
and Google Gemini called from the backend only.

> **Status: Phase 2 of 5** — sources, uploads, and the AI build: menu photos read with Gemini vision, web research
> with Google Search, facts and menu extracted as JSON and verified in code, conflict questions, and AI wording.
> The builder screens use the v4 design (light and dark themes). Site design and the public page come in Phase 3.
> The full README (tunnels, usage) is completed in Phase 5.

## Requirements
- Java 21 (a JDK; Maven is not needed, the project ships the Maven wrapper)
- Node.js 18+ (20 or 22 recommended)
- MySQL 8.4 (8.0+ works)

## Setup
1. **Database.** Create a database and a user (Flyway creates the tables on first start):
   ```sql
   CREATE DATABASE signboard_app CHARACTER SET utf8mb4;
   CREATE USER 'signboard'@'localhost' IDENTIFIED BY 'choose-a-password';
   GRANT ALL ON signboard_app.* TO 'signboard'@'localhost';
   ```
2. **Environment.** Copy `.env.example` to `.env` in the project root and fill in at least
   `DB_USER` and `DB_PASSWORD` (`DB_URL` already points at `localhost:3306/signboard_app`).
   The backend reads `.env` from the project root or from `backend/`. Real environment variables win.
3. **Backend** (port 8080). No Maven install needed, the wrapper downloads it:
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run        # Windows PowerShell
   ./mvnw spring-boot:run             # macOS / Linux
   ```
   Or in Eclipse: *File > Import > Maven > Existing Maven Projects*, pick the `backend` folder, then right-click
   `SignboardApplication` and choose *Run As > Java Application*. Keep `.env` in the project root or in `backend/`.
4. **Frontend** (port 5173; forwards `/api` and `/files` to the backend):
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Open http://localhost:5173.

## Gemini
Get a key at https://aistudio.google.com/apikey and put it in `.env` as `GEMINI_API_KEY`.
`GEMINI_MODEL` defaults to `gemini-flash-latest`, an alias Google keeps pointed at the current Flash model. Set a specific model name (for example `gemini-3.8-flash`) to pin it. The key is only used by the backend, sent in the `x-goog-api-key` header.

## How a build works (Phase 2)
`POST /api/sites/{id}/build` starts a background build; the Confirm step polls `GET /api/sites/{id}` and shows
`content.build.steps`:
1. **Read menu photos and PDFs** with Gemini vision (transcribed word for word).
2. **Read your links** (Instagram/Facebook usually block this; the reason is shown).
3. **Research the web** with Google Search grounding.
4. **Extract facts and menu** as JSON. Code then checks that every phone, email, address, hours, website, item name
   and price is really written in a source. Anything that is not is dropped.
5. **Check for disagreements.** If sources give different values, or two businesses share the name, the build stops
   and asks. Answers go to `POST /api/sites/{id}/resolve` as `{"answers": {"<conflictId>": "<option value or empty>"}}`
   and are remembered on the next build.
6. **Write the wording** (headline, about, section headings). Code removes any phone, email, link or price from the
   AI's text and puts back the exact business name you typed.

## Tests
```powershell
cd backend
.\mvnw.cmd test
```

# Signboard — AI Builds My Website

A small-business owner types a business name and city, adds links, notes and photos, and Signboard
researches the business, writes the site with Gemini, and publishes it at `/s/{slug}`.

Stack: React 18 + Vite 5 + react-bootstrap (frontend), Spring Boot 3.5 on Java 21 (backend), MySQL 8.4 with Flyway,
and Google Gemini called from the backend only.

> **Status: Phase 4 of 5** — sources, uploads, the AI build (vision, web research, verified facts, conflict
> questions, wording), the design and the public page (seven hand-built looks, picked by Gemini and checked in code),
> and now the live editor: edit in place, reorder sections, undo and redo, rewrite one section with AI, publish.
> The password gate, DECISIONS.md and the full README come in Phase 5.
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
`GEMINI_MODEL` defaults to `gemini-flash-latest`, an alias Google keeps pointed at the current Flash model. Set a specific model name to pin it. The key is only used by the backend, sent in the `x-goog-api-key` header.

Free keys have small per-model quotas, so a build spreads its calls:
- `GEMINI_MODEL` reads menu photos and does the web research.
- `GEMINI_MODEL_LIGHT` (default `gemini-flash-lite-latest`) extracts facts, writes the wording and picks the design.
  Each model has its own free quota. If the light model is not available to your key, the main model is used.
- `GEMINI_MIN_GAP_MS` (default 2000) spaces calls out to stay under the requests-per-minute limit.
- `GEMINI_TIMEOUT_SECONDS` (default 240) is how long one answer may take.
- On HTTP 429 the backend waits as long as Gemini asks (up to a minute) and retries. A used-up **daily** quota is not
  retried. Web research and menu photos are then skipped with a warning and the build carries on with your own
  sources; menu photos that were skipped are read on the next build.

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

7. **Pick the design.** Gemini looks at the business and up to 12 of its photos and picks from fixed options only
   (see below). If Gemini is unavailable, code picks a look from the business type, so the build still finishes.

## Design and the public page (Phase 3)
The looks are Signboard's own design system, built by hand from the design skills (Hallmark, design-taste-frontend,
impeccable, frontend-design, unslop-anything, emil, gsap). Each look is adapted from a Hallmark theme:

| Look | For | From Hallmark |
| --- | --- | --- |
| Garden | bakeries, tea and sweet shops, grocers, florists | Garden |
| Cellar | restaurants, cafes, bars, dessert places | Spore |
| Stall | street food, chaat, juice, snack counters | Halftone |
| Notice board | services, repairs, tuition, offices (the default) | Ink |
| Clinic | doctors, dentists, pharmacies, wellness | Dose |
| Atelier | salons, boutiques, tailors, studios | Studio |
| Workshop | hardware, garages, trades, gyms | Formwork |

- **Gemini only picks**: the look, one of its three accent colours, one of two display fonts, the hero style
  (`overlay`, `split`, `center`), the gallery layout (`grid`, `strip`, `mosaic`), the corner radius, the cover and about
  photos, the photo order and the section order. The rulebook is in `build/Prompts.java` (`designSystem()`).
- **Code checks everything** (`design/DesignValidator.java`): whitelists, photo ids that really belong to the site,
  a photo hero only when there is a photo, hex colours, and WCAG contrast (4.5:1 for text, 3:1 for focus rings) with
  safe fallbacks. The frontend checks again (`frontend/src/site/looks.js`), so a bad answer can never break a page.
- **Wording rules** from the skills are in the copy prompt and checked in code (`build/CopyRules.java`): no
  "welcome to", "nestled", "hidden gem" and similar phrases, no exclamation marks or em dashes, short headlines.
  If Gemini breaks them, it is asked once more.
- **Pages**: `GET /api/public/{slug}` (published sites only, no login), `GET /api/sites/{id}/preview` (the owner's
  preview, drafts too), `POST /api/sites/{id}/publish`, `POST /api/sites/{id}/unpublish`, and
  `POST /api/sites/{id}/redesign` (Redesign with AI: a new look, same words and facts).
- In the builder, the Confirm step has **Preview your site**. The preview bar can try any look (only you see it),
  redesign with AI, and publish. Published sites are at `/s/{slug}`; empty sections are hidden, the address opens
  Google Maps, the phone is `tel:` and the email is `mailto:`.

## The live editor (Phase 4)
Open a built site, go to step 3 **Edit** and press **Open the editor** (or **Edit** in the preview bar). The editor
is the real public page at `/sites/{id}/editor`:

- **Edit in place**: click any heading, line or contact detail (address, hours, phone, email, website) and type.
  Enter or clicking away keeps it, Escape puts it back. Contact details you type are stored as you typed them, with
  "You, in the editor" as their source. The AI never writes them.
- **Reorder**: drag sections in the **Sections** rail (mouse, pen or touch), press Alt with an arrow key on a
  section's name, or use the arrows on each section. The top of the page is always first and Contact always last.
  An order you set is kept when you use Redesign with AI.
- **Rewrite with AI** on a section (top of the page, About, menu title, photos, team, contact headings) asks Gemini
  for new wording for that section only. It shows up as an edit you can undo; nothing else on the page changes.
- **Undo, Redo, Reload** (Ctrl+Z, Ctrl+Shift+Z or Ctrl+Y, outside a text box). Reload throws away unsaved changes and
  loads the saved page. The bar shows *Unsaved changes* until you save; the browser warns before you leave.
- **Look** tries any of the seven looks; it is saved with the page. **Redesign with AI** picks a new one.
- **Save** (Ctrl+S) keeps a draft. **Save and publish** (or **Save and update live page**) puts it live at `/s/{slug}`.
- Step 4 **Publish** shows the public link, publishes or takes the page offline.

API: `PUT /api/sites/{id}/content` with any of `copy`, `facts`, `sectionOrder`, `look` and `publish: true`, and
`POST /api/sites/{id}/regenerate/{section}` with `{ "current": { field: text } }`, which returns the new wording and
saves nothing. Both answer 409 while a build is running.

## Tests
```powershell
cd backend
.\mvnw.cmd test
```

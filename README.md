# Signboard

Turn what a business already has (a name, a city, links, a PDF menu, photos) into an editable, publishable website.

Signboard researches the business, reads the files and links it is given, and writes the site with AI. It never invents facts. When sources disagree, or several businesses share a name, it asks the user instead of guessing.

Built with **Laravel**, **MySQL** and **Google Gemini**.

> Demo video: _add link here_
> Design and trade-off notes: see [DECISIONS.md](DECISIONS.md)

## What it does

1. **Intake.** The user enters a business name and a city. Links (website, Instagram, Google Maps and so on) and files (PDF, TXT, CSV, JPG, PNG, WEBP, up to 10 MB each) are optional.
2. **Reading sources.** PDFs and text files are parsed. Web pages are fetched and stripped to text. Social sites that block automated reading (Instagram, Facebook, LinkedIn, X) are marked `blocked` and never scraped. The user can paste those details in by hand.
3. **Web research.** Gemini searches the web (Google Search grounding) for the business. If search is unavailable, the build continues with the user's own sources and marks the search as `failed`.
4. **Fact extraction.** The AI extracts facts only from the collected sources and records where each one came from.
5. **Conflict handling.** The app stops and asks the user when:
   - more than one business matches the name, or
   - sources give different values for phone, email, address or hours.
6. **Writing.** Gemini writes the hero, about and services copy from the verified facts only. **Contact details are never written by the AI.** They come from the facts the user confirmed, and missing ones stay empty and are flagged.
7. **Editing.** The user can edit every field, and regenerate a single section (hero, about or services).
8. **Publishing.** One click publishes the site at a public URL: `/s/{slug}`.

Everything (sites, sources, conflicts and generated content) is stored in MySQL.

## Tech

| Part | Choice |
|---|---|
| Backend | Laravel (PHP 8.2+) |
| Database | MySQL |
| AI | Google Gemini API (REST, no SDK) |
| PDF reading | `smalot/pdfparser` |
| Frontend | Blade templates, plain CSS, a little vanilla JS (no build step) |

## Setup

You need PHP 8.2+, Composer and MySQL. On Windows, [Laragon](https://laragon.org) installs all three.

```bash
git clone <this-repo-url>
cd <repo-folder>

composer install
cp .env.example .env        # on Windows: copy .env.example .env
php artisan key:generate
```

Create an empty MySQL database named `ai_website_builder`, then edit `.env`:

```env
APP_NAME=Signboard

DB_CONNECTION=mysql
DB_HOST=127.0.0.1
DB_PORT=3306
DB_DATABASE=ai_website_builder
DB_USERNAME=root
DB_PASSWORD=

GEMINI_API_KEY=your_key_here
GEMINI_MODEL=your_model_here
```

Get a free key at <https://aistudio.google.com/apikey>. Google renames and retires models often, so check AI Studio for a current Flash model and put its exact ID in `GEMINI_MODEL`. A `404 model not found` error means the name needs updating.

Then:

```bash
php artisan migrate
php artisan storage:link
php artisan serve
```

Open <http://127.0.0.1:8000>.

**No API keys are committed.** The key lives only in `.env`, which is git-ignored. `.env.example` has the key left blank.

## How it is organised

```
app/
  Http/Controllers/SiteController.php   routes: intake, build, resolve, edit, publish
  Models/                               Site, Source, Conflict
  Services/
    GeminiService.php                   Gemini REST calls (search mode + JSON mode)
    SourceReader.php                    reads files and links, flags blocked sites
    SiteBuilder.php                     research, extract, detect conflicts, generate, regenerate
database/migrations/                    sites, sources, conflicts tables
resources/views/
  layouts/app.blade.php                 shared layout, light/dark theme, progress overlay
  sites/create.blade.php                landing page and intake form
  sites/show.blade.php                  sources, questions, editor, publish
  sites/public.blade.php                the published website
public/css/app.css                      all styling (theme variables for light and dark)
```

### Data model

- **sites**: name, city, slug, generated `content` (JSON), `inputs` (JSON: extracted facts, verified values, chosen business), `status` (`draft` or `published`)
- **sources**: one row per file, link, web search or note, with extracted text and a status (`ok`, `blocked` or `failed`)
- **conflicts**: one row per open question (the field, the options with their sources, and the user's answer)

### Routes

| Method | Path | Purpose |
|---|---|---|
| GET | `/` | Landing page and intake form |
| POST | `/sites` | Create a site and save its sources |
| GET | `/sites/{site}` | Sources, questions, editor, publish |
| POST | `/sites/{site}/notes` | Add details by hand |
| POST | `/sites/{site}/build` | Research, extract, detect conflicts, generate |
| POST | `/sites/{site}/resolve` | Save the user's answers, then continue |
| PUT | `/sites/{site}` | Save edits |
| POST | `/sites/{site}/regenerate/{section}` | Regenerate `hero`, `about` or `services` |
| POST | `/sites/{site}/publish` | Make it live |
| GET | `/s/{slug}` | The public site |

## How the "never invent facts" rule is enforced

- The extraction step is told to use only the supplied sources, and to list every distinct value it finds with its source name.
- Disagreements are detected in code (phone numbers are compared by their last 10 digits), not left to the AI.
- The copywriting step only receives confirmed facts.
- Contact details are copied from confirmed facts into the page after generation. The AI never writes them.
- Anything missing is shown as blank and highlighted in the editor, so the user fills it in.

## Known limitations

- **No login.** Anyone who knows an edit URL (`/sites/{id}`) can open it. Fine for a demo, not for production.
- **Builds run inside one web request** (up to about a minute). There is no queue or background worker.
- **Images are stored and shown but not read.** The AI does not look at photos, and scanned (image-only) PDFs produce no text.
- **Social pages that block reading** need their details pasted in by hand.
- **Free Gemini quotas are small.** Repeated builds can hit a 429 rate limit. Web search is the part most likely to be limited, and the app falls back to the user's own sources if it fails.
- **No HEIC support** for photos.
- Published sites live on the same app under `/s/{slug}`. There are no custom domains.

See [DECISIONS.md](DECISIONS.md) for what was cut and what comes next.

# Signboard — AI Builds My Website

A Laravel 13 + MySQL app for small business owners. Give it a business name and city, add links, notes, photos or files, and it researches the business, writes a website with Gemini, lets you edit it right on the page, and publishes it to a public URL. Everything is stored in MySQL.

Built for the InstaWeb Labs (Websites.co.in) Full Stack internship assignment.

## What it does

1. **Create a site** from a business name and city.
2. **Add what you know:** website or social links, notes, photos, and files (menus, price lists, PDFs, photos of menus).
3. **Research and build.** The app searches the web (Gemini with Google Search), reads the links and files you gave it, reads menu photos with Gemini vision, and generates the site content.
4. **Never invents facts.** If two businesses share a name, or sources disagree, the app asks the owner to choose, and it warns when notes and sources use a different business name. If a social site blocks reading, it says so and uses what the owner typed. Missing details are left out, not made up.
5. **AI picks the look.** Gemini chooses the colour palette, fonts, hero style, gallery layout and where photos go. Code checks every choice (colour contrast, allowed fonts, allowed layouts), so a bad answer cannot break the page.
6. **Edit in a live preview.** Open the preview in its own tab and click any text to edit it. Drag sections and elements to reorder or place them freely (desktop). Undo, redo and reload buttons are included. You can rewrite a single section with AI, or ask for a new design.
7. **Publish.** The site gets a public address like `/s/your-business-abc12`. The contact heading is written by the AI to suit the type of business, and the address links to Google Maps.

## Requirements

- PHP 8.3+ with the extensions gd, mbstring, fileinfo, pdo_mysql and curl enabled (all are on by default in Laragon and XAMPP)
- Composer
- MySQL 8 (or MariaDB)
- A Gemini API key (https://aistudio.google.com)

## Setup

```bash
git clone https://github.com/23ce115/Signboard.git
cd Signboard
composer install
cp .env.example .env        # on Windows Command Prompt: copy .env.example .env
php artisan key:generate
```

Open `.env` and set:

```
APP_NAME=Signboard
APP_URL=http://127.0.0.1:8000

DB_DATABASE=signboard
DB_USERNAME=root
DB_PASSWORD=your MySQL password (empty if none)

GEMINI_API_KEY=your key here
GEMINI_MODEL=gemini-2.5-flash
```

Create an empty MySQL database with the name you put in `DB_DATABASE`, then:

```bash
php artisan migrate
php artisan storage:link
php artisan serve
```

Open http://127.0.0.1:8000.

**API keys are never committed.** `.env` is git-ignored and `.env.example` has the key left blank.

## Sharing a public link while developing

Published sites are served by the app, so they are only reachable while the app is running. To test from a phone or share a link, use a tunnel such as ngrok:

```bash
ngrok http 8000
```

Open the app through the `https://...` address ngrok shows (not 127.0.0.1) so the published link you copy is the public one. The app notices the tunnel and uses https links, so styles and photos load. The builder has no login, so share only the published `/s/...` links, not the builder address.

## Project layout

| Path | What it does |
|---|---|
| `app/Services/GeminiService.php` | Talks to Gemini: search grounding, JSON output, vision |
| `app/Services/SiteBuilder.php` | Collects facts, reads files and photos, generates and regenerates content |
| `app/Services/DesignService.php` | Asks Gemini for a design and validates every choice |
| `app/Http/Controllers/SiteController.php` | Pages, in-place saving, publishing |
| `resources/views/sites/public.blade.php` | The generated site and the live editor |
| `resources/views/sites/show.blade.php` | The builder page for one site |

## Known limits

See `DECISIONS.md` for what was cut and what comes next.

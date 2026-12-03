# Decisions

## Key choices

**Laravel + MySQL, plain Blade and vanilla JS.** The brief asked for Laravel and MySQL. I kept the front end to Blade, plain CSS and a little JavaScript so there is no build step and anyone can run it with `composer install`.

**Gemini for everything AI.** One provider keeps setup simple (one key). It does three jobs: web research (Google Search grounding), reading photos such as menus (vision), and writing the site as structured JSON.

**The AI must not invent facts.** This was the rule I cared about most. The prompt tells the model to use only what the owner or a real source supplied and to leave a field empty rather than guess. Owner notes are treated as the most trusted source. When sources disagree, or two businesses share a name, the app asks the owner instead of picking one. Blocked social sites are reported as blocked, with the reason shown on the page.

**AI chooses the design, code enforces it.** Gemini only *picks* from fixed options: palette, fonts, hero style, gallery layout, corner style, which photos go where. Code validates all of it (hex colours, WCAG contrast with a safe fallback, an allowed list of fonts and layouts). A bad model answer cannot produce an unreadable or broken page.

**Edit on the real page, not in a form.** The owner edits inside a live preview of the actual site, because a separate form hides what the visitor will see. Text is edited in place, sections and elements can be dragged, and the layout is saved as data (order and offsets) next to the content. On narrow screens free offsets are switched off so mobile layouts stay clean.

**Section-level regenerate and undo.** Rewriting one section with AI leaves the rest alone. Undo, redo and reload exist because drag and edit mistakes are easy to make.

**Secrets stay out of the repo.** The API key is read only from `.env`. `.env.example` has it blank.

**Public URL.** Publishing gives each site a slug address (`/s/name-abc12`) served by the same app. For the demo this is exposed with an ngrok tunnel, so it is reachable only while my laptop runs the app.

## What I cut

- **Permanent hosting.** The demo link depends on a local server and a tunnel. It is not production hosting.
- **User accounts and login.** Anyone who can open the builder can use it, so during the demo I share only the published site links. Accounts, with each owner seeing only their own sites, are not built.
- **Perfect photo choice.** The AI ranks photos by relevance and picks the hero photo, but it can still choose a weak one. The owner can drag photos into a better order.
- **Custom domains and SSL per site.** Sites live under one address with a slug.
- **Reading blocked social pages.** Instagram and Facebook often block automated reading. I report this honestly instead of working around it. Owners can paste text or upload screenshots instead.
- **Free drag on phones.** Free placement is desktop only; phones use the clean stacked layout.
- **Automated tests.** I checked behaviour by hand and with throwaway browser scripts, but the repo has no test suite.
- **Background jobs.** A build runs while the page waits. Slow Gemini calls or rate limits (HTTP 429) are retried, but a queue would be better.

## What's next

1. Deploy to a real server with MySQL, queues and HTTPS, and set keys in the host's environment.
2. Add real accounts, a login and per-owner site ownership.
3. Per-site custom domains.
4. Version history for each site, so an owner can roll back past a single undo.
5. A test suite around the builder and the design validator.
6. Better source handling: show which fact came from which source, and let the owner pin facts.
7. Image optimisation and an image-generation fallback when an owner has no photos.

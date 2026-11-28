# DECISIONS

Notes on the choices I made while building Signboard, what I left out, and what I would do next.

## Key choices

**1. Facts first, copy second.**
The AI does two separate jobs. First it extracts facts from the sources and records where each one came from. Only after that is it asked to write copy, and it only sees the confirmed facts. Keeping the jobs apart means I can stop between them and ask the user, which is how the golden rule ("never invent facts, if unsure ask") gets enforced.

**2. Contact details never pass through the AI's writing step.**
Phone, email, address and hours are copied from confirmed facts into the page after generation. The AI cannot make up a phone number because it never writes one. If a fact is missing, the field stays empty and is highlighted in the editor so the user fills it in.

**3. Conflicts are detected in code, not by asking the AI.**
The extraction step lists every distinct value it finds for each fact with its source. My code then compares them (phone numbers by their last 10 digits, other fields by lowercase text). If there is more than one value, or more than one business matches the name, the build stops and shows the user a question with the sources next to each option. The user can also type their own answer.

**4. Blocked sites are flagged, not bypassed.**
Instagram, Facebook, LinkedIn and X are marked `blocked` without trying to scrape them. Getting around their protections would be fragile and not mine to do. The user is told which link could not be read and can paste the details in by hand, and those notes are treated as a source like any other.

**5. Web search is helpful but not required.**
Web research uses Gemini with Google Search grounding. Free keys can run out of search quota, so if the search call fails the build continues with the user's own sources and shows the search as `failed`. If there are no readable sources at all, the app says so and asks for details instead of guessing.
Web search status on my key while testing: **[FILL IN: worked / fell back to sources only]**

**6. Gemini over plain REST, with the model name in `.env`.**
I call the REST API through Laravel's HTTP client, so there is no SDK to install. The model name is a setting because Google retires models often (the one I started with returned a 404 for new users partway through the build). Model used: **[FILL IN]**.
The search call and the JSON call are separate because search grounding cannot always be combined with JSON output.

**7. Laravel + Blade, no frontend framework.**
The brief says any frontend. The app is a handful of server-rendered pages, so Blade with plain CSS and a little vanilla JavaScript is enough and there is no build step to break. The CSS uses theme variables, which is how the light and dark modes work.

**8. Three tables, JSON where the shape varies.**
`sites`, `sources` and `conflicts`. Generated content and extracted facts are JSON columns, because the sections can change without a migration each time. Sources and conflicts are real tables because I query them (for example, "any unanswered conflicts for this site?").

**9. One request per build, with a visible progress screen.**
A build takes up to about a minute. I kept it as one request and added a progress overlay so it does not look frozen, instead of adding a queue and worker for a first version.

**10. Publishing is a status flag.**
Publishing sets `status = published` and the site is served at `/s/{slug}`. The slug has a random suffix so two businesses with the same name do not collide.

## What I cut

- **Login and accounts.** Anyone with a site's edit URL can open it. Fine for a demo, not safe for real use.
- **Reading photos.** Uploaded images are stored and shown in the site (first one as the hero, the rest as a gallery), but the AI does not read them. A menu photo will not become menu items. Scanned, image-only PDFs also give no text. **[UPDATE if image reading gets added]**
- **Background jobs.** No queue, so a very slow build can time out.
- **Custom domains.** Published sites live under the same app.
- **Automated tests.** I tested by hand on real businesses instead.
- **HEIC photos** (iPhone format) are rejected.
- **Smarter matching for conflicts.** Address and hours are compared as lowercase text, so "12 MG Road" and "12, M.G. Road" would be flagged as a conflict. That errs on the side of asking, which I preferred to silently merging.

## Limits worth knowing

- "Confirmed" means the sources agree or the user chose a value. It does not prove the fact is true. If two bad sources agree, the app will not catch it.
- The AI can still misread a source. That is why the user can edit everything and regenerate any section.
- Free Gemini quotas are small, so repeated builds can hit a 429.

## What's next

1. **Read photos with Gemini**, so a menu photo or a signboard photo becomes real content.
2. **Accounts**, so each owner can only see their own sites.
3. **Move builds to a queue** with live progress.
4. **Better conflict matching** (normalise addresses and opening hours before comparing).
5. **Show the source next to each fact in the editor**, so the owner can see where it came from.
6. **Themes for the published site**, plus custom domains.
7. **Automated tests** for conflict detection and the "contact details are never AI-written" rule.

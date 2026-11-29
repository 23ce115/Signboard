<?php
namespace App\Services;
use App\Models\Site;
use Illuminate\Support\Facades\Storage;

class SiteBuilder
{
    public function __construct(private GeminiService $ai, private DesignService $designer) {}

    /** Capitalise the first letter of an item name (cement -> Cement). */
    private static function tidyName(string $n): string
    {
        return $n === '' ? $n : mb_strtoupper(mb_substr($n, 0, 1)) . mb_substr($n, 1);
    }

    /** If the sources call the business something different from the name the owner typed, say so. */
    public function nameWarning(Site $site, array $ex): string
    {
        $norm = fn ($s) => preg_replace('/[^a-z0-9]+/', '', mb_strtolower((string) $s));
        $mine = $norm($site->business_name);
        $other = collect($ex['names_used'] ?? [])->pluck('value')->filter()
            ->filter(fn ($v) => $norm($v) !== '' && $norm($v) !== $mine
                && !str_contains($norm($v), $mine) && !str_contains($mine, $norm($v)))
            ->unique()->values();
        if ($other->isEmpty()) return '';
        return ' Warning: your notes or sources also call the business "' . $other->implode('", "')
            . '", but the site uses "' . $site->business_name . '". Check which name is right.';
    }

    /** Tidy a list of menu categories: drop empty items and empty categories, trim text. */
    public static function cleanCategories(array $cats): array
    {
        return collect($cats)->filter(fn ($x) => is_array($x))->map(function ($cat) {
            $items = collect($cat['items'] ?? [])->filter(fn ($x) => is_array($x))->map(fn ($i) => [
                'name' => self::tidyName(trim((string) ($i['name'] ?? ''))),
                'description' => trim((string) ($i['description'] ?? '')),
                'price' => preg_replace('/\\b(KG|Kg)\\b/', 'kg', trim((string) ($i['price'] ?? ''))),
                'ox' => max(-1200, min(1200, (int) ($i['ox'] ?? 0))), 'oy' => max(-1200, min(1200, (int) ($i['oy'] ?? 0))),
            ])->filter(fn ($i) => $i['name'] !== '')->values()->all();
            return ['name' => trim((string) ($cat['name'] ?? '')), 'items' => $items,
                'ox' => max(-1200, min(1200, (int) ($cat['ox'] ?? 0))), 'oy' => max(-1200, min(1200, (int) ($cat['oy'] ?? 0)))];
        })->filter(fn ($cat) => count($cat['items']) > 0)->values()->all();
    }

    /** Uses Gemini vision to turn menu photos into text. A failure only marks that photo as failed. */
    public function readMenuImages(Site $site): array
    {
        $errors = [];
        $site->load('sources');
        $mimes = ['jpg' => 'image/jpeg', 'jpeg' => 'image/jpeg', 'png' => 'image/png', 'webp' => 'image/webp'];

        foreach ($site->photos('menu') as $s) {
            if (!empty($s->text)) continue; // already read
            $ext = strtolower(pathinfo($s->path, PATHINFO_EXTENSION));
            try {
                $bytes = Storage::disk('public')->get($s->path);
                $text = $this->ai->vision(
                    "This is a photo of a menu or price list. Transcribe it exactly as written. "
                    . "Keep the section headings, then one line per item as: item | price. "
                    . "If an item has several prices (for example hot and cold columns), keep each price with its label. "
                    . "Keep the currency symbols. If anything is unreadable, write [unreadable] instead of guessing. "
                    . "Do not add items or prices that are not visible.",
                    $mimes[$ext] ?? 'image/jpeg',
                    $bytes
                );
                $s->update(['text' => mb_substr($text, 0, 20000), 'status' => trim($text) === '' ? 'failed' : 'ok']);
            } catch (\Throwable $e) {
                $s->update(['status' => 'failed']);
                $errors[] = $s->label . ': ' . mb_substr($e->getMessage(), 0, 220);
            }
        }
        return $errors;
    }

    public function research(Site $site): void
    {
        $chosen = $site->inputs['chosen'] ?? null;
        $prompt = "Find publicly available facts about the business \"{$site->business_name}\""
            . ($site->city ? " in {$site->city}" : '')
            . ($chosen ? ". It is specifically this one: {$chosen}" : '')
            . ". If more than one business matches this name, list each separately with its address. "
            . "For each give: address, phone, email, opening hours, services or products, short description, website, "
            . "and where you found each fact. Never guess; write 'not found' for missing items.";
        try {
            $text = $this->ai->research($prompt);
            $site->sources()->updateOrCreate(
                ['type' => 'web', 'label' => 'Web search'],
                ['text' => $text, 'status' => 'ok']
            );
        } catch (\Throwable $e) {
            $site->sources()->updateOrCreate(
                ['type' => 'web', 'label' => 'Web search'],
                ['text' => 'Reason: ' . mb_substr($e->getMessage(), 0, 160), 'status' => 'failed']
            );
        }
    }

    public function extract(Site $site): array
    {
        $site->load('sources');
        $src = $site->sources->where('status', 'ok')->filter(fn ($s) => $s->text)
            ->map(fn ($s) => "[SOURCE: {$s->label}]\n{$s->text}")->implode("\n\n");
        if (trim($src) === '') {
            throw new \RuntimeException('No readable sources. Web search is unavailable, so add details in "Add your own details" or upload a menu or file.');
        }
        $chosen = $site->inputs['chosen'] ?? null;

        $prompt = "You extract facts about ONE business using ONLY the sources below. Never invent anything.\n"
            . "Business: {$site->business_name}. City: {$site->city}.\n"
            . ($chosen ? "The correct business is: {$chosen}. Ignore the others.\n" : '')
            . "Return JSON exactly like:\n"
            . '{"candidates":[{"label":"","address":"","source":""}],'
            . '"names_used":[{"value":"","source":""}],'
            . '"facts":{"phone":[{"value":"","source":""}],"email":[],"address":[],"hours":[]},'
            . '"categories":[{"name":"","items":[{"name":"","price":"","description":""}]}],"about":""}' . "\n"
            . "Rules: names_used = every different name the sources use for this business itself (not people). candidates = distinct businesses matching the name (one entry if clearly one). "
            . "List EVERY distinct value found for each fact with its source label. "
            . "categories = the menu, products or services, grouped the way the sources group them "
            . "(for example Hot drinks, Cold drinks, Snacks). Use an empty category name if the sources do not group them. "
            . "Copy item names and prices exactly as written, including the currency symbol. "
            . "If an item has more than one price (for example hot and cold), put them in the price field "
            . "with their labels, like 'Hot 2.95 / Cold 3.50'. "
            . "Never add an item or a price that is not in the sources. If an item appears in several sources, list it once. "
            . "Use empty arrays when nothing is found.\n\nSOURCES:\n" . $src;
        return $this->ai->json($prompt);
    }

    public function detectConflicts(Site $site, array $ex): void
    {
        $site->conflicts()->delete();
        $in = $site->inputs ?? [];
        $in['verified'] = [];

        $cands = $ex['candidates'] ?? [];
        if (count($cands) > 1 && empty($in['chosen'])) {
            $site->conflicts()->create([
                'field' => 'business',
                'options' => collect($cands)->map(fn ($c) => [
                    'value' => trim(($c['label'] ?? '') . ' - ' . ($c['address'] ?? ''), ' -'),
                    'source' => $c['source'] ?? '',
                ])->values()->all(),
            ]);
            $site->update(['inputs' => $in]);
            return;
        }

        foreach (['phone', 'email', 'address', 'hours'] as $f) {
            $vals = collect($ex['facts'][$f] ?? [])->filter(fn ($x) => !empty($x['value']));
            $norm = fn ($v) => $f === 'phone'
                ? substr(preg_replace('/\D+/', '', $v), -10)
                : mb_strtolower(trim($v));
            $distinct = $vals->unique(fn ($x) => $norm($x['value']))->values();

            if ($distinct->count() === 1) {
                $in['verified'][$f] = $distinct[0]['value'];
            } elseif ($distinct->count() > 1) {
                $site->conflicts()->create([
                    'field' => $f,
                    'options' => $distinct->map(fn ($x) => [
                        'value' => $x['value'], 'source' => $x['source'] ?? '',
                    ])->all(),
                ]);
            }
        }
        $site->update(['inputs' => $in]);
    }

    private function facts(Site $site): array
    {
        $in = $site->inputs ?? [];
        $cats = self::cleanCategories($in['extracted']['categories'] ?? []);
        return [
            'business_name' => $site->business_name,
            'city' => $site->city,
            'contact' => $in['verified'] ?? [],
            // names only: prices and items are copied into the page by code, not written by the AI
            'menu_categories' => collect($cats)->map(fn ($c) => [
                'name' => $c['name'],
                'items' => collect($c['items'])->pluck('name')->take(40)->all(),
            ])->all(),
            'about_notes' => $in['extracted']['about'] ?? '',
            // written by the owner themselves, so it is safe to use as is
            'owner_notes' => mb_substr($site->sources()->where('type', 'note')->pluck('text')->implode("\n"), 0, 4000),
        ];
    }

    public function generate(Site $site): void
    {
        $prompt = "Write website copy for this business using ONLY these facts. Never invent services, prices, "
            . "years, awards or claims. If something is not provided, leave it out. Return JSON: "
            . '{"hero":{"headline":"","subheadline":"","cta":""},"about":{"title":"","body":""},'
            . '"services":{"title":"","intro":""}}' . "\n"
            . "services.title is a short heading for the menu or list of offerings. services.intro is one short sentence "
            . "about it that does not list prices or items.\n"
            . "Always call the business exactly \"{$site->business_name}\", even if a note spells it differently.\n"
            . "owner_notes were written by the owner. Put what they say (events, specialities, atmosphere, story) into about.body "
            . "in friendly, clear sentences, without adding anything that is not in them or in the other facts. "
            . "about.body should be 2 to 4 sentences when there is anything to say.\n"
            . "FACTS:\n" . json_encode($this->facts($site), JSON_UNESCAPED_UNICODE);
        $c = $this->ai->json($prompt);
        if (empty($c)) throw new \RuntimeException('The AI returned no content. Try again.');

        $in = $site->inputs ?? [];
        $c['services'] = [
            'title' => data_get($c, 'services.title') ?: 'What we offer',
            'intro' => (string) data_get($c, 'services.intro', ''),
            // items and prices come straight from the sources, never from the AI's writing
            'categories' => self::cleanCategories($in['extracted']['categories'] ?? []),
        ];
        $c['contact'] = $in['verified'] ?? []; // never written by the AI
        $site->update(['content' => $c]);
        $this->redesign($site); // choose colours, fonts and photo placement
    }

    /** Asks the AI to pick a fresh look. Never touches the words, menu or contact details. */
    public function redesign(Site $site): void
    {
        $c = $site->content ?? [];
        $old = $c['design'] ?? [];
        $c['design'] = $this->designer->design($site, $c);
        // the look is new, but the order the owner dragged things into stays
        if (!empty($old['order'])) $c['design']['order'] = $old['order'];
        foreach (['photo_order', 'hero_order', 'contact_order', 'team_order', 'offsets'] as $k) {
            // a fresh design brings a new photo order (most relevant photos first), so it replaces the old one
            if ($k === 'photo_order' && !empty($c['design']['photo_order'])) continue;
            if (!empty($old[$k])) $c['design'][$k] = $old[$k];
        }
        $site->update(['content' => $c]);
    }

    public function regenerate(Site $site, string $section): void
    {
        $c = $site->content ?? [];
        $current = $section === 'services'
            ? ['title' => data_get($c, 'services.title', ''), 'intro' => data_get($c, 'services.intro', '')]
            : ($c[$section] ?? []);
        $shape = $section === 'services' ? '{"services":{"title":"","intro":""}}' : "{\"{$section}\": ...}";

        $prompt = "Rewrite ONLY the \"{$section}\" section of this website with fresh wording. Use ONLY the facts. "
            . "Never invent anything. Return JSON like {$shape} with the same structure as CURRENT.\n"
            . "CURRENT: " . json_encode($current, JSON_UNESCAPED_UNICODE)
            . "\nFACTS: " . json_encode($this->facts($site), JSON_UNESCAPED_UNICODE);
        $new = $this->ai->json($prompt);
        if (empty($new[$section])) throw new \RuntimeException('The AI returned no content. Try again.');

        if ($section === 'services') {
            // only the heading and intro are rewritten; the menu items stay exactly as they are
            $c['services'] = array_merge($c['services'] ?? [], [
                'title' => data_get($new, 'services.title') ?: data_get($c, 'services.title', 'What we offer'),
                'intro' => (string) data_get($new, 'services.intro', ''),
            ]);
        } else {
            $c[$section] = $new[$section];
        }
        $site->update(['content' => $c]);
    }
}

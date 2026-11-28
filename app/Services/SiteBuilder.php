<?php
namespace App\Services;
use App\Models\Site;

class SiteBuilder
{
    public function __construct(private GeminiService $ai) {}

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
                ['text' => null, 'status' => 'failed']
            );
        }
    }

    public function extract(Site $site): array
    {
        $site->load('sources');
        $src = $site->sources->where('status', 'ok')->filter(fn($s) => $s->text)
            ->map(fn($s) => "[SOURCE: {$s->label}]\n{$s->text}")->implode("\n\n");
                if (trim($src) === '') {
            throw new \RuntimeException('No readable sources. Web search is unavailable, so add details in "Add details by hand" or upload a file.');
        }
        $chosen = $site->inputs['chosen'] ?? null;

        $prompt = "You extract facts about ONE business using ONLY the sources below. Never invent anything.\n"
            . "Business: {$site->business_name}. City: {$site->city}.\n"
            . ($chosen ? "The correct business is: {$chosen}. Ignore the others.\n" : '')
            . "Return JSON exactly like:\n"
            . '{"candidates":[{"label":"","address":"","source":""}],'
            . '"facts":{"phone":[{"value":"","source":""}],"email":[],"address":[],"hours":[]},'
            . '"services":[{"name":"","price":"","description":""}],"about":""}' . "\n"
            . "Rules: candidates = distinct businesses matching the name (one entry if clearly one). "
            . "List EVERY distinct value found for each fact with its source label. "
            . "Prices only if stated in the sources. Use empty arrays when nothing is found.\n\nSOURCES:\n" . $src;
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
                'options' => collect($cands)->map(fn($c) => [
                    'value' => trim(($c['label'] ?? '') . ' - ' . ($c['address'] ?? ''), ' -'),
                    'source' => $c['source'] ?? '',
                ])->values()->all(),
            ]);
            $site->update(['inputs' => $in]);
            return;
        }

        foreach (['phone', 'email', 'address', 'hours'] as $f) {
            $vals = collect($ex['facts'][$f] ?? [])->filter(fn($x) => !empty($x['value']));
            $norm = fn($v) => $f === 'phone'
                ? substr(preg_replace('/\D+/', '', $v), -10)
                : mb_strtolower(trim($v));
            $distinct = $vals->unique(fn($x) => $norm($x['value']))->values();

            if ($distinct->count() === 1) {
                $in['verified'][$f] = $distinct[0]['value'];
            } elseif ($distinct->count() > 1) {
                $site->conflicts()->create([
                    'field' => $f,
                    'options' => $distinct->map(fn($x) => [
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
        return [
            'business_name' => $site->business_name,
            'city' => $site->city,
            'contact' => $in['verified'] ?? [],
            'services' => $in['extracted']['services'] ?? [],
            'about_notes' => $in['extracted']['about'] ?? '',
        ];
    }

    public function generate(Site $site): void
    {
        $prompt = "Write website copy for this business using ONLY these facts. Never invent services, prices, "
            . "years, awards or claims. If something is not provided, leave it out. Return JSON: "
            . '{"hero":{"headline":"","subheadline":"","cta":""},"about":{"title":"","body":""},'
            . '"services":{"title":"","items":[{"name":"","description":"","price":""}]}}'
            . "\nFACTS:\n" . json_encode($this->facts($site), JSON_UNESCAPED_UNICODE);
        $c = $this->ai->json($prompt);
        if (empty($c)) throw new \RuntimeException('The AI returned no content. Try again.');
        $c['contact'] = $site->inputs['verified'] ?? []; // never written by the AI
        $site->update(['content' => $c]);
    }

    public function regenerate(Site $site, string $section): void
    {
        $c = $site->content ?? [];
        $prompt = "Rewrite ONLY the \"{$section}\" section of this website with fresh wording. Use ONLY the facts. "
            . "Never invent anything. Return JSON like {\"{$section}\": ...} with the same structure as CURRENT.\n"
            . "CURRENT: " . json_encode($c[$section] ?? [], JSON_UNESCAPED_UNICODE)
            . "\nFACTS: " . json_encode($this->facts($site), JSON_UNESCAPED_UNICODE);
        $new = $this->ai->json($prompt);
        if (empty($new[$section])) throw new \RuntimeException('The AI returned no content. Try again.');
        $c[$section] = $new[$section];
        $site->update(['content' => $c]);
    }
}
<?php
namespace App\Services;
use Illuminate\Support\Facades\Http;

class GeminiService
{
    private function call(array $body): array
    {
        $url = 'https://generativelanguage.googleapis.com/v1beta/models/'
             . config('services.gemini.model') . ':generateContent';
        $res = Http::withHeaders(['x-goog-api-key' => config('services.gemini.key')])
            ->timeout(90)->post($url, $body);
        if ($res->failed()) throw new \RuntimeException('Gemini error ' . $res->status() . ': ' . ($res->body() ?: 'empty response (check API key, model name, internet)'));
        return $res->json();
    }

    private function text(array $r): string
    {
        return collect($r['candidates'][0]['content']['parts'] ?? [])->pluck('text')->implode('');
    }

    /** Web research using Google Search grounding. Returns plain text. */
    public function research(string $prompt): string
    {
        return $this->text($this->call([
            'contents' => [['parts' => [['text' => $prompt]]]],
            'tools' => [['google_search' => new \stdClass()]],
        ]));
    }

    /** Structured output. Returns decoded JSON. */
    public function json(string $prompt): array
    {
        $r = $this->call([
            'contents' => [['parts' => [['text' => $prompt]]]],
            'generationConfig' => ['responseMimeType' => 'application/json'],
        ]);
        return json_decode($this->text($r), true) ?? [];
    }
}
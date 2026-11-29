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
            ->timeout(90)
            ->retry(2, 20000, fn ($e) => ($e->response?->status() === 429), throw: false)
            ->post($url, $body);
        if ($res->failed()) {
            throw new \RuntimeException('Gemini error ' . $res->status() . ': '
                . ($res->body() ?: 'empty response (check API key, model name, internet)'));
        }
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
        $data = json_decode($this->text($r), true);
        return is_array($data) ? $data : [];
    }

    /** Structured output where the model also sees some images, labelled Photo 1, Photo 2 and so on. */
    public function jsonWithImages(string $prompt, array $images): array
    {
        $parts = [['text' => $prompt]];
        foreach (array_values($images) as $i => $img) {
            $parts[] = ['text' => 'Photo ' . ($i + 1) . ':'];
            $parts[] = ['inline_data' => ['mime_type' => $img['mime'], 'data' => base64_encode($img['bytes'])]];
        }
        $r = $this->call([
            'contents' => [['parts' => $parts]],
            'generationConfig' => ['responseMimeType' => 'application/json'],
        ]);
        $data = json_decode($this->text($r), true);
        return is_array($data) ? $data : [];
    }

    /** Reads an image (for example a photo of a menu) and returns plain text. */
    public function vision(string $prompt, string $mime, string $bytes): string
    {
        return $this->text($this->call([
            'contents' => [['parts' => [
                ['text' => $prompt],
                ['inline_data' => ['mime_type' => $mime, 'data' => base64_encode($bytes)]],
            ]]],
        ]));
    }
}

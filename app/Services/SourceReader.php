<?php
namespace App\Services;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Http;
use Smalot\PdfParser\Parser;

class SourceReader
{
    private const BLOCKING_HOSTS = ['instagram.com', 'facebook.com', 'linkedin.com', 'x.com', 'twitter.com'];

    public function file(UploadedFile $f): array
    {
        $ext = strtolower($f->getClientOriginalExtension());
        try {
            if ($ext === 'pdf') {
                $text = (new Parser())->parseFile($f->getRealPath())->getText();
            } elseif (in_array($ext, ['txt', 'csv'])) {
                $text = file_get_contents($f->getRealPath());
            } else {
                return ['text' => null, 'status' => 'ok']; // images: stored, not read
            }
            return ['text' => mb_substr($text, 0, 20000), 'status' => 'ok'];
        } catch (\Throwable $e) {
            return ['text' => null, 'status' => 'failed'];
        }
    }

    public function link(string $url): array
    {
        $host = parse_url($url, PHP_URL_HOST) ?? '';
        foreach (self::BLOCKING_HOSTS as $h) {
            if (str_contains($host, $h)) return ['text' => null, 'status' => 'blocked'];
        }
        try {
            $res = Http::timeout(15)->withUserAgent('Mozilla/5.0')->get($url);
            if (!$res->successful()) return ['text' => null, 'status' => 'blocked'];
            $html = preg_replace('#<(script|style)[^>]*>.*?</\1>#si', '', $res->body());
            $text = trim(preg_replace('/\s+/', ' ', strip_tags($html)));
            return ['text' => mb_substr($text, 0, 15000), 'status' => 'ok'];
        } catch (\Throwable $e) {
            return ['text' => null, 'status' => 'failed'];
        }
    }
}

<?php
namespace App\Services;

use App\Models\Site;
use Illuminate\Support\Facades\Storage;

/**
 * Lets the AI choose how a site looks (colours, fonts, layouts, which photo goes where).
 * The AI only picks; this class checks every choice so a bad answer can never break the page.
 */
class DesignService
{
    public const HEADING_FONTS = ['Fraunces', 'Playfair Display', 'Poppins', 'Montserrat', 'Oswald', 'Lora', 'Space Grotesk', 'DM Serif Display'];
    public const BODY_FONTS = ['DM Sans', 'Inter', 'Lato', 'Work Sans', 'Nunito'];
    public const HEROES = ['overlay', 'center', 'split'];
    public const GALLERIES = ['masonry', 'mosaic', 'strip'];
    public const RADII = ['sharp' => '2px', 'soft' => '12px', 'round' => '24px'];

    public function __construct(private GeminiService $ai) {}

    public static function defaults(): array
    {
        return [
            'mood' => '',
            'palette' => ['paper' => '#f7f2e9', 'card' => '#fffdf8', 'ink' => '#26221c', 'brand' => '#1f5c4a', 'accent' => '#d4602a'],
            'fonts' => ['heading' => 'Fraunces', 'body' => 'DM Sans'],
            'hero' => 'overlay', 'gallery' => 'masonry', 'radius' => 'soft',
            'cover_id' => null, 'about_id' => null, 'order' => ['about', 'menu', 'gallery', 'team'], 'photo_order' => [], 'hero_order' => ['headline', 'sub', 'cta'],
            'contact_order' => ['phone', 'email', 'address', 'hours'], 'team_order' => [], 'offsets' => [],
        ];
    }

    /** Ask Gemini to design the site. Falls back to defaults on any failure. */
    public function design(Site $site, array $content): array
    {
        $photos = $site->photos('gallery')->values();
        $images = [];
        foreach ($photos->take(8) as $p) {
            $bytes = $this->thumb($p->path);
            if ($bytes) $images[] = ['mime' => 'image/jpeg', 'bytes' => $bytes, 'id' => $p->id];
        }

        $has = [
            'menu' => !empty(data_get($content, 'services.categories')),
            'team' => $site->photos('team')->count() > 0,
            'photos' => count($images),
        ];
        $prompt = "You are a web designer. Choose a look for a small business website that fits its type and vibe, "
            . "using the photos if any (match colours to the photos). Business: {$site->business_name}"
            . ($site->city ? ", {$site->city}" : '') . ".\nAbout: " . data_get($content, 'about.body', '') . "\n"
            . "Return JSON exactly like: {\"mood\":\"3 words\",\"palette\":{\"paper\":\"#hex page background\",\"card\":\"#hex\","
            . "\"ink\":\"#hex text\",\"brand\":\"#hex main colour\",\"accent\":\"#hex button colour\"},"
            . "\"fonts\":{\"heading\":\"\",\"body\":\"\"},\"hero\":\"\",\"gallery\":\"\",\"radius\":\"\","
            . "\"cover\":0,\"about\":0,\"rank\":[]}\n"
            . "Rules: heading font one of [" . implode(', ', self::HEADING_FONTS) . "]; body font one of ["
            . implode(', ', self::BODY_FONTS) . "]; hero one of [" . implode(', ', self::HEROES) . "] (overlay = photo behind text, "
            . "center = centred text, split = text beside photo); gallery one of [" . implode(', ', self::GALLERIES) . "]; "
            . "radius one of [sharp, soft, round]. paper must be light or very dark with ink the opposite; keep text readable. "
            . "cover = number of the best wide, bright Photo for the top of the site that clearly shows what the business sells or does, "
            . "never a generic scenery photo; about = number of a different photo "
            . "that suits the About section (0 for none). rank = ALL photo numbers ordered by how well they show what this business sells or does, "
            . "most relevant first; photos unrelated to the business (random landscapes, roads, scenery) go last. A garage or gym suits bold fonts and dark colours; a café or bakery warm "
            . "and soft; a salon or boutique elegant. Available: " . json_encode($has);

        try {
            $raw = $images ? $this->ai->jsonWithImages($prompt, $images) : $this->ai->json($prompt);
        } catch (\Throwable $e) {
            return self::defaults();
        }
        return self::clean($raw, $images);
    }

    /** Check every value the AI gave. Anything odd falls back to a safe default. */
    public static function clean(array $raw, array $images = []): array
    {
        $d = self::defaults();
        $pal = [];
        foreach ($d['palette'] as $k => $fallback) {
            $v = data_get($raw, "palette.$k");
            $pal[$k] = (is_string($v) && preg_match('/^#[0-9a-f]{6}$/i', $v)) ? strtolower($v) : $fallback;
        }
        // text must be readable on the page background and cards
        if (self::contrast($pal['ink'], $pal['paper']) < 4.5 || self::contrast($pal['ink'], $pal['card']) < 4.5) {
            $pal['ink'] = self::lum($pal['paper']) > 0.4 ? '#1d1b18' : '#f4f1ea';
        }
        // brand colour is used as text/lines on the paper, so it also needs enough contrast
        if (self::contrast($pal['brand'], $pal['paper']) < 3) {
            $pal['brand'] = $pal['ink'];
        }
        $pick = fn ($v, array $ok, $def) => in_array($v, $ok, true) ? $v : $def;
        $ids = array_column($images, 'id');
        $num = function ($n) use ($ids) {
            $n = (int) $n;
            return ($n >= 1 && $n <= count($ids)) ? $ids[$n - 1] : null;
        };
        $cover = $num($raw['cover'] ?? 0);
        $about = $num($raw['about'] ?? 0);
        if ($about === $cover) $about = null;

        // order of the movable sections, and of the gallery photos (set by dragging in the editor)
        $allowed = ['about', 'menu', 'gallery', 'team'];
        $ord = array_values(array_unique(array_filter((array) ($raw['order'] ?? []), fn ($x) => in_array($x, $allowed, true))));
        foreach ($allowed as $a) if (!in_array($a, $ord, true)) $ord[] = $a;
        $photoOrder = array_values(array_unique(array_filter(array_map('intval', (array) ($raw['photo_order'] ?? [])))));
        // the AI's relevance ranking is used only until the owner drags photos into their own order
        if (!$photoOrder && !empty($raw['rank'])) {
            $photoOrder = array_values(array_unique(array_filter(array_map($num, (array) $raw['rank']))));
        }

        // free positions (px) for hero parts, contact fields and team photos; only used on wide screens
        $offsets = [];
        foreach ((array) ($raw['offsets'] ?? []) as $k => $v) {
            if (is_string($k) && is_array($v) && count($v) >= 2
                && preg_match('/^(hero:(headline|sub|cta|img)|contact:(phone|email|address|hours|title)|member:\d+|gal:\d+|about:(title|body|photo)|menu:(title|intro)|gallery:title|team:title)$/', $k)) {
                $x = max(-1200, min(1200, (int) $v[0])); $y = max(-1200, min(1200, (int) $v[1]));
                if ($x || $y) $offsets[$k] = [$x, $y];
            }
        }

        $norm = function ($v, array $allowed) {
            $o = array_values(array_unique(array_filter((array) $v, fn ($x) => in_array($x, $allowed, true))));
            foreach ($allowed as $a) if (!in_array($a, $o, true)) $o[] = $a;
            return $o;
        };

        return [
            'mood' => mb_substr((string) ($raw['mood'] ?? ''), 0, 40),
            'palette' => $pal,
            'fonts' => [
                'heading' => $pick(data_get($raw, 'fonts.heading'), self::HEADING_FONTS, $d['fonts']['heading']),
                'body' => $pick(data_get($raw, 'fonts.body'), self::BODY_FONTS, $d['fonts']['body']),
            ],
            'hero' => $pick($raw['hero'] ?? '', self::HEROES, 'overlay'),
            'gallery' => $pick($raw['gallery'] ?? '', self::GALLERIES, 'masonry'),
            'radius' => $pick($raw['radius'] ?? '', array_keys(self::RADII), 'soft'),
            'cover_id' => $cover, 'about_id' => $about,
            'order' => $ord, 'photo_order' => $photoOrder,
            'hero_order' => $norm($raw['hero_order'] ?? [], ['headline', 'sub', 'cta']),
            'contact_order' => $norm($raw['contact_order'] ?? [], ['phone', 'email', 'address', 'hours']),
            'team_order' => array_values(array_unique(array_filter(array_map('intval', (array) ($raw['team_order'] ?? []))))),
            'offsets' => $offsets,
        ];
    }

    /** Turn a stored design into the values the public page needs. */
    public static function resolve(?array $design): array
    {
        $d = self::clean($design ?? [], []);
        // clean() drops photo ids when no images are passed, so restore them
        $d['cover_id'] = $design['cover_id'] ?? null;
        $d['about_id'] = $design['about_id'] ?? null;
        $p = $d['palette'];
        $dark = self::lum($p['paper']) < 0.2;
        $d['vars'] = [
            '--paper' => $p['paper'], '--card' => $p['card'], '--ink' => $p['ink'],
            '--muted' => self::mix($p['ink'], $p['paper'], .62),
            '--line' => self::mix($p['ink'], $p['paper'], .18),
            '--brand' => $p['brand'], '--accent' => $p['accent'],
            '--on-accent' => self::contrast('#ffffff', $p['accent']) >= 3.5 ? '#ffffff' : '#1a1a1a',
            '--on-brand' => self::contrast('#ffffff', $p['brand']) >= 3.5 ? '#ffffff' : '#1a1a1a',
            '--dark' => $dark ? self::mix('#000000', $p['paper'], .55) : self::mix('#000000', $p['brand'], .45),
            '--r' => self::RADII[$d['radius']],
            '--fh' => "'{$d['fonts']['heading']}'", '--fb' => "'{$d['fonts']['body']}'",
        ];
        $d['vars']['--dark-rgb'] = implode(',', self::rgb($d['vars']['--dark']));
        $d['font_url'] = 'https://fonts.googleapis.com/css2?family=' . str_replace(' ', '+', $d['fonts']['heading'])
            . ':wght@400;600;700&family=' . str_replace(' ', '+', $d['fonts']['body']) . ':wght@400;500;700&display=swap';
        return $d;
    }

    private function thumb(string $path): ?string
    {
        try {
            $bytes = Storage::disk('public')->get($path);
            if (!function_exists('imagecreatefromstring')) return $bytes;
            $im = @imagecreatefromstring($bytes);
            if (!$im) return null;
            $w = imagesx($im); $h = imagesy($im); $s = min(1, 512 / max($w, $h));
            $t = imagescale($im, max(1, (int) ($w * $s)), max(1, (int) ($h * $s)));
            ob_start(); imagejpeg($t, null, 75); return ob_get_clean();
        } catch (\Throwable $e) {
            return null;
        }
    }

    private static function rgb(string $h): array
    {
        $h = ltrim($h, '#');
        return [hexdec(substr($h, 0, 2)), hexdec(substr($h, 2, 2)), hexdec(substr($h, 4, 2))];
    }

    public static function lum(string $hex): float
    {
        [$r, $g, $b] = array_map(function ($v) {
            $v /= 255;
            return $v <= 0.03928 ? $v / 12.92 : pow(($v + 0.055) / 1.055, 2.4);
        }, self::rgb($hex));
        return 0.2126 * $r + 0.7152 * $g + 0.0722 * $b;
    }

    public static function contrast(string $a, string $b): float
    {
        $l1 = self::lum($a); $l2 = self::lum($b);
        return (max($l1, $l2) + 0.05) / (min($l1, $l2) + 0.05);
    }

    /** $t = share of colour $a in the mix. */
    public static function mix(string $a, string $b, float $t): string
    {
        $x = self::rgb($a); $y = self::rgb($b);
        return sprintf('#%02x%02x%02x', ...array_map(fn ($i) => (int) round($x[$i] * $t + $y[$i] * (1 - $t)), [0, 1, 2]));
    }
}

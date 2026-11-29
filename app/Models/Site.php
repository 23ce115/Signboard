<?php
namespace App\Models;
use Illuminate\Database\Eloquent\Model;

class Site extends Model
{
    protected $guarded = [];
    protected $casts = ['inputs' => 'array', 'content' => 'array', 'published_at' => 'datetime'];

    public function sources() { return $this->hasMany(Source::class); }
    public function conflicts() { return $this->hasMany(Conflict::class); }

    /** Content with services always shaped as categories (older sites stored a flat list). */
    public function pageContent(): array
    {
        $c = $this->content ?? [];
        $s = $c['services'] ?? [];
        if (empty($s['categories']) && !empty($s['items'])) {
            $s['categories'] = [['name' => '', 'items' => $s['items']]];
        }
        $s['categories'] = $s['categories'] ?? [];
        $c['services'] = $s;
        return $c;
    }

    /** Uploaded image sources with a given role (menu, gallery or team). */
    public function photos(string $role)
    {
        return $this->sources
            ->where('type', 'file')
            ->where('role', $role)
            ->filter(fn ($s) => $s->path && preg_match('/\.(jpe?g|png|webp)$/i', $s->path))
            ->values();
    }
}

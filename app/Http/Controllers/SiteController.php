<?php
namespace App\Http\Controllers;
use App\Models\Site;
use App\Services\SiteBuilder;
use App\Services\SourceReader;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;

class SiteController extends Controller
{
    public function create() { return view('sites.create'); }

    public function store(Request $r, SourceReader $reader)
    {
        $data = $r->validate([
            'business_name' => 'required|string|max:150',
            'city' => 'nullable|string|max:100',
            'links' => 'nullable|string',
            'google_url' => 'nullable|url',
            'files.*' => 'file|max:10240|mimes:pdf,txt,csv,jpg,jpeg,png,webp',
        ], [
            'business_name.required' => 'Please enter your business name.',
            'google_url.url' => 'That link doesn\'t look right. Paste the full address, starting with https://',
            'files.*.mimes' => 'Only PDF, TXT, CSV, JPG, PNG and WEBP files are accepted.',
            'files.*.file' => 'Only PDF, TXT, CSV, JPG, PNG and WEBP files are accepted.',
            'files.*.max' => 'Each file must be 10 MB or smaller.',
            'files.*.uploaded' => 'A file failed to upload. It may be too large. Try a smaller one.',
        ]);

        $site = Site::create([
            'slug' => Str::slug($data['business_name']) . '-' . Str::lower(Str::random(5)),
            'business_name' => $data['business_name'],
            'city' => $data['city'] ?? null,
            'inputs' => ['google_url' => $data['google_url'] ?? null],
        ]);

        $urls = collect(preg_split('/\s+/', $data['links'] ?? '', -1, PREG_SPLIT_NO_EMPTY));
        if ($data['google_url'] ?? null) $urls->push($data['google_url']);
        foreach ($urls->unique() as $url) {
            $site->sources()->create(['type' => 'link', 'label' => $url] + $reader->link($url));
        }

        foreach ($r->file('files', []) as $f) {
            $f->store("uploads/{$site->id}", 'public');
            $site->sources()->create(['type' => 'file', 'label' => $f->getClientOriginalName()] + $reader->file($f));
        }

        return redirect("/sites/{$site->id}");
    }

    public function show(Site $site)
    {
        $site->load('sources', 'conflicts');
        return view('sites.show', [
            'site' => $site,
            'open' => $site->conflicts->whereNull('resolved_value'),
        ]);
    }

    public function addNote(Request $r, Site $site)
    {
        $d = $r->validate(['note' => 'required|string|max:10000']);
        $site->sources()->create(['type' => 'note', 'label' => 'Note from user', 'text' => $d['note'], 'status' => 'ok']);
        return back()->with('ok', 'Note added. Re-run the build to use it.');
    }

    public function build(Site $site, SiteBuilder $b) { return $this->runBuild($site, $b); }

    private function runBuild(Site $site, SiteBuilder $b)
    {
        set_time_limit(300);
        try {
            $b->research($site);
            $ex = $b->extract($site);
            $in = $site->inputs ?? [];
            $in['extracted'] = $ex;
            $site->update(['inputs' => $in]);
            $b->detectConflicts($site, $ex);

            if ($site->conflicts()->whereNull('resolved_value')->doesntExist()) {
                $b->generate($site->fresh());
                return redirect("/sites/{$site->id}")->with('ok', 'Website generated.');
            }
            return redirect("/sites/{$site->id}")->with('ok', 'I need a few answers before writing anything.');
        } catch (\Throwable $e) {
            return redirect("/sites/{$site->id}")->with('error', $e->getMessage());
        }
    }

    public function resolve(Request $r, Site $site, SiteBuilder $b)
    {
        $in = $site->inputs ?? [];
        $businessAnswered = false;

        foreach ($site->conflicts()->whereNull('resolved_value')->get() as $c) {
            $val = trim($r->input("custom.{$c->id}") ?: $r->input("choice.{$c->id}", ''));
            if ($val === '') continue;
            $c->update(['resolved_value' => $val]);
            if ($c->field === 'business') { $in['chosen'] = $val; $businessAnswered = true; }
            else { $in['verified'][$c->field] = $val; }
        }
        $site->update(['inputs' => $in]);

        if ($businessAnswered) return $this->runBuild($site->fresh(), $b); // re-research the chosen one
        if ($site->conflicts()->whereNull('resolved_value')->exists()) {
            return back()->with('error', 'Please answer every question.');
        }
        try {
            $b->generate($site->fresh());
        } catch (\Throwable $e) {
            return back()->with('error', $e->getMessage());
        }
        return redirect("/sites/{$site->id}")->with('ok', 'Website generated.');
    }

    public function update(Request $r, Site $site)
    {
        $c = $site->content ?? [];
        $c['hero'] = $r->input('hero', []);
        $c['about'] = $r->input('about', []);
        $c['services'] = [
            'title' => $r->input('services.title', 'Services'),
            'items' => collect($r->input('items', []))->filter(fn($i) => !empty($i['name']))->values()->all(),
        ];
        $c['contact'] = $r->input('contact', []);
        $site->update(['content' => $c]);
        return back()->with('ok', 'Saved.');
    }

    public function regenerate(Site $site, string $section, SiteBuilder $b)
    {
        abort_unless(in_array($section, ['hero', 'about', 'services']), 404);
        set_time_limit(120);
        try { $b->regenerate($site, $section); }
        catch (\Throwable $e) { return back()->with('error', $e->getMessage()); }
        return back()->with('ok', ucfirst($section) . ' regenerated.');
    }

    public function publish(Site $site)
    {
        abort_unless($site->content, 422);
        $site->update(['status' => 'published', 'published_at' => now()]);
        return back()->with('ok', 'Published at ' . url('/s/' . $site->slug));
    }

    public function publicSite(string $slug)
    {
        $site = Site::where('slug', $slug)->where('status', 'published')->firstOrFail();
        $images = collect(Storage::disk('public')->files("uploads/{$site->id}"))
            ->filter(fn($p) => preg_match('/\.(jpe?g|png|webp)$/i', $p))
            ->map(fn($p) => asset('storage/' . $p));
        return view('sites.public', ['site' => $site, 'c' => $site->content, 'images' => $images]);
    }
}
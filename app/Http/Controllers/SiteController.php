<?php
namespace App\Http\Controllers;
use App\Models\Site;
use App\Services\DesignService;
use App\Services\SiteBuilder;
use App\Services\SourceReader;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;

class SiteController extends Controller
{
    private const ROLES = ['menu', 'gallery', 'team'];

    public function create() { return view('sites.create'); }

    private function fileMessages(): array
    {
        return [
            'business_name.required' => 'Please enter your business name.',
            'google_url.url' => 'That link doesn\'t look right. Paste the full address, starting with https://',
            'menu.*.mimes' => 'Menu files can be PDF, TXT, CSV, JPG, PNG or WEBP.',
            'photos.*.mimes' => 'Photos must be JPG, PNG or WEBP.',
            'team.*.mimes' => 'Photos must be JPG, PNG or WEBP.',
            'files.*.mimes' => 'Only PDF, TXT, CSV, JPG, PNG and WEBP files are accepted.',
            'menu.*.max' => 'Each file must be 10 MB or smaller.',
            'photos.*.max' => 'Each file must be 10 MB or smaller.',
            'team.*.max' => 'Each file must be 10 MB or smaller.',
            'files.*.max' => 'Each file must be 10 MB or smaller.',
            'menu.*.uploaded' => 'A file failed to upload. It may be too large. Try a smaller one.',
            'photos.*.uploaded' => 'A file failed to upload. It may be too large. Try a smaller one.',
            'team.*.uploaded' => 'A file failed to upload. It may be too large. Try a smaller one.',
            'files.*.uploaded' => 'A file failed to upload. It may be too large. Try a smaller one.',
        ];
    }

    /** Stores uploaded files for a site and records each one as a source with a role. */
    private function saveFiles(Site $site, array $files, string $role, SourceReader $reader): void
    {
        foreach ($files as $f) {
            $path = $f->store("uploads/{$site->id}", 'public');
            $read = $reader->file($f);
            $site->sources()->create([
                'type' => 'file',
                'role' => $role,
                'label' => $f->getClientOriginalName(),
                'path' => $path,
                'text' => $read['text'],
                'status' => $read['status'],
            ]);
        }
    }

    public function store(Request $r, SourceReader $reader)
    {
        $data = $r->validate([
            'business_name' => 'required|string|max:150',
            'city' => 'nullable|string|max:100',
            'links' => 'nullable|string',
            'google_url' => 'nullable|url',
            'menu.*' => 'file|max:10240|mimes:pdf,txt,csv,jpg,jpeg,png,webp',
            'photos.*' => 'file|max:10240|mimes:jpg,jpeg,png,webp',
            'team.*' => 'file|max:10240|mimes:jpg,jpeg,png,webp',
        ], $this->fileMessages());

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

        $this->saveFiles($site, $r->file('menu', []), 'menu', $reader);
        $this->saveFiles($site, $r->file('photos', []), 'gallery', $reader);
        $this->saveFiles($site, $r->file('team', []), 'team', $reader);

        return redirect("/sites/{$site->id}");
    }

    public function show(Site $site)
    {
        $site->load('sources', 'conflicts');
        $c = $site->pageContent();
        return view('sites.show', [
            'site' => $site,
            'c' => $c,
            'd' => DesignService::resolve($c['design'] ?? null),
            'photoList' => $site->photos('gallery'),
            'open' => $site->conflicts->whereNull('resolved_value'),
        ]);
    }

    public function addNote(Request $r, Site $site)
    {
        $d = $r->validate(['note' => 'required|string|max:10000']);
        $site->sources()->create(['type' => 'note', 'label' => 'Note from user', 'text' => $d['note'], 'status' => 'ok']);
        return back()->with('ok', 'Note added. Re-run the build to use it.');
    }

    /** Adds more files from the site page, each with a role. */
    public function addFiles(Request $r, Site $site, SourceReader $reader)
    {
        $role = $r->input('role');
        abort_unless(in_array($role, self::ROLES), 422);

        $mimes = $role === 'menu' ? 'pdf,txt,csv,jpg,jpeg,png,webp' : 'jpg,jpeg,png,webp';
        $r->validate(['files' => 'required|array', 'files.*' => "file|max:10240|mimes:{$mimes}"], $this->fileMessages());

        $this->saveFiles($site, $r->file('files', []), $role, $reader);
        return back()->with('ok', 'Files added.' . ($role === 'menu' ? ' Re-run the build to read them.' : ''));
    }

    /** Saves each photo's role and caption, and removes the ones that were ticked. */
    public function savePhotos(Request $r, Site $site)
    {
        foreach ($r->input('photo', []) as $id => $p) {
            $s = $site->sources()->where('type', 'file')->find($id);
            if (!$s || !$s->path) continue;

            if (!empty($p['remove'])) {
                Storage::disk('public')->delete($s->path);
                $s->delete();
                continue;
            }
            $role = in_array($p['role'] ?? '', self::ROLES) ? $p['role'] : $s->role;
            $changedToMenu = $role === 'menu' && $s->role !== 'menu';
            $s->update([
                'role' => $role,
                'caption' => mb_substr(trim((string) ($p['caption'] ?? '')), 0, 120),
                'status' => $changedToMenu ? 'ok' : $s->status,
            ]);
        }
        return back()->with('ok', 'Photos saved. If you moved one to Menu, re-run the build to read it.');
    }

    public function build(Site $site, SiteBuilder $b) { return $this->runBuild($site, $b); }

    private function runBuild(Site $site, SiteBuilder $b)
    {
        set_time_limit(300);
        try {
            $menuErrors = $b->readMenuImages($site);
            $b->research($site);
            $ex = $b->extract($site);
            $in = $site->inputs ?? [];
            $in['extracted'] = $ex;
            $nItems = collect(SiteBuilder::cleanCategories($ex['categories'] ?? []))->sum(fn ($k) => count($k['items']));
            $warn = ' Found ' . $nItems . ' menu item' . ($nItems === 1 ? '' : 's') . '.';
            if ($menuErrors) $warn .= ' Menu photo could not be read (' . implode('; ', $menuErrors) . ').';
            elseif ($site->photos('menu')->count() && !SiteBuilder::cleanCategories($ex['categories'] ?? []))
                $warn .= ' The menu photo was read but no items or prices could be found in it. Try a clearer, closer photo.';
            $warn .= $b->nameWarning($site, $ex);
            $site->update(['inputs' => $in]);
            $b->detectConflicts($site, $ex);

            if ($site->conflicts()->whereNull('resolved_value')->doesntExist()) {
                $b->generate($site->fresh());
                return redirect("/sites/{$site->id}")->with('ok', 'Website generated.' . $warn);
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
            'title' => $r->input('services.title', 'What we offer'),
            'intro' => $r->input('services.intro', ''),
            'categories' => SiteBuilder::cleanCategories($r->input('cats', [])),
        ];
        $c['contact'] = $r->input('contact', []);
        if ($r->has('design')) {
            $ids = $site->photos('gallery')->pluck('id')->all();
            $raw = $r->input('design', []);
            $old = $c['design'] ?? DesignService::defaults();
            $d = DesignService::clean($raw, []);
            $pick = fn ($v) => in_array((int) $v, $ids, true) ? (int) $v : null;
            $d['cover_id'] = $pick($raw['cover_id'] ?? null);
            $d['about_id'] = $pick($raw['about_id'] ?? null);
            $d['mood'] = $old['mood'] ?? '';
            $c['design'] = $d;
        }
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

    public function redesign(Site $site, SiteBuilder $b)
    {
        abort_unless($site->content, 422);
        set_time_limit(120);
        try { $b->redesign($site); }
        catch (\Throwable $e) { return back()->with('error', $e->getMessage()); }
        return back()->with('ok', 'New look chosen. Your words and menu were not changed.');
    }

    public function publish(Site $site)
    {
        abort_unless($site->content, 422);
        $site->update(['status' => 'published', 'published_at' => now()]);
        return back()->with('ok', 'Published at ' . url('/s/' . $site->slug));
    }

    private function renderSite(Site $site, bool $edit)
    {
        $site->load('sources');
        $c = $site->pageContent();
        $d = DesignService::resolve($c['design'] ?? null);
        $po = $d['photo_order'] ?? [];
        $gallery = $site->photos('gallery')->sortBy(function ($g) use ($po) {
            $i = array_search($g->id, $po, true);
            return $i === false ? 100000 + $g->id : $i;
        })->values();
        $to = $d['team_order'] ?? [];
        $team = $site->photos('team')->sortBy(function ($g) use ($to) {
            $i = array_search($g->id, $to, true);
            return $i === false ? 100000 + $g->id : $i;
        })->values();
        return view('sites.public', [
            'site' => $site,
            'c' => $c,
            'd' => $d,
            'gallery' => $gallery,
            'team' => $team,
            'edit' => $edit,
        ]);
    }

    public function publicSite(string $slug)
    {
        $site = Site::where('slug', $slug)->where('status', 'published')->firstOrFail();
        return $this->renderSite($site, false);
    }

    /** The live, editable preview shown inside the editor. */
    public function preview(Request $r, Site $site)
    {
        abort_unless($site->content, 404);
        // ?embed=1 is the small read-only preview on the editor page; the full page is editable
        return $this->renderSite($site, !$r->boolean('embed'));
    }

    /** Saves edits made by clicking text in the preview. */
    public function inline(Request $r, Site $site)
    {
        abort_unless($site->content, 422);
        $in = $r->json()->all();
        $c = $site->content ?? [];
        $str = fn ($v) => is_string($v) ? trim($v) : '';

        foreach (['hero' => ['headline', 'subheadline', 'cta'], 'about' => ['title', 'body'], 'services' => ['title', 'intro']] as $sec => $keys) {
            foreach ($keys as $k) {
                if (isset($in[$sec][$k])) $c[$sec][$k] = $str($in[$sec][$k]);
            }
        }
        if (isset($c['services']['title']) && $c['services']['title'] === '') $c['services']['title'] = 'What we offer';
        if (isset($in['cats']) && is_array($in['cats'])) {
            $c['services']['categories'] = SiteBuilder::cleanCategories($in['cats']);
        }
        foreach (['phone', 'email', 'address', 'hours', 'title'] as $k) {
            if (isset($in['contact'][$k])) $c['contact'][$k] = $str($in['contact'][$k]);
        }
        foreach (($in['team'] ?? []) as $id => $cap) {
            $site->sources()->where('id', (int) $id)->where('role', 'team')
                ->update(['caption' => mb_substr($str($cap), 0, 150) ?: null]);
        }
        // arrangement set by dragging
        $d = $c['design'] ?? DesignService::defaults();
        $ids = $site->photos('gallery')->pluck('id')->all();
        if (isset($in['order']) && is_array($in['order'])) {
            $d['order'] = DesignService::clean(['order' => $in['order']], [])['order'];
        }
        if (isset($in['photo_order']) && is_array($in['photo_order'])) {
            $sent = array_values(array_filter(array_map('intval', $in['photo_order']), fn ($i) => in_array($i, $ids, true)));
            $rest = array_values(array_diff($d['photo_order'] ?? [], $sent));
            $d['photo_order'] = array_merge($sent, $rest);
        }
        $cl = DesignService::clean([
            'hero_order' => $in['hero_order'] ?? ($d['hero_order'] ?? []),
            'contact_order' => $in['contact_order'] ?? ($d['contact_order'] ?? []),
            'offsets' => $in['offsets'] ?? ($d['offsets'] ?? []),
        ], []);
        $d['hero_order'] = $cl['hero_order'];
        $d['contact_order'] = $cl['contact_order'];
        $d['offsets'] = $cl['offsets'];
        if (isset($in['team_order']) && is_array($in['team_order'])) {
            $tids = $site->photos('team')->pluck('id')->all();
            $d['team_order'] = array_values(array_filter(array_map('intval', $in['team_order']), fn ($i) => in_array($i, $tids, true)));
        }
        foreach (['cover_id', 'about_id'] as $k) {
            if (array_key_exists($k, $in)) {
                $v = (int) $in[$k];
                $d[$k] = in_array($v, $ids, true) ? $v : null;
            }
        }
        if (!empty($d['cover_id']) && $d['cover_id'] === ($d['about_id'] ?? null)) $d['about_id'] = null;
        $c['design'] = $d;

        $site->update(['content' => $c]);
        return response()->json(['ok' => true]);
    }

    public function publishNow(Site $site)
    {
        abort_unless($site->content, 422);
        $site->update(['status' => 'published', 'published_at' => now()]);
        return response()->json(['ok' => true, 'url' => url('/s/' . $site->slug)]);
    }

    public function redesignJson(Site $site, SiteBuilder $b)
    {
        abort_unless($site->content, 422);
        set_time_limit(180);
        try { $b->redesign($site); }
        catch (\Throwable $e) { return response()->json(['message' => $e->getMessage()], 500); }
        return response()->json(['ok' => true]);
    }

    public function regenerateJson(Site $site, string $section, SiteBuilder $b)
    {
        abort_unless(in_array($section, ['hero', 'about', 'services']), 404);
        set_time_limit(180);
        try { $b->regenerate($site, $section); }
        catch (\Throwable $e) { return response()->json(['message' => $e->getMessage()], 500); }
        return response()->json(['ok' => true]);
    }
}

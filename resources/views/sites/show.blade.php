@extends('layouts.app')
@section('title', $site->business_name)
@section('content')
<h1>{{ $site->business_name }}</h1>
<p class="sub">{{ $site->city }} <span class="badge {{ $site->status }}">{{ $site->status }}</span></p>

@php $step = $site->status === 'published' ? 4 : ($site->content ? 3 : ($open->count() ? 2 : 1)); @endphp
<ol class="stepper">
@foreach(['Sources','Confirm','Edit','Publish'] as $i => $s)
<li class="{{ $i+1 < $step ? 'done' : ($i+1 == $step ? 'now' : '') }}"><b>{{ $i+1 }}</b>{{ $s }}</li>
@endforeach
</ol>

@php
  $roleNames = ['menu' => 'Menu', 'gallery' => 'Gallery', 'team' => 'Team'];
  $imgs = $site->sources->where('type','file')->filter(fn($s) => $s->path && preg_match('/\.(jpe?g|png|webp)$/i', $s->path))->values();
@endphp

<div class="card">
<h2>1. Sources</h2>
<p class="sub">What the app has to work with.</p>
@forelse($site->sources as $s)
<div class="src">
  <span>{{ ucfirst($s->type) }}@if($s->role) ({{ $roleNames[$s->role] ?? $s->role }})@endif: {{ $s->label }}<br>
  @if($s->status !== 'ok')<small>Could not read this. {{ $s->type === 'web' && $s->text ? $s->text : 'Paste its details below.' }}</small>@endif</span>
  <span class="badge {{ $s->status }}">{{ $s->status }}</span>
</div>
@empty
<p class="hint">No sources yet.</p>
@endforelse

<form method="POST" action="/sites/{{ $site->id }}/notes">@csrf
<label>Add your own details</label>
<textarea name="note" rows="3" placeholder="Anything we should know? Opening hours, phone number, specialities, how you'd describe your business..."></textarea>
<button class="ghost" type="submit">Add note</button>
</form>
</div>

<div class="card">
<h2>Photos</h2>
<p class="sub">Say what each photo is. <b>Menu</b> photos are read for items and prices, <b>Gallery</b> photos are shown on the site (the first is the cover), and <b>Team</b> photos go in a team section.</p>

@if($imgs->count())
<form method="POST" action="/sites/{{ $site->id }}/photos">@csrf
<div class="photos">
@foreach($imgs as $p)
<div class="photo">
  <img src="{{ asset('storage/'.$p->path) }}" alt="{{ $p->label }}" loading="lazy">
  <select name="photo[{{ $p->id }}][role]">
    @foreach($roleNames as $k => $name)<option value="{{ $k }}" @selected($p->role === $k)>{{ $name }}</option>@endforeach
  </select>
  <input name="photo[{{ $p->id }}][caption]" value="{{ $p->caption }}" placeholder="{{ $p->role === 'team' ? 'Name, role (optional)' : 'Caption (optional)' }}">
  <label class="rm"><input type="checkbox" name="photo[{{ $p->id }}][remove]" value="1"> Remove</label>
</div>
@endforeach
</div>
<button class="ghost" type="submit">Save photos</button>
</form>
@else
<p class="hint">No photos yet.</p>
@endif

<form class="addfiles" method="POST" action="/sites/{{ $site->id }}/files" enctype="multipart/form-data">@csrf
<label>Add more</label>
<div class="row2">
  <select name="role">
    <option value="gallery">Photos of the place</option>
    <option value="menu">Menu or price list</option>
    <option value="team">Team photos</option>
  </select>
  <input type="file" name="files[]" multiple accept=".pdf,.txt,.csv,.jpg,.jpeg,.png,.webp" required>
</div>
<button class="ghost" type="submit">Upload</button>
</form>
</div>

<div class="card">
<h2>2. Research and build</h2>
<p class="sub">Searches the web, reads your sources and menu photos, and asks you if anything is unclear.</p>
<form method="POST" action="/sites/{{ $site->id }}/build" data-busy data-overlay>@csrf
<button type="submit">{{ $site->content ? 'Re-run research and regenerate everything' : 'Research and build my website' }}</button>
</form>
</div>

@if($open->count())
<div class="card">
<h2>3. Please confirm</h2>
<p class="sub">I won't guess. Pick the right answer or type your own.</p>
<form method="POST" action="/sites/{{ $site->id }}/resolve" data-busy data-overlay>@csrf
@foreach($open as $q)
<fieldset>
<legend>{{ $q->field === 'business' ? 'Several businesses match. Which one is yours?' : 'Sources disagree about: '.$q->field }}</legend>
@foreach($q->options as $o)
<label class="opt"><input type="radio" name="choice[{{ $q->id }}]" value="{{ $o['value'] }}"><span>{{ $o['value'] }} <small class="hint">({{ $o['source'] }})</small></span></label>
@endforeach
<input name="custom[{{ $q->id }}]" placeholder="None of these. Type the correct value">
</fieldset>
@endforeach
<button type="submit">Continue</button>
</form>
</div>

@elseif($site->content)
<div class="card previewcard" id="previewcard">
<div class="phead">
  <div>
    <h2>3. Preview and edit</h2>
    <p class="sub">This is your actual website. Press the icon on the right to open it in a new page, where you can click any text to change it, redesign it with AI and publish.</p>
  </div>
  <a class="expand" href="/sites/{{ $site->id }}/preview" target="_blank" rel="noopener" title="Open in a new page" aria-label="Open the preview in a new page">
    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/></svg>
  </a>
</div>
<iframe class="pv" src="/sites/{{ $site->id }}/preview?embed=1" title="Website preview"></iframe>
</div>

<div class="card">
<h2>4. Publish</h2>
<p class="sub">Makes the site live at a public link.</p>
<form method="POST" action="/sites/{{ $site->id }}/publish">@csrf<button type="submit">Publish to public URL</button></form>
@if($site->status === 'published')
<p style="margin-top:14px">Live at <a href="/s/{{ $site->slug }}" target="_blank">{{ url('/s/'.$site->slug) }}</a></p>
@endif
</div>
@endif
@endsection

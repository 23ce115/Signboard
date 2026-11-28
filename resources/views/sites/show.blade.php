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

<div class="card">
<h2>1. Sources</h2>
<p class="sub">What the app has to work with.</p>
@forelse($site->sources as $s)
<div class="src">
  <span>{{ ucfirst($s->type) }}: {{ $s->label }}<br>
  @if($s->status !== 'ok')<small>Could not read this. Paste its details below.</small>@endif</span>
  <span class="badge {{ $s->status }}">{{ $s->status }}</span>
</div>
@empty
<p class="hint">No sources yet.</p>
@endforelse

<form method="POST" action="/sites/{{ $site->id }}/notes">@csrf
<label>Add details by hand</label>
<textarea name="note" rows="3" placeholder="Anything we should know? Opening hours, phone number, specialities, how you'd describe your business..."></textarea>
<button class="ghost" type="submit">Add note</button>
</form>
</div>

<div class="card">
<h2>2. Research and build</h2>
<p class="sub">Searches the web, reads your sources, and asks you if anything is unclear.</p>
<form method="POST" action="/sites/{{ $site->id }}/build" data-busy data-overlay>@csrf
<button type="submit">{{ $site->content ? 'Re-run research and regenerate everything' : 'Research and build my website' }}</button>
</form>
</div>

@if($open->count())
<div class="card">
<h2>3. Please confirm</h2>
<p class="sub">I won't guess. Pick the right answer or type your own.</p>
<form method="POST" action="/sites/{{ $site->id }}/resolve" data-busy data-overlay>@csrf
@foreach($open as $c)
<fieldset>
<legend>{{ $c->field === 'business' ? 'Several businesses match. Which one is yours?' : 'Sources disagree about: '.$c->field }}</legend>
@foreach($c->options as $o)
<label class="opt"><input type="radio" name="choice[{{ $c->id }}]" value="{{ $o['value'] }}"><span>{{ $o['value'] }} <small class="hint">({{ $o['source'] }})</small></span></label>
@endforeach
<input name="custom[{{ $c->id }}]" placeholder="None of these. Type the correct value">
</fieldset>
@endforeach
<button type="submit">Continue</button>
</form>
</div>

@elseif($site->content)
@php $c = $site->content; @endphp
<form method="POST" action="/sites/{{ $site->id }}">@csrf @method('PUT')
<div class="card">
<h2>3. Edit your website</h2>
<p class="sub">Save before regenerating a section, because regenerating replaces unsaved edits in that section.</p>

<h3>Hero</h3>
<label>Headline</label><input name="hero[headline]" value="{{ data_get($c,'hero.headline') }}">
<label>Subheadline</label><input name="hero[subheadline]" value="{{ data_get($c,'hero.subheadline') }}">
<label>Button text</label><input name="hero[cta]" value="{{ data_get($c,'hero.cta') }}">
<button class="ghost" type="submit" form="regen-hero">Regenerate hero</button>
</div>

<div class="card">
<h3 style="margin-top:0">About</h3>
<label>Title</label><input name="about[title]" value="{{ data_get($c,'about.title') }}">
<label>Text</label><textarea name="about[body]" rows="5">{{ data_get($c,'about.body') }}</textarea>
<button class="ghost" type="submit" form="regen-about">Regenerate about</button>
</div>

<div class="card">
<h3 style="margin-top:0">Services</h3>
<label>Section title</label><input name="services[title]" value="{{ data_get($c,'services.title') }}">
@php $items = collect(data_get($c,'services.items', []))->push(['name'=>'','description'=>'','price'=>'']); @endphp
<label>Items <small class="hint">(last row is empty, to add one more)</small></label>
@foreach($items as $i => $it)
<div class="row3">
<input name="items[{{ $i }}][name]" placeholder="Name" value="{{ $it['name'] ?? '' }}">
<input name="items[{{ $i }}][description]" placeholder="Description" value="{{ $it['description'] ?? '' }}">
<input name="items[{{ $i }}][price]" placeholder="Price" value="{{ $it['price'] ?? '' }}">
</div>
@endforeach
<button class="ghost" type="submit" form="regen-services">Regenerate services</button>
</div>

<div class="card">
<h3 style="margin-top:0">Contact</h3>
<p class="hint">Only verified facts go here. Missing items stay empty until you fill them in.</p>
<div class="row2">
@foreach(['phone','email','address','hours'] as $f)
@php $v = data_get($c, 'contact.'.$f); @endphp
<div><label>{{ ucfirst($f) }} @if(!$v)<span class="badge failed">not found</span>@endif</label>
<input name="contact[{{ $f }}]" value="{{ $v }}" class="{{ $v ? '' : 'warn' }}"></div>
@endforeach
</div>
<button type="submit">Save changes</button>
</div>
</form>

@foreach(['hero','about','services'] as $sec)
<form id="regen-{{ $sec }}" method="POST" action="/sites/{{ $site->id }}/regenerate/{{ $sec }}" data-busy>@csrf</form>
@endforeach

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
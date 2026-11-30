@php
  $edit = $edit ?? false;
  $ed = fn($k, $ph = '') => $edit ? 'contenteditable="plaintext-only" spellcheck="false" data-f="'.$k.'" data-ph="'.e($ph).'"' : '';
  $cover = ($d['cover_id'] ? $gallery->firstWhere('id', $d['cover_id']) : null) ?? $gallery->first();
  $hasAbout = trim((string) data_get($c,'about.body')) !== '';
  $aboutPhoto = ($hasAbout && $d['about_id']) ? $gallery->firstWhere('id', $d['about_id']) : null;
  $hasContact = collect(['phone','email','address','hours'])->contains(fn($k) => trim((string) data_get($c,'contact.'.$k)) !== '');
  $cats = collect(\App\Services\SiteBuilder::cleanCategories(data_get($c, 'services.categories', [])));
  $named = $cats->filter(fn($k) => ($k['name'] ?? '') !== '');
  $rest = $gallery->reject(fn($g) => $cover && $g->id === $cover->id)->reject(fn($g) => $aboutPhoto && $g->id === $aboutPhoto->id)->values();
  $vars = collect($d['vars'])->map(fn($v,$k)=>"$k:$v")->implode(';');
  $showAbout = $hasAbout || $edit;
  $showContact = $hasContact || $edit;
  $blank = ['name'=>'','description'=>'','price'=>''];
  $list = $edit
    ? $cats->map(fn($k) => ['name'=>$k['name'],'items'=>array_merge($k['items'], [$blank])])->push(['name'=>'','items'=>[$blank,$blank,$blank]])
    : $cats;
  $ordMap = array_flip($d['order'] ?? ['about','menu','gallery','team']);
  $o = fn($id) => 'style="order:'.($ordMap[$id] ?? 9).'"';
  $ho = array_flip($d['hero_order'] ?? ['headline','sub','cta']);
  $co = array_flip($d['contact_order'] ?? ['phone','email','address','hours']);
  $sa = fn($g, $k = '') => $edit ? 'data-sortable="'.$g.'" data-key="'.$k.'"' : '';
  $fa = fn($k) => 'data-fm'.($edit ? ' data-free="'.$k.'"' : '');
  $tr = fn($k) => isset($d['offsets'][$k]) ? 'translate:'.$d['offsets'][$k][0].'px '.$d['offsets'][$k][1].'px;' : '';
  $url = fn($x) => asset('storage/'.$x->path);
@endphp
<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{{ $site->business_name }}</title>
@if($edit)<meta name="csrf-token" content="{{ csrf_token() }}">@endif
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="{{ $d['font_url'] }}" rel="stylesheet">
<style>
:root{ {!! $vars !!} }
*{box-sizing:border-box}
html{scroll-behavior:smooth;scroll-padding-top:70px}
body{margin:0;background:var(--paper);color:var(--ink);font:17px/1.7 var(--fb),system-ui,sans-serif}
h1,h2,h3{font-family:var(--fh),Georgia,serif;letter-spacing:-.015em;margin:0}
nav{position:sticky;top:0;z-index:10;background:var(--paper);border-bottom:1px solid var(--line)}
nav div{max-width:1040px;margin:auto;padding:14px 22px;display:flex;justify-content:space-between;align-items:center;gap:16px}
nav b{font-family:var(--fh),Georgia,serif;font-size:20px}
nav span{display:flex;flex-wrap:wrap;gap:0 22px;justify-content:flex-end}
nav a{color:var(--ink);text-decoration:none;font-size:15px}
nav a:hover{color:var(--accent)}
.hero{position:relative;color:#fff;background:var(--dark) center/cover no-repeat;color:#fff}
.hero::before{content:"";position:absolute;inset:0;background:linear-gradient(90deg,rgba(var(--dark-rgb),.9),rgba(var(--dark-rgb),.45))}
.hero div{position:relative;max-width:1040px;margin:auto;padding:84px 22px 90px}
.hero h1{font-size:clamp(34px,6vw,62px);line-height:1.05;max-width:760px}
.hero p{font-size:20px;max-width:560px;margin:18px 0 26px;opacity:.92}.hero p:empty{display:none}.hero h1{margin-bottom:22px}.hero p:not(:empty)~a,.hero p:not(:empty){margin-top:0}
.hero a,.btn{display:inline-block;background:var(--accent);color:var(--on-accent);padding:14px 28px;border-radius:var(--r);text-decoration:none;font-weight:700}
.hero.center{text-align:center}.hero.center div{padding-top:96px}.hero.center h1,.hero.center p{margin-left:auto;margin-right:auto}
.hero.split{background:var(--dark);color:#fff}.hero.split::before{display:none}.hero.split>div{display:grid;grid-template-columns:1.1fr 1fr;gap:44px;align-items:center;padding:70px 22px}.hero.split img{width:100%;aspect-ratio:4/3;object-fit:cover;border-radius:var(--r)}
section{max-width:1040px;margin:auto;padding:56px 22px}
.sec-title{font-size:clamp(28px,4vw,38px);line-height:1.15}
.sec-title::after{content:"";display:block;width:56px;height:4px;background:var(--accent);border-radius:4px;margin-top:12px}
.about{display:grid;grid-template-columns:1fr 1.5fr;gap:48px}.about{align-items:start}.about.ph{grid-template-columns:1fr 1fr;align-items:center}.about.ph img{width:100%;border-radius:var(--r);aspect-ratio:4/3;object-fit:cover;grid-column:2;grid-row:1/3}.about.ph .sec-title{grid-column:1;align-self:end}.about.ph p{grid-column:1;align-self:start}
.about p{margin:0;font-size:18px;white-space:pre-line}

/* menu */
.menu{background:var(--card);border-top:1px solid var(--line);border-bottom:1px solid var(--line);max-width:none}
.menu>div{max-width:996px;margin:auto}
.menu .intro{color:var(--muted);margin:18px 0 0;max-width:620px}
.chipbar{display:flex;flex-wrap:wrap;gap:8px;margin:26px 0 8px}
.chipbar a{border:1px solid var(--line);background:var(--paper);border-radius:99px;padding:4px 16px;font-size:14px;text-decoration:none;color:var(--ink)}
.chipbar a:hover{background:var(--brand);color:var(--on-brand);border-color:var(--brand)}
.cat{margin-top:40px}
.cat h3{font-size:24px;color:var(--brand);padding-bottom:8px;border-bottom:2px solid var(--brand);margin-bottom:6px}
.items{display:grid;grid-template-columns:1fr 1fr;column-gap:48px}
.item{display:flex;align-items:baseline;gap:10px;padding:13px 0;border-bottom:1px dashed var(--line)}
.item .nm{font-weight:700}
.item .ds{display:block;color:var(--muted);font-size:14px;line-height:1.45;font-weight:400}
.item .dots{flex:1;border-bottom:2px dotted var(--line);transform:translateY(-4px);min-width:16px}
.item .price{font-weight:700;color:var(--brand);white-space:nowrap;text-align:right}

/* gallery + team */
.gal .cols{columns:3 240px;column-gap:14px;margin-top:26px}
.gal img{width:100%;margin-bottom:14px;border-radius:var(--r);display:block;break-inside:avoid}
.gal .mosaic{display:grid;grid-template-columns:repeat(4,1fr);grid-auto-rows:170px;gap:12px;margin-top:26px}.gal .mosaic img{height:100%;margin:0;object-fit:cover}.gal .mosaic img:nth-child(5n+1){grid-column:span 2;grid-row:span 2}
.gal .strip{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:12px;margin-top:26px}.gal .strip img{height:200px;margin:0;object-fit:cover}
.gal .few{display:grid;gap:14px;margin-top:26px}.gal .few img{width:100%;height:100%;min-height:0;margin:0;object-fit:cover;display:block}
.gal .n1{grid-template-columns:1fr;grid-auto-rows:min(380px,48vw)}
.gal .n2{grid-template-columns:1fr 1fr;grid-auto-rows:min(300px,38vw)}
.gal .n3{grid-template-columns:1.4fr 1fr;grid-template-rows:repeat(2,min(170px,22vw))}.gal .n3 img:first-child{grid-row:span 2}
.gal .n4{grid-template-columns:1fr 1fr;grid-auto-rows:min(210px,26vw)}
.team .grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:18px;margin-top:24px}.team .t1{grid-template-columns:minmax(0,260px)}.team .t2{grid-template-columns:repeat(2,minmax(0,260px))}.team .t3{grid-template-columns:repeat(3,minmax(0,240px))}
.member img{width:100%;aspect-ratio:1/1;object-fit:cover;border-radius:var(--r);display:block;border:1px solid var(--line)}
.member p{margin:10px 0 0;font-weight:700;line-height:1.3}

/* contact */
.contact{background:var(--dark);color:#fff;max-width:none}
.contact>div{max-width:996px;margin:auto}
.contact h2{font-size:clamp(28px,4vw,38px);margin-bottom:28px}
.cgrid{display:flex;flex-wrap:wrap;gap:28px 56px}.cgrid>div{min-width:0;max-width:340px}.cgrid a,.cgrid span{overflow-wrap:break-word}
.cgrid small{display:block;text-transform:uppercase;letter-spacing:.12em;font-size:12px;opacity:.7;margin-bottom:4px}
.cgrid a{color:#fff}
footer{background:var(--dark);color:#fff;opacity:.9;text-align:center;padding:22px;font-size:14px}
@media(max-width:760px){.about,.about.ph,.hero.split>div{grid-template-columns:minmax(0,1fr);gap:24px}.about.ph img,.about.ph .sec-title,.about.ph p{grid-column:1;grid-row:auto}.about.ph img{order:2}nav div{flex-direction:column;align-items:flex-start;gap:8px;padding:12px 22px}nav span{justify-content:flex-start;gap:0 16px}nav a{font-size:14px}.gal .mosaic{grid-template-columns:repeat(2,1fr)}.gal .n2,.gal .n3,.gal .n4{grid-template-columns:1fr;grid-template-rows:none;grid-auto-rows:240px}.gal .n3 img:first-child{grid-row:auto}.gal .n1{grid-auto-rows:260px}.team .t2,.team .t3{grid-template-columns:1fr 1fr}.items{grid-template-columns:1fr}.hero div{padding:70px 22px 80px}section{padding:40px 22px}nav b{font-size:17px}}

/* editing */
.edit{padding-top:54px}.edit nav{top:54px}
#bar{position:fixed;top:0;left:0;right:0;z-index:50;height:54px;background:#14231d;color:#fff;display:flex;align-items:center;gap:10px;padding:0 16px;font:14px/1 system-ui,sans-serif}
#bar span{flex:1;opacity:.85;min-width:0;font-size:13px;line-height:1.25}#bar b{color:#9be3c0}
#bar button{border:0;border-radius:8px;padding:9px 14px;font:600 14px system-ui,sans-serif;cursor:pointer;background:#2a3d35;color:#fff}
#bar button.go{background:#2fbf84;color:#06261a}#bar button:disabled{opacity:.5;cursor:wait}
#bar a{color:#9be3c0}
[contenteditable]{outline:none;border-radius:4px;transition:background .15s,box-shadow .15s;cursor:text;min-width:2ch}
[contenteditable]:hover{background:rgba(47,191,132,.12)}
[contenteditable]:focus{background:rgba(47,191,132,.16);box-shadow:0 0 0 2px #2fbf84}
[contenteditable]:empty::before{content:attr(data-ph);opacity:.45}
.edit .hero p:empty{display:block;min-height:1.7em}
.edit .item .dots{display:block}
.edit .cat h3:empty{display:block;min-height:1.3em;border-bottom-color:var(--line)}
.rw{position:absolute;right:18px;top:14px;z-index:5;border:0;border-radius:99px;padding:7px 13px;font:600 13px system-ui,sans-serif;background:rgba(0,0,0,.65);color:#fff;cursor:pointer}
.edit section,.edit .hero{position:relative}

/* movable sections */
main{display:flex;flex-direction:column}
main>section{width:100%;margin:0 auto}
nav span a{order:5}
.mv{position:absolute;left:10px;top:10px;z-index:6;display:flex;gap:4px;font:600 12px system-ui,sans-serif}
.mv button,.mv .grip{border:0;border-radius:99px;padding:6px 11px;background:rgba(20,35,29,.85);color:#fff;cursor:pointer;font:inherit}
.mv .grip{cursor:grab}
.edit .gal img[data-id]{cursor:grab}
.dragging{opacity:.4}
.ins-l{box-shadow:-8px 0 0 -2px #2fbf84}.ins-r{box-shadow:8px 0 0 -2px #2fbf84}
.ins-t{box-shadow:0 -8px 0 -2px #2fbf84}.ins-b{box-shadow:0 8px 0 -2px #2fbf84}
[data-drop].over{outline:3px dashed #2fbf84;outline-offset:-8px}

.hero span.hp{display:flex;flex-direction:column;align-items:flex-start}
.hero.center span.hp{align-items:center}
.hero aside{display:block;margin:0}
.edit [data-sortable]{position:relative}
.g{position:absolute;left:0;top:-2px;z-index:7;opacity:0;cursor:grab;font-style:normal;font:600 12px/1.2 system-ui,sans-serif;background:#14231d;color:#fff;border-radius:6px;padding:3px 7px;transition:opacity .12s;user-select:none}
[data-sortable]:hover>.g{opacity:1}
.cat>.g{top:-16px}
@media(max-width:900px){[data-fm]{translate:none!important}}

.fg{position:fixed;z-index:60;opacity:0;transition:opacity .12s}
[data-free]:hover{outline:1px dashed rgba(47,191,132,.6);outline-offset:2px}
</style></head><body class="{{ $edit ? 'edit' : '' }}">


@if($edit)
<div id="bar">
  <span id="msg"><b>Editing.</b> Click any text to change it. Hover anything and drag its &#10303; handle. Green line = reorder, empty space = place freely.</span>
  <button type="button" id="h-undo" title="Undo (Ctrl+Z when not typing)" disabled>&#8630; Undo</button>
  <button type="button" id="h-redo" title="Redo" disabled>Redo &#8631;</button>
  <button type="button" id="h-reload" title="Throw away unsaved changes and reload">&#10227; Reload</button>
  <button type="button" id="redo">Redesign with AI</button>
  <button type="button" id="save">Save</button>
  <button type="button" id="pub" class="go">Save and publish</button>
</div>
@endif

<nav><div><b>{{ $site->business_name }}</b>
<span>
  @if($showAbout)<a href="#about" {!! $o('about') !!}>About</a>@endif
  @if($cats->count() || $edit)<a href="#menu" {!! $o('menu') !!}>{{ data_get($c,'services.title') ?: 'Menu' }}</a>@endif
  @if($rest->count())<a href="#gallery" {!! $o('gallery') !!}>Gallery</a>@endif
  @if($team->count())<a href="#team" {!! $o('team') !!}>Team</a>@endif
  @if($showContact)<a href="#contact" style="order:99">Contact</a>@endif
</span></div></nav>

@php $hv = ($cover || $d['hero'] === 'center') ? $d['hero'] : 'center'; if ($hv === 'split' && !$cover) $hv = 'center'; @endphp
<header class="hero {{ $hv }}" @if($edit) data-drop="cover" @endif @if($cover && $hv !== 'split') style="background-image:url('{{ $url($cover) }}')" @endif>
@if($edit)<button type="button" class="rw" data-sec="hero">&#8635; Rewrite with AI</button>@endif
<div>
<span class="hp">
<aside {!! $sa('hero','headline') !!} {!! $fa('hero:headline') !!} style="order:{{ $ho['headline'] }};{!! $tr('hero:headline') !!}"><h1 {!! $ed('hero.headline','Headline') !!}>{{ data_get($c,'hero.headline', $site->business_name) }}</h1></aside>
<aside {!! $sa('hero','sub') !!} {!! $fa('hero:sub') !!} style="order:{{ $ho['sub'] }};{!! $tr('hero:sub') !!}"><p {!! $ed('hero.subheadline','Short line under the headline') !!}>{{ data_get($c,'hero.subheadline') }}</p></aside>
@if($edit)<aside {!! $sa('hero','cta') !!} {!! $fa('hero:cta') !!} style="order:{{ $ho['cta'] }};{!! $tr('hero:cta') !!}"><a href="#contact" {!! $ed('hero.cta','Button text') !!}>{{ data_get($c,'hero.cta') }}</a></aside>
@elseif(data_get($c,'hero.cta') && $hasContact)<aside {!! $fa('hero:cta') !!} style="order:{{ $ho['cta'] }};{!! $tr('hero:cta') !!}"><a href="#contact">{{ data_get($c,'hero.cta') }}</a></aside>@endif</span>
@if($hv === 'split' && $cover)<img src="{{ $url($cover) }}" alt="{{ $cover->caption ?: $site->business_name }}" {!! $fa('hero:img') !!} style="{!! $tr('hero:img') !!}">@endif
</div></header>

<main id="sections">
@if($showAbout)
<section id="about" class="about {{ $aboutPhoto ? 'ph' : '' }}" {!! $o('about') !!} @if($edit) data-drop="about" @endif>
@if($edit)<div class="mv"><button type="button" data-mv="-1" title="Move up">&#8593;</button><button type="button" data-mv="1" title="Move down">&#8595;</button><span class="grip" title="Drag to move this section">&#10303; Move</span></div>@endif
@if($edit)<button type="button" class="rw" data-sec="about">&#8635; Rewrite with AI</button>@endif
<h2 class="sec-title" {!! $ed('about.title','About us') !!} {!! $fa('about:title') !!} style="{!! $tr('about:title') !!}">{{ data_get($c,'about.title','About us') }}</h2>
@if($aboutPhoto)<img src="{{ $url($aboutPhoto) }}" alt="{{ $aboutPhoto->caption ?: $site->business_name }}" loading="lazy" {!! $fa('about:photo') !!} style="{!! $tr('about:photo') !!}">@endif
<p {!! $ed('about.body','Tell visitors about your business') !!} {!! $fa('about:body') !!} style="{!! $tr('about:body') !!}">{{ data_get($c,'about.body') }}</p>
</section>
@endif

@if($cats->count() || $edit)
<section id="menu" class="menu" {!! $o('menu') !!}>
@if($edit)<div class="mv"><button type="button" data-mv="-1" title="Move up">&#8593;</button><button type="button" data-mv="1" title="Move down">&#8595;</button><span class="grip" title="Drag to move this section">&#10303; Move</span></div>@endif
<div>
@if($edit)<button type="button" class="rw" data-sec="services" style="right:0">&#8635; Rewrite heading with AI</button>@endif
<h2 class="sec-title" {!! $ed('services.title','Menu') !!} {!! $fa('menu:title') !!} style="{!! $tr('menu:title') !!}">{{ data_get($c,'services.title','Menu') }}</h2>
@if(data_get($c,'services.intro') || $edit)<p class="intro" {!! $ed('services.intro','One short line about your menu') !!} {!! $fa('menu:intro') !!} style="{!! $tr('menu:intro') !!}">{{ data_get($c,'services.intro') }}</p>@endif

@if($named->count() > 1 && !$edit)
<div class="chipbar">@foreach($cats as $i => $cat)@if(($cat['name'] ?? '') !== '')<a href="#cat-{{ $i }}">{{ $cat['name'] }}</a>@endif @endforeach</div>
@endif

@foreach($list as $i => $cat)
<div class="cat" id="cat-{{ $i }}" data-cat {!! $sa('cat') !!} data-fm @if($edit) data-free="cat" @endif @if(!empty($cat['ox']) || !empty($cat['oy'])) style="translate:{{ (int) ($cat['ox'] ?? 0) }}px {{ (int) ($cat['oy'] ?? 0) }}px" @endif>
  @if($edit)<h3 data-k="name" contenteditable="plaintext-only" spellcheck="false" data-ph="Category, e.g. Hot drinks (optional)">{{ $cat['name'] }}</h3>
  @elseif(($cat['name'] ?? '') !== '')<h3>{{ $cat['name'] }}</h3>@endif
  <div class="items">
  @foreach($cat['items'] as $it)
    <div class="item" data-item {!! $sa('item') !!} data-fm @if($edit) data-free="item" @endif @if(!empty($it['ox']) || !empty($it['oy'])) style="translate:{{ (int) ($it['ox'] ?? 0) }}px {{ (int) ($it['oy'] ?? 0) }}px" @endif>
      <div><span class="nm" @if($edit) data-k="name" contenteditable="plaintext-only" spellcheck="false" data-ph="Item name" @endif>{{ $it['name'] }}</span>@if(!empty($it['description']) || $edit)<span class="ds" @if($edit) data-k="description" contenteditable="plaintext-only" spellcheck="false" data-ph="Description (optional)" @endif>{{ $it['description'] ?? '' }}</span>@endif</div>
      @if(!empty($it['price']) || $edit)<span class="dots"></span><span class="price" @if($edit) data-k="price" contenteditable="plaintext-only" spellcheck="false" data-ph="Price" @endif>{{ $it['price'] ?? '' }}</span>@endif
    </div>
  @endforeach
  </div>
</div>
@endforeach
</div></section>
@endif

@if($rest->count())
<section id="gallery" class="gal" {!! $o('gallery') !!}>
@if($edit)<div class="mv"><button type="button" data-mv="-1" title="Move up">&#8593;</button><button type="button" data-mv="1" title="Move down">&#8595;</button><span class="grip" title="Drag to move this section">&#10303; Move</span></div>@endif
<h2 class="sec-title" {!! $fa('gallery:title') !!} style="{!! $tr('gallery:title') !!}">Gallery</h2>
<div class="{{ $rest->count() <= 4 ? 'few n'.$rest->count() : ($d['gallery'] === 'masonry' ? 'cols' : $d['gallery']) }}">@foreach($rest as $img)<img src="{{ asset('storage/'.$img->path) }}" alt="{{ $img->caption ?: $site->business_name }}" loading="lazy" @if($edit) data-id="{{ $img->id }}" draggable="true" @endif {!! $fa('gal:'.$img->id) !!} style="{!! $tr('gal:'.$img->id) !!}">@endforeach</div>
</section>
@endif

@if($team->count())
<section id="team" class="team" {!! $o('team') !!}>
@if($edit)<div class="mv"><button type="button" data-mv="-1" title="Move up">&#8593;</button><button type="button" data-mv="1" title="Move down">&#8595;</button><span class="grip" title="Drag to move this section">&#10303; Move</span></div>@endif
<h2 class="sec-title" {!! $fa('team:title') !!} style="{!! $tr('team:title') !!}">Meet the team</h2>
<div class="grid {{ $team->count() <= 3 ? 't'.$team->count() : '' }}">
@foreach($team as $m)
<div class="member" {!! $sa('member') !!} {!! $fa('member:'.$m->id) !!} data-sid="{{ $m->id }}" style="{!! $tr('member:'.$m->id) !!}"><img src="{{ asset('storage/'.$m->path) }}" alt="{{ $m->caption ?: 'Team member' }}" loading="lazy">
@if($edit)<p data-team="{{ $m->id }}" contenteditable="plaintext-only" spellcheck="false" data-ph="Name, role (optional)">{{ $m->caption }}</p>
@elseif($m->caption)<p>{{ $m->caption }}</p>@endif</div>
@endforeach
</div></section>
@endif

@if($showContact)
<section id="contact" class="contact" style="order:99"><div>
<h2 {!! $ed('contact.title','Heading') !!} {!! $fa('contact:title') !!} style="{!! $tr('contact:title') !!}">{{ data_get($c,'contact.title') ?: 'Contact us' }}</h2>
<div class="cgrid">
@if($edit)
<div {!! $sa('cfield','phone') !!} {!! $fa('contact:phone') !!} style="order:{{ $co['phone'] }};{!! $tr('contact:phone') !!}"><small>Phone</small><span {!! $ed('contact.phone','Phone number') !!}>{{ data_get($c,'contact.phone') }}</span></div>
<div {!! $sa('cfield','email') !!} {!! $fa('contact:email') !!} style="order:{{ $co['email'] }};{!! $tr('contact:email') !!}"><small>Email</small><span {!! $ed('contact.email','Email address') !!}>{{ data_get($c,'contact.email') }}</span></div>
<div {!! $sa('cfield','address') !!} {!! $fa('contact:address') !!} style="order:{{ $co['address'] }};{!! $tr('contact:address') !!}"><small>Address</small><span {!! $ed('contact.address','Address') !!}>{{ data_get($c,'contact.address') }}</span></div>
<div {!! $sa('cfield','hours') !!} {!! $fa('contact:hours') !!} style="order:{{ $co['hours'] }};{!! $tr('contact:hours') !!}"><small>Hours</small><span {!! $ed('contact.hours','Opening hours') !!} style="white-space:pre-line">{{ data_get($c,'contact.hours') }}</span></div>
@else
@if(data_get($c,'contact.phone'))<div {!! $fa('contact:phone') !!} style="order:{{ $co['phone'] }};{!! $tr('contact:phone') !!}"><small>Phone</small><a href="tel:{{ preg_replace('/[^\d+]/','',data_get($c,'contact.phone')) }}">{{ data_get($c,'contact.phone') }}</a></div>@endif
@if(data_get($c,'contact.email'))<div {!! $fa('contact:email') !!} style="order:{{ $co['email'] }};{!! $tr('contact:email') !!}"><small>Email</small><a href="mailto:{{ data_get($c,'contact.email') }}">{{ data_get($c,'contact.email') }}</a></div>@endif
@if(data_get($c,'contact.address'))<div {!! $fa('contact:address') !!} style="order:{{ $co['address'] }};{!! $tr('contact:address') !!}"><small>Address</small><a href="https://www.google.com/maps/search/?api=1&query={{ urlencode(data_get($c,'contact.address').' '.$site->business_name) }}" target="_blank" rel="noopener">{{ data_get($c,'contact.address') }}</a></div>@endif
@if(data_get($c,'contact.hours'))<div {!! $fa('contact:hours') !!} style="order:{{ $co['hours'] }};{!! $tr('contact:hours') !!}"><small>Hours</small>{!! nl2br(e(data_get($c,'contact.hours'))) !!}</div>@endif
@endif
</div></div></section>
@endif

</main>

<footer>&copy; {{ date('Y') }} {{ $site->business_name }}</footer>

@if($edit)
<script>
const base = '/sites/{{ $site->id }}';
const tok = document.querySelector('meta[name=csrf-token]').content;
const msg = document.getElementById('msg'), buttons = document.querySelectorAll('#bar button');
const main = document.getElementById('sections');
const movable = () => [...main.children].filter(x => x.querySelector(':scope > .mv'));
const state = {};
function applyOrder() {
  [...main.children].forEach((x, i) => x.style.order = x.id === 'contact' ? 99 : i);
  document.querySelectorAll('nav span a[href^="#"]').forEach(a => { const t = document.getElementById(a.getAttribute('href').slice(1)); if (t) a.style.order = t.style.order; });
}
[...main.children].sort((a, b) => (+a.style.order || 0) - (+b.style.order || 0)).forEach(x => main.appendChild(x));
applyOrder();
const touched = () => { dirty = true; msg.innerHTML = '<b>Unsaved changes.</b> Press Save when you are done.'; commit(); };
document.addEventListener('click', e => {
  const b = e.target.closest('[data-mv]'); if (!b) return;
  const sec = b.closest('section'), list = movable(), i = list.indexOf(sec), dir = +b.dataset.mv, other = list[i + dir];
  if (!other) return;
  dir < 0 ? main.insertBefore(sec, other) : other.after(sec);
  applyOrder(); touched(); sec.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
});
document.querySelectorAll('[data-sortable]').forEach(el => {
  const g = document.createElement('i'); g.className = 'g'; g.textContent = '\u283f'; g.title = 'Drag to move'; g.contentEditable = 'false'; el.prepend(g);
});
document.querySelectorAll('[data-free]').forEach(el => {
  const m = /(-?\d+)px\s+(-?\d+)px/.exec(el.style.translate || ''); el.dataset.ox = m ? m[1] : 0; el.dataset.oy = m ? m[2] : 0;
});
document.addEventListener('dblclick', e => {
  const h = e.target.closest('.g'); if (!h) return; const el = h.parentElement;
  if (el.dataset.free) { el.style.translate = 'none'; el.dataset.ox = 0; el.dataset.oy = 0; touched(); }
});
const fg = document.createElement('i'); fg.className = 'g fg'; fg.textContent = '\u283f'; fg.title = 'Drag to move. Double-click to reset.'; fg.contentEditable = 'false'; fg.draggable = true; document.body.appendChild(fg);
let fgT = null, fgHide = null;
document.addEventListener('mouseover', e => {
  if (e.target === fg) { clearTimeout(fgHide); return; }
  const el = e.target.closest && e.target.closest('[data-free]');
  clearTimeout(fgHide);
  if (el && !el.querySelector(':scope > .g')) {
    fgT = el; const r = el.getBoundingClientRect();
    fg.style.left = Math.max(4, r.left) + 'px'; fg.style.top = Math.max(60, r.top - 20) + 'px'; fg.style.opacity = 1;
  } else { fgHide = setTimeout(() => { fg.style.opacity = 0; }, 250); }
});
window.addEventListener('scroll', () => { fg.style.opacity = 0; }, { passive: true });
fg.addEventListener('dblclick', () => { if (fgT && fgT.dataset.free) { fgT.style.translate = 'none'; fgT.dataset.ox = 0; fgT.dataset.oy = 0; touched(); } });
let drag = null;
document.addEventListener('mousedown', e => { const g = e.target.closest('.grip'); if (g) g.closest('section').draggable = true; const h = e.target.closest('.g'); if (h && h !== fg) h.parentElement.draggable = true; });
const resetDrag = () => document.querySelectorAll('#sections>section[draggable=true],[data-sortable][draggable=true],[data-free][draggable=true]').forEach(x => { if (!x.matches('.gal img')) x.draggable = false; });
document.addEventListener('mouseup', resetDrag);
document.addEventListener('dragstart', e => {
  if (e.target === fg) {
    if (!fgT) { e.preventDefault(); return; }
    drag = { type: 'sort', el: fgT, group: fgT.dataset.sortable || '', free: true, sx: e.clientX, sy: e.clientY };
    fgT.classList.add('dragging'); e.dataTransfer.effectAllowed = 'move'; e.dataTransfer.setData('text/plain', 'sort');
    try { e.dataTransfer.setDragImage(fgT, 10, 10); } catch (_) {}
    return;
  }
  const img = e.target.closest && e.target.closest('.gal img[data-id]');
  const srt = e.target.matches && e.target.matches('[data-sortable][draggable=true],[data-free][draggable=true]') ? e.target : null;
  if (img) { drag = { type: 'photo', el: img, id: +img.dataset.id, free: !!img.dataset.free, sx: e.clientX, sy: e.clientY }; }
  else if (srt) { drag = { type: 'sort', el: srt, group: srt.dataset.sortable || '', free: !!srt.dataset.free, sx: e.clientX, sy: e.clientY }; e.stopPropagation(); }
  else if (e.target.matches && e.target.matches('#sections>section[draggable=true]')) { drag = { type: 'sec', el: e.target }; }
  else return;
  drag.el.classList.add('dragging'); e.dataTransfer.effectAllowed = 'move'; e.dataTransfer.setData('text/plain', drag.type);
});
const clearMarks = () => document.querySelectorAll('.ins-l,.ins-r,.ins-t,.ins-b').forEach(x => x.classList.remove('ins-l', 'ins-r', 'ins-t', 'ins-b'));
function targetFor(e) {
  if (drag.type === 'sort') return drag.group ? e.target.closest('[data-sortable="' + drag.group + '"]') : null;
  if (drag.type === 'sec') { const t = e.target.closest('#sections>section'); return t && t.querySelector(':scope > .mv') ? t : null; }
  return e.target.closest('.gal img[data-id]');
}
function sideOf(t, e) {
  const cs = getComputedStyle(t.parentElement), r = t.getBoundingClientRect();
  const row = (cs.display === 'grid' && cs.gridTemplateColumns.trim().split(/\s+/).length > 1) || (cs.display === 'flex' && cs.flexDirection.startsWith('row'));
  return { row, before: row ? e.clientX < r.left + r.width / 2 : e.clientY < r.top + r.height / 2 };
}
document.addEventListener('dragover', e => {
  if (!drag) return;
  if (drag.type === 'photo') {
    const zone = e.target.closest('[data-drop]');
    document.querySelectorAll('[data-drop].over').forEach(x => { if (x !== zone) x.classList.remove('over'); });
    if (zone) { e.preventDefault(); zone.classList.add('over'); clearMarks(); drag.t = null; drag.zone = zone; return; }
    drag.zone = null;
  }
  const t = targetFor(e);
  if (t && t !== drag.el && !drag.el.contains(t)) {
    clearMarks();
    const sd = sideOf(t, e);
    drag.t = t; drag.before = sd.before;
    t.classList.add(sd.row ? (sd.before ? 'ins-l' : 'ins-r') : (sd.before ? 'ins-t' : 'ins-b'));
  } else if (drag.free) { clearMarks(); drag.t = null; }
  if (drag.t || drag.free) e.preventDefault(); // keep the last spot so releasing in a small gap still drops there
});
document.addEventListener('drop', async e => {
  if (!drag) return;
  if (drag.type === 'photo' && drag.zone) {
    e.preventDefault(); state[drag.zone.dataset.drop === 'cover' ? 'cover_id' : 'about_id'] = drag.id;
    busy(true, 'Placing the photo and fitting the layout...');
    try { await save(); location.reload(); } catch (err) { msg.innerHTML = '<b>' + err.message + '</b>'; busy(false); }
    return;
  }
  if (drag.t) {
    e.preventDefault();
    drag.before ? drag.t.before(drag.el) : drag.t.after(drag.el);
    if (drag.type === 'sec') applyOrder();
    drag.moved = true;
  } else if (drag.free) {
    e.preventDefault();
    if (Math.hypot(e.clientX - drag.sx, e.clientY - drag.sy) < 14) return;
    const ox = Math.round((+drag.el.dataset.ox || 0) + e.clientX - drag.sx), oy = Math.round((+drag.el.dataset.oy || 0) + e.clientY - drag.sy);
    drag.el.dataset.ox = ox; drag.el.dataset.oy = oy; drag.el.style.translate = ox + 'px ' + oy + 'px';
    drag.moved = true;
  }
});
document.addEventListener('dragend', () => {
  clearMarks();
  document.querySelectorAll('.dragging').forEach(x => x.classList.remove('dragging'));
  document.querySelectorAll('[data-drop].over').forEach(x => x.classList.remove('over'));
  resetDrag();
  if (drag && drag.moved) touched();
  drag = null;
});
const txt = el => el.innerText.replace(/ /g, ' ').replace(/\n{3,}/g, '\n\n').trim();
let dirty = false, typing = null;
// undo / redo: snapshots of the editable parts of the page
const parts = () => [document.querySelector('.hero'), document.getElementById('sections'), document.querySelector('nav span')];
const snapshot = () => JSON.stringify(parts().map(x => x.innerHTML));
let hist = [], hi = 0, savedAt = 0;
function updateHist() {
  document.getElementById('h-undo').disabled = hi <= 0;
  document.getElementById('h-redo').disabled = hi >= hist.length - 1;
}
function commit() {
  clearTimeout(typing);
  const now = snapshot();
  if (hist.length && hist[hi] === now) return;
  hist = hist.slice(0, hi + 1); hist.push(now); if (hist.length > 80) hist.shift();
  hi = hist.length - 1; updateHist();
}
function goto_(i) {
  clearTimeout(typing);
  if (i < 0 || i >= hist.length) return;
  hi = i; const h = JSON.parse(hist[hi]); parts().forEach((x, n) => { x.innerHTML = h[n]; });
  fgT = null; fg.style.opacity = 0; applyOrder(); updateHist();
  dirty = hi !== savedAt;
  msg.innerHTML = dirty ? '<b>Unsaved changes.</b> Press Save when you are done.' : '<b>Back to the saved version.</b>';
}
document.getElementById('h-undo').onclick = () => goto_(hi - 1);
document.getElementById('h-redo').onclick = () => goto_(hi + 1);
let sure = null;
document.getElementById('h-reload').onclick = e => {
  if (dirty && !sure) { e.target.textContent = 'Discard changes?'; sure = setTimeout(() => { e.target.innerHTML = '&#10227; Reload'; sure = null; }, 3000); return; }
  dirty = false; location.reload();
};
document.addEventListener('keydown', e => {
  if (!(e.ctrlKey || e.metaKey) || (e.target.isContentEditable)) return;
  const k = e.key.toLowerCase();
  if (k === 'z' && !e.shiftKey) { e.preventDefault(); goto_(hi - 1); }
  else if (k === 'y' || (k === 'z' && e.shiftKey)) { e.preventDefault(); goto_(hi + 1); }
});
document.addEventListener('input', e => { if (e.target.isContentEditable) { dirty = true; msg.innerHTML = '<b>Unsaved changes.</b> Press Save when you are done.'; clearTimeout(typing); typing = setTimeout(commit, 500); } });
document.querySelectorAll('a[href^="#"]').forEach(a => a.addEventListener('click', e => { if (a.isContentEditable) e.preventDefault(); }));
document.addEventListener('keydown', e => { if (e.key === 'Enter' && e.target.matches('h1,h2,h3,.nm,.ds,.price,.cgrid span:not([data-f="contact.hours"]),.hero a')) e.preventDefault(); });
document.addEventListener('paste', e => { if (e.target.isContentEditable) { e.preventDefault(); document.execCommand('insertText', false, (e.clipboardData || window.clipboardData).getData('text')); } });

function collect() {
  const o = { hero: {}, about: {}, services: {}, contact: {}, cats: [], team: {}, ...state };
  o.order = movable().map(x => x.id);
  o.offsets = {};
  document.querySelectorAll('[data-free]').forEach(el => { const x = +el.dataset.ox || 0, y = +el.dataset.oy || 0; if ((x || y) && el.dataset.free !== 'item' && el.dataset.free !== 'cat') o.offsets[el.dataset.free] = [x, y]; });
  o.hero_order = [...document.querySelectorAll('.hero [data-sortable=hero]')].map(x => x.dataset.key);
  o.contact_order = [...document.querySelectorAll('.cgrid [data-sortable=cfield]')].map(x => x.dataset.key);
  o.team_order = [...document.querySelectorAll('.member[data-sid]')].map(x => +x.dataset.sid);
  o.photo_order = [...document.querySelectorAll('.gal img[data-id]')].map(i => +i.dataset.id);
  document.querySelectorAll('[data-f]').forEach(el => {
    const [a, b] = el.dataset.f.split('.');
    o[a][b] = txt(el);
  });
  document.querySelectorAll('[data-cat]').forEach(c => {
    o.cats.push({
      ox: +c.dataset.ox || 0, oy: +c.dataset.oy || 0,
      name: txt(c.querySelector('[data-k=name]')),
      items: [...c.querySelectorAll('[data-item]')].map(i => ({
        ox: +i.dataset.ox || 0, oy: +i.dataset.oy || 0,
        name: txt(i.querySelector('.nm')),
        description: i.querySelector('.ds') ? txt(i.querySelector('.ds')) : '',
        price: i.querySelector('.price') ? txt(i.querySelector('.price')) : '',
      })),
    });
  });
  document.querySelectorAll('[data-team]').forEach(p => o.team[p.dataset.team] = txt(p));
  return o;
}
async function post(url, body) {
  const r = await fetch(url, { method: 'POST', headers: { 'X-CSRF-TOKEN': tok, 'Accept': 'application/json', 'Content-Type': 'application/json' }, body: body ? JSON.stringify(body) : '{}' });
  if (!r.ok) { let m = 'Something went wrong (' + r.status + ').'; try { m = (await r.json()).message || m; } catch (e) {} throw new Error(m); }
  return r.json().catch(() => ({}));
}
const busy = (on, text) => { buttons.forEach(b => b.disabled = on); if (!on) updateHist(); if (text) msg.innerHTML = '<b>' + text + '</b>'; };
async function save() { commit(); await post(base + '/inline', collect()); dirty = false; savedAt = hi; }

document.getElementById('save').onclick = async () => {
  busy(true, 'Saving...');
  try { await save(); msg.innerHTML = '<b>Saved.</b> Your changes are in.'; } catch (e) { msg.innerHTML = '<b>' + e.message + '</b>'; }
  busy(false);
};
document.getElementById('pub').onclick = async () => {
  busy(true, 'Saving and publishing...');
  try {
    await save(); const r = await post(base + '/publish-now');
    msg.innerHTML = '<b>Published.</b> Live at <a target="_blank" href="' + r.url + '">' + r.url + '</a>';
  } catch (e) { msg.innerHTML = '<b>' + e.message + '</b>'; }
  busy(false);
};
document.getElementById('redo').onclick = async () => {
  busy(true, 'The AI is designing a new look. This can take up to a minute...');
  try { await save(); await post(base + '/redesign-json'); location.reload(); } catch (e) { msg.innerHTML = '<b>' + e.message + '</b>'; busy(false); }
};
document.querySelectorAll('.rw').forEach(b => b.onclick = async () => {
  busy(true, 'The AI is rewriting this part...');
  try { await save(); await post(base + '/regenerate-json/' + b.dataset.sec); location.reload(); } catch (e) { msg.innerHTML = '<b>' + e.message + '</b>'; busy(false); }
});
hist = [snapshot()]; hi = 0; savedAt = 0; updateHist();
window.addEventListener('beforeunload', e => { if (dirty) { e.preventDefault(); e.returnValue = ''; } });
</script>
@endif
</body></html>

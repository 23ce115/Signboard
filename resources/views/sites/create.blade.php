@extends('layouts.app')
@section('wrapclass', 'wide')
@section('content')
<section class="hero2">
  <div>
    <span class="sticker">no sign-up. about a minute.</span>
    <h1>Your business is already <mark>everywhere</mark>. Now put it <span class="squiggle">in one place</span>.</h1>
    <p class="lead">Drop in an Instagram link, a menu, a few photos. {{ config('app.name') }} reads it all, checks that the facts agree, and hands back a site you can edit and publish.</p>
    <a href="#start" class="btn big">Start building ↓</a>
  </div>

  <div class="demo">
    <div class="chips"><span class="c1">menu photo</span><span class="c2">instagram link</span><span class="c3">12 photos</span></div>
    <div class="browser">
      <div class="bar"><i></i><i></i><i></i><span>yourbusiness.site</span></div>
      <div class="screen">
        <div class="m-hero"><b>Fresh mithai, made daily.</b><small>Family recipes since the 90s</small><em>Call to order</em></div>
        <div class="m-menu">
          <div><span>Kaju katli (500 g)</span><b>₹650</b></div>
          <div><span>Motichoor laddoo</span><b>₹480</b></div>
          <div><span>Festival gift box</span><b>₹900</b></div>
        </div>
      </div>
    </div>
    <span class="note">↑ the pile becomes this</span>
  </div>
</section>

<div class="strip"><div>
  @for($k=0;$k<2;$k++)
  <span>Cafés</span><span>Salons</span><span>Tailors</span><span>Gyms</span><span>Bakeries</span><span>Clinics</span><span>Tutors</span><span>Studios</span><span>Garages</span><span>Florists</span>
  @endfor
</div></div>

<section class="promises">
  <div><h3>It asks, it doesn't guess</h3><p>Two businesses with one name? Two phone numbers? You choose.</p></div>
  <div><h3>Nothing made up</h3><p>Phone, address, hours, items and prices only come from real sources. Missing means blank.</p></div>
  <div><h3>You stay in charge</h3><p>Edit any line, redo one section, publish when you're happy.</p></div>
</section>

<section class="bench" id="start">
  <h2>Start with what you've got</h2>
  <p class="sub">Just a name and a city is enough.</p>

  <form class="card" method="POST" action="/sites" enctype="multipart/form-data" data-busy>
  @csrf
  @foreach(collect($errors->all())->unique() as $e)<div class="alert err">{{ $e }}</div>@endforeach
  <div class="row2">
    <div><label>Business name *</label><input name="business_name" value="{{ old('business_name') }}" placeholder="e.g. Blue Door Café" required></div>
    <div><label>City or area</label><input name="city" value="{{ old('city') }}" placeholder="e.g. Alkapuri, Vadodara"></div>
  </div>
  <p class="hint">That's enough to start. We'll search the web for the rest. Adding an area helps if the name is common.</p>

  <details class="more" open>
    <summary>Got more? Add links, a menu or photos <span class="hint">(optional)</span></summary>

    <label>Links</label>
    <textarea name="links" rows="3" placeholder="Website, Instagram, Facebook, Google Maps, Zomato... one per line">{{ old('links') }}</textarea>
    <p class="hint">Paste any links you have. If a page can't be read, you can add its details yourself in the next step.</p>

    <div class="zones">
      <div>
        <label>Menu or price list</label>
        <div class="drop" data-ok="pdf|txt|csv|jpe?g|png|webp">
          <input type="file" name="menu[]" multiple accept=".pdf,.txt,.csv,.jpg,.jpeg,.png,.webp">
          <p><b>Menu</b><br><span class="hint">Photo, PDF, txt or csv. We read it and build the menu.</span></p>
          <ul></ul><p class="cnt"></p><p class="fnote"></p>
        </div>
      </div>
      <div>
        <label>Photos of the place</label>
        <div class="drop" data-ok="jpe?g|png|webp">
          <input type="file" name="photos[]" multiple accept=".jpg,.jpeg,.png,.webp">
          <p><b>Shop or café</b><br><span class="hint">Inside, outside, food. The first one becomes the cover.</span></p>
          <ul></ul><p class="cnt"></p><p class="fnote"></p>
        </div>
      </div>
      <div>
        <label>Team photos</label>
        <div class="drop" data-ok="jpe?g|png|webp">
          <input type="file" name="team[]" multiple accept=".jpg,.jpeg,.png,.webp">
          <p><b>Staff</b><br><span class="hint">Only if you have a team to show. You add names later.</span></p>
          <ul></ul><p class="cnt"></p><p class="fnote"></p>
        </div>
      </div>
    </div>
    <p class="hint">JPG, PNG, WEBP and PDF files up to 10 MB each. You can add or change photos on the next page.</p>
  </details>

  <button type="submit">Continue →</button>
  </form>
</section>

<script>
const MAX = 10 * 1024 * 1024;
document.querySelectorAll('.drop').forEach(drop => {
  const input = drop.querySelector('input[type=file]'),
        list = drop.querySelector('ul'),
        cnt = drop.querySelector('.cnt'),
        note = drop.querySelector('.fnote'),
        ok = new RegExp('\\.(' + drop.dataset.ok + ')$', 'i');

  ['dragenter','dragover'].forEach(ev => drop.addEventListener(ev, () => drop.classList.add('over')));
  ['dragleave','drop'].forEach(ev => drop.addEventListener(ev, () => drop.classList.remove('over')));

  // wrap the list in a row with arrows on both sides
  const row = document.createElement('div'); row.className = 'fl';
  const left = document.createElement('button'), right = document.createElement('button');
  left.type = right.type = 'button'; left.className = right.className = 'arw';
  left.innerHTML = '&#8249;'; right.innerHTML = '&#8250;';
  left.setAttribute('aria-label', 'Scroll left'); right.setAttribute('aria-label', 'Scroll right');
  list.replaceWith(row); row.append(left, list, right);
  const step = () => Math.max(120, list.clientWidth * 0.8);
  const sync = () => {
    left.disabled = list.scrollLeft <= 1;
    right.disabled = list.scrollLeft + list.clientWidth >= list.scrollWidth - 1;
    const more = list.scrollWidth > list.clientWidth + 1;
    left.style.visibility = right.style.visibility = more ? 'visible' : 'hidden';
  };
  [[left, -1], [right, 1]].forEach(([btn, dir]) => btn.addEventListener('click', e => {
    e.preventDefault(); e.stopPropagation(); list.scrollBy({ left: dir * step() });
  }));
  list.addEventListener('scroll', sync);
  window.addEventListener('resize', sync);

  function render() {
    const files = [...input.files];
    list.innerHTML = '';
    files.forEach(f => {
      const li = document.createElement('li'); li.title = f.name; li.textContent = f.name;
      list.appendChild(li);
    });
    row.classList.toggle('has', files.length > 0);
    list.scrollLeft = 0;
    cnt.innerHTML = '';
    if (files.length) {
      cnt.append(files.length + (files.length === 1 ? ' file added' : ' files added'));
      const b = document.createElement('button'); b.type = 'button'; b.textContent = 'Clear';
      b.addEventListener('click', e => { e.preventDefault(); e.stopPropagation(); input.value = ''; note.textContent = ''; render(); });
      cnt.appendChild(b);
    }
    requestAnimationFrame(sync);
  }

  input.addEventListener('change', () => {
    const keep = new DataTransfer(), skipped = [];
    [...input.files].forEach(f => {
      if (!ok.test(f.name)) skipped.push(f.name + ' (not supported here)');
      else if (f.size > MAX) skipped.push(f.name + ' (over 10 MB)');
      else keep.items.add(f);
    });
    input.files = keep.files;
    note.textContent = skipped.length ? 'Skipped: ' + skipped.join(', ') : '';
    render();
  });
});
</script>
@endsection

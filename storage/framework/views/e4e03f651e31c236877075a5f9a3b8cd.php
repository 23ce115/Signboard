
<?php $__env->startSection('wrapclass', 'wide'); ?>
<?php $__env->startSection('content'); ?>
<section class="hero2">
  <div>
    <span class="sticker">no sign-up. about a minute.</span>
    <h1>Your business is already <mark>everywhere</mark>. Now put it <span class="squiggle">in one place</span>.</h1>
    <p class="lead">Drop in an Instagram link, a PDF menu, a few photos. <?php echo e(config('app.name')); ?> reads it all, checks that the facts agree, and hands back a site you can edit and publish.</p>
    <a href="#start" class="btn big">Start building ↓</a>
  </div>

  <div class="demo">
    <div class="chips"><span class="c1">menu.pdf</span><span class="c2">instagram link</span><span class="c3">12 photos</span></div>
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
  <?php for($k=0;$k<2;$k++): ?>
  <span>Cafés</span><span>Salons</span><span>Tailors</span><span>Gyms</span><span>Bakeries</span><span>Clinics</span><span>Tutors</span><span>Studios</span><span>Garages</span><span>Florists</span>
  <?php endfor; ?>
</div></div>

<section class="promises">
  <div><h3>It asks, it doesn't guess</h3><p>Two businesses with one name? Two phone numbers? You choose.</p></div>
  <div><h3>Nothing made up</h3><p>Phone, address and hours only come from real sources. Missing means blank.</p></div>
  <div><h3>You stay in charge</h3><p>Edit any line, redo one section, publish when you're happy.</p></div>
</section>

<section class="bench" id="start">
  <h2>Start with what you've got</h2>
  <p class="sub">Just a name and a city is enough.</p>

  <form class="card" method="POST" action="/sites" enctype="multipart/form-data" data-busy>
  <?php echo csrf_field(); ?>
  <?php $__currentLoopData = collect($errors->all())->unique(); $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $e): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?><div class="alert err"><?php echo e($e); ?></div><?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
  <div class="row2">
    <div><label>Business name *</label><input name="business_name" value="<?php echo e(old('business_name')); ?>" placeholder="e.g. Blue Door Café" required></div>
    <div><label>City or area</label><input name="city" value="<?php echo e(old('city')); ?>" placeholder="e.g. Alkapuri, Vadodara"></div>
  </div>
  <p class="hint">That's enough to start. We'll search the web for the rest. Adding an area helps if the name is common.</p>

  <details class="more">
    <summary>Got more? Add links or files <span class="hint">(optional)</span></summary>
    <label>Links</label>
    <textarea name="links" rows="3" placeholder="Website, Instagram, Facebook, Google Maps, Zomato... one per line"><?php echo e(old('links')); ?></textarea>
    <p class="hint">Instagram and Facebook block automated reading. You can paste their text in the next step.</p>
    <label>Files</label>
    <div class="drop" id="drop">
      <input type="file" name="files[]" id="files" multiple accept=".pdf,.txt,.csv,.jpg,.jpeg,.png,.webp">
      <p><b>Drop files here</b> or click to browse<br><span class="hint">PDF menu, price list (txt/csv), photos. Up to 10 MB each.</span></p>
      <ul id="flist"></ul>
    </div>
  </details>

  <button type="submit">Continue →</button>
  </form>
</section>

<script>
const drop = document.getElementById('drop'), files = document.getElementById('files'),
      flist = document.getElementById('flist'), fnote = document.getElementById('fnote');
const OK = /\.(pdf|txt|csv|jpe?g|png|webp)$/i, MAX = 10 * 1024 * 1024;

['dragenter','dragover'].forEach(ev => drop.addEventListener(ev, () => drop.classList.add('over')));
['dragleave','drop'].forEach(ev => drop.addEventListener(ev, () => drop.classList.remove('over')));

files.addEventListener('change', () => {
  const keep = new DataTransfer(), skipped = [];
  [...files.files].forEach(f => {
    if (!OK.test(f.name)) skipped.push(f.name + ' (not supported)');
    else if (f.size > MAX) skipped.push(f.name + ' (over 10 MB)');
    else keep.items.add(f);
  });
  files.files = keep.files;
  fnote.textContent = skipped.length
    ? 'Skipped: ' + skipped.join(', ') + '. Only PDF, TXT, CSV, JPG, PNG and WEBP files are accepted.'
    : '';
  flist.innerHTML = [...files.files].map(f => '<li>' + f.name.replace(/</g, '') + '</li>').join('');
});
</script>
<?php $__env->stopSection(); ?>
<?php echo $__env->make('layouts.app', array_diff_key(get_defined_vars(), ['__data' => 1, '__path' => 1]))->render(); ?><?php /**PATH C:\Users\Shrey Chauhan\Documents\AI-Builder\ai-website-builder\resources\views/sites/create.blade.php ENDPATH**/ ?>

<?php $__env->startSection('title', $site->business_name); ?>
<?php $__env->startSection('content'); ?>
<h1><?php echo e($site->business_name); ?></h1>
<p class="sub"><?php echo e($site->city); ?> <span class="badge <?php echo e($site->status); ?>"><?php echo e($site->status); ?></span></p>

<?php $step = $site->status === 'published' ? 4 : ($site->content ? 3 : ($open->count() ? 2 : 1)); ?>
<ol class="stepper">
<?php $__currentLoopData = ['Sources','Confirm','Edit','Publish']; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $i => $s): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<li class="<?php echo e($i+1 < $step ? 'done' : ($i+1 == $step ? 'now' : '')); ?>"><b><?php echo e($i+1); ?></b><?php echo e($s); ?></li>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
</ol>

<div class="card">
<h2>1. Sources</h2>
<p class="sub">What the app has to work with.</p>
<?php $__empty_1 = true; $__currentLoopData = $site->sources; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $s): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); $__empty_1 = false; ?>
<div class="src">
  <span><?php echo e(ucfirst($s->type)); ?>: <?php echo e($s->label); ?><br>
  <?php if($s->status !== 'ok'): ?><small>Could not read this. Paste its details below.</small><?php endif; ?></span>
  <span class="badge <?php echo e($s->status); ?>"><?php echo e($s->status); ?></span>
</div>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); if ($__empty_1): ?>
<p class="hint">No sources yet.</p>
<?php endif; ?>

<form method="POST" action="/sites/<?php echo e($site->id); ?>/notes"><?php echo csrf_field(); ?>
<label>Add details by hand</label>
<textarea name="note" rows="3" placeholder="Anything we should know? Opening hours, phone number, specialities, how you'd describe your business..."></textarea>
<button class="ghost" type="submit">Add note</button>
</form>
</div>

<div class="card">
<h2>2. Research and build</h2>
<p class="sub">Searches the web, reads your sources, and asks you if anything is unclear.</p>
<form method="POST" action="/sites/<?php echo e($site->id); ?>/build" data-busy data-overlay><?php echo csrf_field(); ?>
<button type="submit"><?php echo e($site->content ? 'Re-run research and regenerate everything' : 'Research and build my website'); ?></button>
</form>
</div>

<?php if($open->count()): ?>
<div class="card">
<h2>3. Please confirm</h2>
<p class="sub">I won't guess. Pick the right answer or type your own.</p>
<form method="POST" action="/sites/<?php echo e($site->id); ?>/resolve" data-busy data-overlay><?php echo csrf_field(); ?>
<?php $__currentLoopData = $open; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $c): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<fieldset>
<legend><?php echo e($c->field === 'business' ? 'Several businesses match. Which one is yours?' : 'Sources disagree about: '.$c->field); ?></legend>
<?php $__currentLoopData = $c->options; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $o): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<label class="opt"><input type="radio" name="choice[<?php echo e($c->id); ?>]" value="<?php echo e($o['value']); ?>"><span><?php echo e($o['value']); ?> <small class="hint">(<?php echo e($o['source']); ?>)</small></span></label>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
<input name="custom[<?php echo e($c->id); ?>]" placeholder="None of these. Type the correct value">
</fieldset>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
<button type="submit">Continue</button>
</form>
</div>

<?php elseif($site->content): ?>
<?php $c = $site->content; ?>
<form method="POST" action="/sites/<?php echo e($site->id); ?>"><?php echo csrf_field(); ?> <?php echo method_field('PUT'); ?>
<div class="card">
<h2>3. Edit your website</h2>
<p class="sub">Save before regenerating a section, because regenerating replaces unsaved edits in that section.</p>

<h3>Hero</h3>
<label>Headline</label><input name="hero[headline]" value="<?php echo e(data_get($c,'hero.headline')); ?>">
<label>Subheadline</label><input name="hero[subheadline]" value="<?php echo e(data_get($c,'hero.subheadline')); ?>">
<label>Button text</label><input name="hero[cta]" value="<?php echo e(data_get($c,'hero.cta')); ?>">
<button class="ghost" type="submit" form="regen-hero">Regenerate hero</button>
</div>

<div class="card">
<h3 style="margin-top:0">About</h3>
<label>Title</label><input name="about[title]" value="<?php echo e(data_get($c,'about.title')); ?>">
<label>Text</label><textarea name="about[body]" rows="5"><?php echo e(data_get($c,'about.body')); ?></textarea>
<button class="ghost" type="submit" form="regen-about">Regenerate about</button>
</div>

<div class="card">
<h3 style="margin-top:0">Services</h3>
<label>Section title</label><input name="services[title]" value="<?php echo e(data_get($c,'services.title')); ?>">
<?php $items = collect(data_get($c,'services.items', []))->push(['name'=>'','description'=>'','price'=>'']); ?>
<label>Items <small class="hint">(last row is empty, to add one more)</small></label>
<?php $__currentLoopData = $items; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $i => $it): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<div class="row3">
<input name="items[<?php echo e($i); ?>][name]" placeholder="Name" value="<?php echo e($it['name'] ?? ''); ?>">
<input name="items[<?php echo e($i); ?>][description]" placeholder="Description" value="<?php echo e($it['description'] ?? ''); ?>">
<input name="items[<?php echo e($i); ?>][price]" placeholder="Price" value="<?php echo e($it['price'] ?? ''); ?>">
</div>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
<button class="ghost" type="submit" form="regen-services">Regenerate services</button>
</div>

<div class="card">
<h3 style="margin-top:0">Contact</h3>
<p class="hint">Only verified facts go here. Missing items stay empty until you fill them in.</p>
<div class="row2">
<?php $__currentLoopData = ['phone','email','address','hours']; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $f): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<?php $v = data_get($c, 'contact.'.$f); ?>
<div><label><?php echo e(ucfirst($f)); ?> <?php if(!$v): ?><span class="badge failed">not found</span><?php endif; ?></label>
<input name="contact[<?php echo e($f); ?>]" value="<?php echo e($v); ?>" class="<?php echo e($v ? '' : 'warn'); ?>"></div>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
</div>
<button type="submit">Save changes</button>
</div>
</form>

<?php $__currentLoopData = ['hero','about','services']; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $sec): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<form id="regen-<?php echo e($sec); ?>" method="POST" action="/sites/<?php echo e($site->id); ?>/regenerate/<?php echo e($sec); ?>" data-busy><?php echo csrf_field(); ?></form>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>

<div class="card">
<h2>4. Publish</h2>
<p class="sub">Makes the site live at a public link.</p>
<form method="POST" action="/sites/<?php echo e($site->id); ?>/publish"><?php echo csrf_field(); ?><button type="submit">Publish to public URL</button></form>
<?php if($site->status === 'published'): ?>
<p style="margin-top:14px">Live at <a href="/s/<?php echo e($site->slug); ?>" target="_blank"><?php echo e(url('/s/'.$site->slug)); ?></a></p>
<?php endif; ?>
</div>
<?php endif; ?>
<?php $__env->stopSection(); ?>
<?php echo $__env->make('layouts.app', array_diff_key(get_defined_vars(), ['__data' => 1, '__path' => 1]))->render(); ?><?php /**PATH C:\Users\Shrey Chauhan\Documents\AI-Builder\ai-website-builder\resources\views/sites/show.blade.php ENDPATH**/ ?>
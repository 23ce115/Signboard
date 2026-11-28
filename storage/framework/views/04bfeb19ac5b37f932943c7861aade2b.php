<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title><?php echo e($site->business_name); ?></title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;700&family=Fraunces:opsz,wght@9..144,600;9..144,700&display=swap" rel="stylesheet">
<style>
:root{--paper:#f7f2e9;--ink:#26221c;--muted:#6f675a;--line:#ddd3c0;--brand:#1f5c4a;--dark:#173d32;--accent:#d4602a}
*{box-sizing:border-box}
html{scroll-behavior:smooth}
body{margin:0;background:var(--paper);color:var(--ink);font:17px/1.7 "DM Sans",system-ui,sans-serif}
h1,h2,h3{font-family:Fraunces,Georgia,serif;letter-spacing:-.015em;margin:0}
nav{position:sticky;top:0;z-index:10;background:rgba(247,242,233,.95);border-bottom:1px solid var(--line)}
nav div{max-width:1040px;margin:auto;padding:14px 22px;display:flex;justify-content:space-between;align-items:center;gap:16px}
nav b{font-family:Fraunces,Georgia,serif;font-size:20px}
nav a{color:var(--ink);text-decoration:none;margin-left:22px;font-size:15px}
nav a:hover{color:var(--accent)}
.hero{position:relative;color:#fff;background:var(--dark) center/cover no-repeat}
.hero::before{content:"";position:absolute;inset:0;background:linear-gradient(90deg,rgba(15,35,28,.88),rgba(15,35,28,.45))}
.hero div{position:relative;max-width:1040px;margin:auto;padding:110px 22px 120px}
.hero h1{font-size:clamp(34px,6vw,62px);line-height:1.05;max-width:760px}
.hero p{font-size:20px;max-width:560px;margin:18px 0 30px;opacity:.92}
.hero a{display:inline-block;background:var(--accent);color:#fff;padding:14px 28px;border-radius:10px;text-decoration:none;font-weight:700;box-shadow:0 4px 0 #a14818}
.hero a:hover{transform:translateY(1px);box-shadow:0 3px 0 #a14818}
section{max-width:1040px;margin:auto;padding:80px 22px}
.about{display:grid;grid-template-columns:1fr 1.5fr;gap:48px}
.about h2{font-size:clamp(28px,4vw,38px);line-height:1.15}
.about h2::after{content:"";display:block;width:56px;height:4px;background:var(--accent);border-radius:4px;margin-top:16px}
.about p{margin:0;font-size:18px;white-space:pre-line}
.menu{background:#fffdf8;border-top:1px solid var(--line);border-bottom:1px solid var(--line);max-width:none}
.menu>div{max-width:820px;margin:auto}
.menu h2{font-size:clamp(28px,4vw,38px);margin-bottom:28px;text-align:center}
.item{display:flex;align-items:baseline;gap:12px;padding:16px 0;border-bottom:1px dashed var(--line)}
.item:last-child{border:0}
.item h3{font-size:20px}
.item p{margin:2px 0 0;color:var(--muted);font-size:15px;line-height:1.5}
.item .dots{flex:1;border-bottom:2px dotted #cfc5b0;transform:translateY(-4px);min-width:20px}
.item .price{font-weight:700;color:var(--brand);white-space:nowrap}
.gal h2{font-size:clamp(28px,4vw,38px);margin-bottom:24px}
.gal .cols{columns:3 240px;column-gap:14px}
.gal img{width:100%;margin-bottom:14px;border-radius:12px;display:block;break-inside:avoid}
.contact{background:var(--dark);color:#fff;max-width:none}
.contact>div{max-width:1040px;margin:auto}
.contact h2{font-size:clamp(28px,4vw,38px);margin-bottom:28px}
.cgrid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:28px}
.cgrid small{display:block;text-transform:uppercase;letter-spacing:.12em;font-size:12px;color:#9fc3b6;margin-bottom:4px}
.cgrid a{color:#fff}
footer{background:#10281f;color:#8fae a2;text-align:center;padding:22px;font-size:14px;color:#8aa89b}
@media(max-width:760px){.about{grid-template-columns:1fr;gap:24px}.hero div{padding:70px 22px 80px}nav a{margin-left:14px}section{padding:56px 22px}}
</style></head><body>
<?php $hero = $images->first(); ?>
<nav><div><b><?php echo e($site->business_name); ?></b>
<span><a href="#about">About</a><a href="#services">Services</a><a href="#contact">Contact</a></span></div></nav>

<header class="hero" <?php if($hero): ?> style="background-image:url('<?php echo e($hero); ?>')" <?php endif; ?>>
<div>
<h1><?php echo e(data_get($c,'hero.headline', $site->business_name)); ?></h1>
<p><?php echo e(data_get($c,'hero.subheadline')); ?></p>
<?php if(data_get($c,'hero.cta')): ?><a href="#contact"><?php echo e(data_get($c,'hero.cta')); ?></a><?php endif; ?>
</div></header>

<section id="about" class="about">
<h2><?php echo e(data_get($c,'about.title','About us')); ?></h2>
<p><?php echo e(data_get($c,'about.body')); ?></p>
</section>

<?php if(data_get($c,'services.items')): ?>
<section id="services" class="menu"><div>
<h2><?php echo e(data_get($c,'services.title','Services')); ?></h2>
<?php $__currentLoopData = $c['services']['items']; $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $it): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?>
<div class="item">
  <div><h3><?php echo e($it['name']); ?></h3><?php if(!empty($it['description'])): ?><p><?php echo e($it['description']); ?></p><?php endif; ?></div>
  <?php if(!empty($it['price'])): ?><span class="dots"></span><span class="price"><?php echo e($it['price']); ?></span><?php endif; ?>
</div>
<?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?>
</div></section>
<?php endif; ?>

<?php if($images->count() > 1): ?>
<section class="gal"><h2>A look inside</h2>
<div class="cols"><?php $__currentLoopData = $images->slice(1); $__env->addLoop($__currentLoopData); foreach($__currentLoopData as $img): $__env->incrementLoopIndices(); $loop = $__env->getLastLoop(); ?><img src="<?php echo e($img); ?>" alt="<?php echo e($site->business_name); ?>" loading="lazy"><?php endforeach; $__env->popLoop(); $loop = $__env->getLastLoop(); ?></div>
</section>
<?php endif; ?>

<section id="contact" class="contact"><div>
<h2>Come say hello</h2>
<div class="cgrid">
<?php if(data_get($c,'contact.phone')): ?><div><small>Phone</small><a href="tel:<?php echo e(preg_replace('/[^\d+]/','',data_get($c,'contact.phone'))); ?>"><?php echo e(data_get($c,'contact.phone')); ?></a></div><?php endif; ?>
<?php if(data_get($c,'contact.email')): ?><div><small>Email</small><a href="mailto:<?php echo e(data_get($c,'contact.email')); ?>"><?php echo e(data_get($c,'contact.email')); ?></a></div><?php endif; ?>
<?php if(data_get($c,'contact.address')): ?><div><small>Address</small><?php echo e(data_get($c,'contact.address')); ?></div><?php endif; ?>
<?php if(data_get($c,'contact.hours')): ?><div><small>Hours</small><?php echo nl2br(e(data_get($c,'contact.hours'))); ?></div><?php endif; ?>
</div></div></section>

<footer>&copy; <?php echo e(date('Y')); ?> <?php echo e($site->business_name); ?></footer>
</body></html><?php /**PATH C:\Users\Shrey Chauhan\Documents\AI-Builder\ai-website-builder\resources\views/sites/public.blade.php ENDPATH**/ ?>
<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title><?php echo $__env->yieldContent('title', config('app.name')); ?></title>
<script>
(function(){try{
  var t = localStorage.getItem('theme');
  if(!t) t = matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  document.documentElement.dataset.theme = t;
}catch(e){}})();
</script>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Caveat:wght@600&family=DM+Sans:wght@400;500;700&family=Fraunces:opsz,wght@9..144,600;9..144,700&display=swap" rel="stylesheet">
<link rel="stylesheet" href="<?php echo e(asset('css/app.css')); ?>">
</head><body>
<header class="top"><div>
  <a class="logo" href="/"><i></i><?php echo e(config('app.name')); ?></a>
  <span class="right">
    <button type="button" class="theme" id="theme" aria-label="Toggle light and dark mode" title="Toggle theme">
      <svg class="i-moon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>
      <svg class="i-sun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>
    </button>
  </span>
</div></header>
<main class="wrap <?php echo $__env->yieldContent('wrapclass'); ?>">
<?php if(session('error')): ?><div class="alert err"><?php echo e(session('error')); ?></div><?php endif; ?>
<?php if(session('ok')): ?><div class="alert ok"><?php echo e(session('ok')); ?></div><?php endif; ?>
<?php echo $__env->yieldContent('content'); ?>
</main>

<div id="overlay" class="overlay" hidden>
  <div class="ocard">
    <div class="spin"></div>
    <h2>Building your website</h2>
    <ol id="osteps"></ol>
    <p class="hint">Keep this tab open. It can take up to a minute.</p>
  </div>
</div>

<script>
document.getElementById('theme').addEventListener('click', () => {
  const r = document.documentElement;
  r.dataset.theme = r.dataset.theme === 'dark' ? 'light' : 'dark';
  try { localStorage.setItem('theme', r.dataset.theme); } catch(e){}
});

const steps = ['Reading your files and links','Searching the web for real details','Checking that sources agree','Writing copy from facts only','Putting the page together'];
const overlay = document.getElementById('overlay'), list = document.getElementById('osteps');
let timer;
function showOverlay(){
  list.innerHTML = steps.map(s => '<li>'+s+'</li>').join('');
  const items = list.children; let i = 0;
  items[0].className = 'now'; overlay.hidden = false;
  timer = setInterval(() => {
    if (i < items.length - 1) { items[i].className = 'done'; items[++i].className = 'now'; }
  }, 6000);
}
window.addEventListener('pageshow', () => { overlay.hidden = true; clearInterval(timer); });
document.querySelectorAll('form[data-busy]').forEach(f => f.addEventListener('submit', e => {
  if (f.hasAttribute('data-overlay')) { showOverlay(); return; }
  const b = e.submitter; if (!b) return;
  setTimeout(() => { b.disabled = true; b.textContent = 'Working on it...'; }, 0);
}));
</script>
</body></html><?php /**PATH C:\Users\Shrey Chauhan\Documents\AI-Builder\ai-website-builder\resources\views/layouts/app.blade.php ENDPATH**/ ?>
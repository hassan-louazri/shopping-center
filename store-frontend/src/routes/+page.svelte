<script lang="ts">
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import ArrowUpRight from '@lucide/svelte/icons/arrow-up-right';
  import Card from '#lib/Card.svelte';
  import PerfumeScene from '#lib/PerfumeScene.svelte';
  import ProductImage from '#lib/ProductImage.svelte';
  import { articles, articleUrl } from '#lib/journal.ts';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
  const story = articles[0];
</script>

<svelte:head>
  <title>Perfumera | Perfumes inspired by North Africa and the Middle East</title>
  <meta name="description" content="Explore woody, floral, fresh and amber perfumes. Compare notes, sizes and prices, then choose delivery or pickup." />
</svelte:head>

<section class="hero" aria-labelledby="collection">
  <div class="wrap hero-inner">
    <div class="copy">
      <p class="kicker">The fragrance collection</p>
      <h1 id="collection">From rose<br /> <em>to oud.</em></h1>
      <p class="intro">Orange blossom, saffron and smoky woods. Discover perfumes inspired by North Africa and the Middle East.</p>
      <a class="button light" href="/shop">Shop perfumes <ArrowRight /></a>
    </div>
    <div class="scene"><PerfumeScene /></div>
  </div>
</section>
<section class="wrap section edit">
  <div class="section-head">
    <h2>Featured perfumes</h2>
    <a class="link" href="/shop">View all <ArrowUpRight /></a>
  </div>
  {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
  {#if data.products.length}
    <div class="grid">
      {#each data.products as product (product.id)}
        <Card {product} saved={data.saved} currency={data.shop.currency} />
      {/each}
    </div>
  {:else}
    <p class="muted">The next collection is on its way. Explore our journal in the meantime.</p>
  {/if}
</section>
<a class="wrap section story" href={articleUrl(story.slug)}>
  <div class="photo"><ProductImage image={story.image} /></div>
  <div class="story-content">
    <p class="kicker">From the journal</p>
    <h2>{story.title}</h2>
    <p>{story.intro}</p>
    <span class="link">Read the story <ArrowUpRight /></span>
  </div>
</a>

<style>
  .hero { overflow: hidden; color: #fff4df; background: radial-gradient(ellipse at 73% 56%, #8c402e, transparent 49%),
    linear-gradient(114deg, #26121c 4%, #481c29 54%, #2e1019); }
  .hero-inner { display: grid; grid-template-columns: 46% 54%; align-items: center; }
  .copy { padding: clamp(44px, 4vw, 86px) 0; margin-left: 6%; z-index: 1; }
  .scene { align-self: end; }
  .hero .kicker { display: flex; align-items: center; gap: 14px; letter-spacing: .2em; font-size: clamp(.68rem, .81vw, .86rem); color: #f5ce91; }
  .hero .kicker::before { content: ''; width: 35px; height: 1px; background: currentColor; }
  h1 { font-size: clamp(4.6rem, 7.55vw, 9.3rem); font-weight: 390; letter-spacing: -.05em; line-height: .92; margin: .34em 0 .17em; }
  em { color: #f7ca8b; font-weight: 365; }
  .intro { font-size: clamp(1rem, 1.13vw, 1.25rem); line-height: 1.65; color: #f0ded4; max-width: 40ch; }
  .hero .button { margin-top: 30px; gap: 32px; }
  .hero .button:focus-visible { outline-color: #ffdda4; }
  .edit { margin-top: clamp(38px, 4.1vw, 72px); }
  .story { display: grid; grid-template-columns: 42% 1fr; align-items: center; background: var(--sand); }
  .photo { height: clamp(320px, 31vw, 520px); mix-blend-mode: multiply; }
  .photo :global(img) { object-fit: contain; }
  .story-content { padding: clamp(28px, 4vw, 82px); }
  .story h2 { margin-block: 28px 12px; }
  .story p:not(.kicker) { max-width: 43ch; }
  .story .link { margin-top: 32px; }
  @media (max-width: 1040px) {
    .copy { margin-left: 0; }
    .scene { width: 117%; margin-left: -6%; }
    h1 { font-size: clamp(3.8rem, 8.3vw, 5.4rem); }
  }
  @media (max-width: 760px) {
    .hero { background: radial-gradient(ellipse at 50% 78%, #8c402e, transparent 53%), linear-gradient(#2c1220, #4e1e29); }
    .hero-inner { display: flex; flex-direction: column; text-align: center; }
    .copy { padding: 42px 0 14px; }
    .hero .kicker { justify-content: center; font-size: .65rem; gap: 10px; }
    .hero .kicker::before, .hero .kicker::after { content: ''; width: 18px; height: 1px; background: currentColor; }
    h1 { font-size: clamp(3.55rem, 14vw, 5rem); }
    .intro { margin-inline: auto; font-size: .94rem; max-width: 36ch; }
    .hero .button { margin-top: 22px; min-height: 46px; padding: 11px 20px; font-size: .93rem; }
    .scene { width: min(113%, 480px); flex-shrink: 0; margin: 0; align-self: center; }
    .story { grid-template-columns: 1fr; }
    .photo { height: 260px; }
    .story-content { padding-top: 18px; }
  }
</style>

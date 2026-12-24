<script lang="ts">
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import ArrowUpRight from '@lucide/svelte/icons/arrow-up-right';
  import Plus from '@lucide/svelte/icons/plus';
  import Card from '#lib/Card.svelte';
  import ProductImage from '#lib/ProductImage.svelte';
  import { productUrl, money } from '#lib/catalog.ts';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
</script>

<svelte:head>
  <title>Orma | Furniture, lighting &amp; homewares</title>
  <meta name="description" content="Discover the Orma collection of furniture, textiles, lighting and objects for your home. Choose delivery or studio pickup." />
</svelte:head>

<section class="hero" aria-label="The living collection">
  <div class="scene">
    <ProductImage image="/images/room.webp" alt="A walnut lounge chair beside a cream lamp in afternoon sunlight" eager />
    {#each data.products as item}
      {#if item.image === '/images/lounge.webp' || item.image === '/images/dome.webp'}
        <a class={['spot icon', { lamp: item.image.includes('dome') }]} href={productUrl(item.id)}
          aria-label={'Shop ' + item.name}>
          <Plus />
          <span>{item.name} · {money(item.price, data.shop.currency)}</span>
        </a>
      {/if}
    {/each}
  </div>
  <div class="wrap hero-inner">
    <div>
      <p class="kicker">The living collection</p>
      <h1>Made for<br /><em>slow living.</em></h1>
      <a class="button light" href="/shop">Shop the collection <ArrowRight /></a>
    </div>
  </div>
</section>
<section class="wrap section edit">
  <div class="section-head">
    <h2>Selected pieces</h2>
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
<a class="wrap section story" href="/journal/reading-corner">
  <div class="photo"><ProductImage image="/images/paper.webp" /></div>
  <div class="story-content">
    <p class="kicker">From the journal</p>
    <h2>A corner for reading</h2>
    <p>How to bring a seat, a pool of light and a few quiet textures together.</p>
    <span class="link">Read the story <ArrowUpRight /></span>
  </div>
</a>

<style>
  .hero { position: relative; overflow: hidden; color: #fffcf2; background: #855331; }
  .scene, .scene::after, .hero-inner { position: absolute; inset: 0; }
  .scene::after { content: ''; pointer-events: none; background: linear-gradient(90deg, #32190891, #411f083e 37%, transparent 62%); }
  .hero-inner { display: flex; align-items: center; position: relative; padding-block: 52px; min-height: clamp(440px, 38.46vw, 780px); pointer-events: none; }
  .hero-inner > div { margin-left: 3.2%; }
  .hero .kicker { display: flex; align-items: center; gap: 14px; letter-spacing: .18em; font-size: clamp(.7rem, .85vw, .87rem); }
  .hero .kicker::before { content: ''; width: 34px; height: 1px; background: currentColor; }
  h1 { font-size: clamp(4.8rem, 7vw, 8.7rem); font-weight: 390; letter-spacing: -.054em; line-height: .94; margin: .33em 0 .37em; }
  em { font-weight: 380; }
  .hero .button { pointer-events: auto; gap: 28px; min-height: 54px; }
  .spot { z-index: 1; position: absolute; left: 62.3%; top: 55%; transform: translate(-50%, -50%);
    background: #1a0f0740; border: 1px solid #fff8; color: white; backdrop-filter: blur(7px); height: 40px; width: 40px; }
  .lamp { left: 84%; top: 34%; }
  .spot span { position: absolute; top: calc(100% + 10px); padding: 10px 14px; border-radius: 3px; background: var(--paper);
    color: var(--ink); font-size: .9rem; width: max-content; max-width: 235px; visibility: hidden; text-align: center; }
  .spot:hover, .spot:focus-visible { color: var(--ink); background: var(--paper); }
  .spot:hover span, .spot:focus-visible span { visibility: visible; }
  .edit { margin-top: clamp(38px, 4.1vw, 72px); }
  .story { display: grid; grid-template-columns: 1fr 1fr; align-items: center; background: #ebe7df; }
  .photo { height: clamp(295px, 32vw, 560px); }
  .photo :global(img) { object-fit: contain; mix-blend-mode: multiply; }
  .story-content { padding: clamp(30px, 4vw, 82px); }
  .story h2 { margin-block: 28px 12px; }
  .story p:not(.kicker) { max-width: 35ch; }
  .story .link { margin-top: 32px; }
  @media (max-width: 1000px) {
    .hero-inner { min-height: 410px; }
    .hero-inner > div { margin-left: 0; }
    .scene { left: calc(41% - 450px); width: 1065px; }
    .scene::after { background: linear-gradient(90deg, #351502ab 26%, transparent 80%); }
    h1 { font-size: clamp(4rem, 8vw, 5.2rem); }
    .spot.lamp { display: none; }
  }
  @media (max-width: 720px) {
    .hero { background: #996038; }
    .hero-inner { min-height: clamp(490px, 126vw, 655px); align-items: start; padding-top: 42px; }
    .scene { width: 190%; inset: auto -16% 0 auto; height: 63%; }
    .scene :global(img), .scene :global(svg:not(.lucide)) { object-position: 80% 50%; }
    .scene::after { background: linear-gradient(#996038, #99603800 30%); }
    .hero .kicker { font-size: .67rem; }
    h1 { font-size: clamp(3.55rem, 12vw, 5rem); margin-block: .32em .36em; }
    .hero .button { min-height: 46px; padding: 11px 18px; font-size: .9rem; }
    .spot { display: none; }
    .story { grid-template-columns: 1fr; }
    .photo { height: 240px; }
    .story-content { padding-top: 12px; }
  }
</style>

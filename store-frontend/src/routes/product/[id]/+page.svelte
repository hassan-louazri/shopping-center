<script lang="ts">
  import { shoppingForm } from '#lib/shopping.ts';
  import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
  import Truck from '@lucide/svelte/icons/truck';
  import Store from '@lucide/svelte/icons/store';
  import Save from '#lib/Save.svelte';
  import ProductImage from '#lib/ProductImage.svelte';
  import { money, perfumeDetails, shopUrl } from '#lib/catalog.ts';
  import { MAX_QUANTITY } from '#lib/bag.ts';
  import type { PageProps } from './$types';

  let { data, form }: PageProps = $props();
  let item = $derived(data.product);
  let bottle = $derived(perfumeDetails(item));
</script>

<svelte:head>
  <title>{item.name} | Perfumera</title>
  <meta name="description" content={item.description?.slice(0, 155) || item.name} />
</svelte:head>
<div class="wrap">
  <nav class="breadcrumb" aria-label="Breadcrumb">
    <a href="/shop">Shop</a> /
    {#if item.category}<a href={shopUrl({ category: item.category })}>{item.category}</a> /{/if}
    <span>{item.name}</span>
  </nav>
  <article>
    <div class="photo">
      <ProductImage image={item.image} alt={item.name} eager />
      <div class="save"><Save id={item.id} name={item.name} saved={data.saved.includes(item.id)} /></div>
    </div>
    <div class="stack">
      <p class="kicker">{item.category || 'The collection'}</p>
      <h1>{item.name}</h1>
      <p class="price">
        {money(item.price, data.shop.currency)}
        {#if bottle}<span class="muted">{money(bottle.per100, data.shop.currency)} per 100 ml</span>{/if}
      </p>
      {#if item.description}<p class="description">{item.description}</p>{/if}
      {#if item.quantity}
        <p class="stock">{item.quantity <= 5 ? 'Only ' + item.quantity + ' left' : 'In stock'}</p>
      {:else}
        <p role="status" class="error">Sold out</p>
      {/if}
      {#if form?.message}<p role="alert" class="alert">{form.message} <a class="underline" href="/bag">View bag</a></p>{/if}
      <form method="POST" action="?/changeBag" {@attach shoppingForm} class="inline">
        <input type="hidden" name="id" value={item.id} />
        {#if item.quantity}
          <label>
            <span class="sr-only">Quantity</span>
            <input name="quantity" type="number" min="1" max={Math.min(item.quantity, MAX_QUANTITY)} value="1" required />
          </label>
        {/if}
        <button class="button wide" disabled={!item.quantity} name="intent" value="add"><ShoppingBag /> Add to bag</button>
      </form>
      <div class="perks">
        <div class="inline"><Truck /> {data.shop.shipping ? money(data.shop.shipping, data.shop.currency) : 'Free'} delivery. Pay on arrival.</div>
        <div class="inline"><Store /> {data.shop.pickup}</div>
        <a href="/delivery" class="underline">Delivery &amp; pickup details</a>
      </div>
    </div>
  </article>
</div>

<style>
  article { display: grid; grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr); gap: 7%; align-items: center; margin-bottom: 84px; }
  .photo { position: relative; background: var(--sand); aspect-ratio: 1; border-radius: 3px; overflow: hidden; }
  .save { position: absolute; top: 18px; right: 18px; }
  .stack { max-width: 500px; }
  h1 { font-size: clamp(2.5rem, 4vw, 4.5rem); }
  .price { display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px 16px; font-size: 1.36rem; font-weight: 500; }
  .description { line-height: 1.75; white-space: pre-line; }
  .stack > p { margin: 0; }
  .stock { color: var(--pine); font-weight: 550; font-size: .9rem; }
  .stock::before { content: ''; display: inline-block; margin-right: 9px; height: .6em; width: .6em; border-radius: 50%; background: #556c47; }
  label { width: 6.5rem; }
  input { text-align: center; min-height: 52px; }
  .perks { display: grid; gap: 12px; padding-top: 24px; margin-top: 12px; border-top: 1px solid var(--line); font-size: .9rem; }
  .perks :global(svg) { width: 19px; }
  .perks a { justify-self: start; }
  @media (max-width: 800px) {
    article { grid-template-columns: 1fr; gap: 30px; max-width: 560px; margin-inline: auto; }
    .stack { max-width: none; gap: 16px; }
  }
</style>

<script lang="ts">
  import { shoppingForm } from '#lib/shopping.ts';
  import Plus from '@lucide/svelte/icons/plus';
  import { money, perfumeDetails, productUrl, type Product } from './catalog.ts';
  import Save from './Save.svelte';
  import ProductImage from './ProductImage.svelte';
  let { product, saved, currency }: { product: Product; saved: string[]; currency: string } = $props();
  const stockId = $props.id();
  let bottle = $derived(perfumeDetails(product));
</script>

<article>
  <div class="image">
    <ProductImage image={product.image} />
    {#if !product.quantity}<span id={stockId}>Sold out</span>{/if}
  </div>
  <div class="save"><Save id={product.id} name={product.name} saved={saved.includes(product.id)} /></div>
  <h3><a href={productUrl(product.id)} aria-describedby={product.quantity ? undefined : stockId}>{product.name}</a></h3>
  {#if bottle?.notes}<p class="notes">{bottle.notes.replaceAll(' · ', '\u00a0· ')}</p>{/if}
  <div class="row">
    <p>{money(product.price, currency)}{#if bottle}{' '}<span>/ {bottle.ml} ml</span>{/if}</p>
    {#if product.quantity}
      <form method="POST" action="?/changeBag" {@attach shoppingForm}>
        <input type="hidden" name="id" value={product.id} />
        <button class="icon" name="intent" value="add" aria-label={'Add ' + product.name + ' to bag'}><Plus /></button>
      </form>
    {/if}
  </div>
</article>

<style>
  article { position: relative; display: flex; flex-direction: column; }
  .image { border-radius: 3px; position: relative; background: var(--sand); overflow: hidden; aspect-ratio: 1; }
  .image :global(img) { transition: transform .5s ease; }
  @media (hover: hover) and (prefers-reduced-motion: no-preference) {
    article:has(a:hover) .image :global(img) { transform: scale(1.05); }
  }
  .save { position: absolute; top: 12px; right: 12px; z-index: 1; }
  .image span { position: absolute; bottom: 14px; left: 14px; padding: 4px 9px; background: var(--paper); font-size: .85rem; }
  .row { margin-top: auto; padding-top: 6px; min-height: 44px; }
  h3 { margin-top: 16px; font: 600 clamp(1rem, 1.2vw, 1.17rem)/1.32 'DM Sans', sans-serif; letter-spacing: -.02em; }
  h3 a::after { content: ''; position: absolute; inset: 0; }
  h3 a:hover { text-decoration: underline; text-underline-offset: 3px; }
  p { font-weight: 550; }
  .notes, .row span { color: var(--muted); font-weight: 400; font-size: .9rem; }
  .notes { margin: 4px 0; text-wrap: pretty; }
  .row span { white-space: nowrap; }
  button { position: relative; border: 1px solid var(--line); width: 38px; height: 38px; }
  button :global(svg) { width: 18px; height: 18px; }
  @media (max-width: 600px) {
    .row { gap: 4px; }
    .save { top: 5px; right: 5px; }
    .save :global(button) { width: 36px; height: 36px; }
    button { width: 34px; height: 34px; }
    h3 { margin-top: 12px; font-size: .96rem; text-wrap: pretty; }
    .notes, .row span { font-size: .83rem; }
    p { font-size: .9rem; }
  }
</style>

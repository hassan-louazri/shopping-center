<script lang="ts">
  import { enhance } from '$app/forms';
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import Minus from '@lucide/svelte/icons/minus';
  import Plus from '@lucide/svelte/icons/plus';
  import ProductImage from '#lib/ProductImage.svelte';
  import { money, productUrl } from '#lib/catalog.ts';
  import { canOrder, MAX_QUANTITY, subtotal } from '#lib/bag.ts';
  import type { PageProps } from './$types';

  let { data, form }: PageProps = $props();
</script>

<svelte:head><title>Shopping bag | Orma</title></svelte:head>
<div class="wrap section">
  <div class="section-head"><h1>Shopping bag</h1><a class="link" href="/shop">Continue shopping</a></div>
  {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
  {#if data.lines.length}
    <div class="split">
      <div>
        {#each data.lines as { product, id, quantity } (id)}
          {const name = $derived(product?.name ?? 'Unavailable piece')}
          <article>
            <div class="photo"><ProductImage image={product?.image ?? null} /></div>
            <div>
              <div class="row">
                <h2>{#if product}<a href={productUrl(id)}>{name}</a>{:else}{name}{/if}</h2>
                {#if product}<p>{money(product.price * quantity, data.shop.currency)}</p>{/if}
              </div>
              {#if !product || !product.quantity}
                <p class="error">No longer available. Remove to continue.</p>
              {:else if quantity > product.quantity}
                <p class="error">Only {product.quantity} available. Reduce the quantity.</p>
              {:else}
                <p class="muted">{money(product.price, data.shop.currency)} each</p>
              {/if}
              <form method="POST" action="?/changeBag" {@attach enhance()} class="inline">
                <input type="hidden" name="id" value={id} />
                {#if product?.quantity}
                  <div class="stepper inline">
                    <button class="icon" name="quantity" value={Math.min(quantity - 1, product.quantity)}
                      disabled={quantity < 2} aria-label={'Decrease ' + name}><Minus /></button>
                    <output aria-label={'Quantity of ' + name}>{quantity}</output>
                    <button class="icon" name="quantity" value={quantity + 1}
                      disabled={quantity >= Math.min(product.quantity, MAX_QUANTITY)} aria-label={'Increase ' + name}><Plus /></button>
                  </div>
                {/if}
                <button class="underline" name="quantity" value="0" aria-label={'Remove ' + name}>Remove</button>
              </form>
            </div>
          </article>
        {/each}
      </div>
      <aside class="panel stack">
        <h2>Order summary</h2>
        <div class="row"><span>Subtotal</span><strong>{money(subtotal(data.lines), data.shop.currency)}</strong></div>
        <p class="muted">
          {data.shop.shipping ? 'Delivery adds ' + money(data.shop.shipping, data.shop.currency) + '. Pickup is free.' : 'Free delivery or studio pickup.'}
          Pay when you receive your items.
        </p>
        {#if canOrder(data.lines)}
          <a class="button" href="/checkout">Checkout <ArrowRight /></a>
        {:else}
          <button class="button" disabled>Checkout</button>
          <p class="error" role="status">Update unavailable items to continue.</p>
        {/if}
      </aside>
    </div>
  {:else}
    <div class="empty">
      <h2>Your bag is empty</h2>
      <p>Add a piece you love to get started.</p>
      <a class="button" href="/shop">Shop the collection</a>
    </div>
  {/if}
</div>

<style>
  article { display: grid; grid-template-columns: clamp(104px, 11vw, 176px) minmax(0, 1fr); align-items: center;
    gap: 24px; border-top: 1px solid var(--line); padding-block: 25px; }
  article:last-of-type { border-bottom: 1px solid var(--line); }
  .photo { aspect-ratio: 1; border-radius: 3px; overflow: hidden; }
  article h2 { font: 550 clamp(1.08rem, 1.4vw, 1.36rem)/1.25 'DM Sans', sans-serif; letter-spacing: -.03em; }
  article .row { align-items: flex-start; font-weight: 600; }
  article p:not(.row p) { margin-top: 4px; font-size: .9rem; }
  form { margin-top: 18px; flex-wrap: wrap; gap: 20px; }
  .stepper { border: 1px solid #b3b2a9; border-radius: 3px; gap: 5px; }
  .icon { width: 38px; height: 38px; border-radius: 0; }
  .icon :global(svg) { width: 16px; }
  .underline { font-size: .88rem; }
  aside h2 { font-size: 2rem; }
  .alert { margin-bottom: 24px; }
  @media (max-width: 550px) {
    article { gap: 14px; grid-template-columns: 25% minmax(0, 1fr); align-items: start; }
    form { gap: 13px; }
    .row { flex-wrap: wrap; }
  }
</style>

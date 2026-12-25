<script lang="ts">
  import Store from '@lucide/svelte/icons/store';
  import Truck from '@lucide/svelte/icons/truck';
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import ContactFields from '#lib/ContactFields.svelte';
  import ProductImage from '#lib/ProductImage.svelte';
  import { money } from '#lib/catalog.ts';
  import { subtotal } from '#lib/bag.ts';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
  let pickup = $derived(data.offer.method === 'PICKUP');
  let currency = $derived(data.shop.currency);
  let total = $derived(subtotal(data.lines) + data.offer.shippingCost);
  let busy = $state(false);
</script>

<svelte:head><title>Checkout | Perfumera</title></svelte:head>
<div class="wrap section">
  <div class="section-head">
    <h1>Checkout</h1>
    <a class="link" href="/bag">Edit bag</a>
  </div>
  {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
  <form method="POST" class="split" onsubmit={() => busy = true}>
    <input type="hidden" name="requestId" value={data.requestId} />
    <input type="hidden" name="account" value={data.user.id} />
    <input type="hidden" name="offer" value={JSON.stringify(data.offer)} />
    <div class="stack">
      <h2>How will you receive your order?</h2>
      <nav class="pair" aria-label="Delivery method">
        <a href="/checkout" data-sveltekit-reset="false" aria-current={!pickup ? 'page' : undefined}>
          <Truck /> Home delivery
          <small>{data.shop.shipping ? money(data.shop.shipping, currency) : 'Free'}</small>
        </a>
        <a href="/checkout?method=PICKUP" data-sveltekit-reset="false" aria-current={pickup ? 'page' : undefined}>
          <Store /> Studio pickup <small>Free</small>
        </a>
      </nav>
      <noscript>Changing methods reloads your contact details. Check the address before placing your order.</noscript>
      {#if pickup}
        <p>{data.shop.pickup}. We’ll call to arrange collection.</p>
      {:else}
        <p>We’ll call to arrange delivery to this address.</p>
        {#if data.outsideArea}
          <p class="alert" role="status">Your saved address is outside our delivery area. Enter another address or choose pickup.</p>
        {/if}
      {/if}
      <h2>Contact details</h2>
      {#key data.user.id + ':' + data.requestId}
        <ContactFields countries={data.countries} contact={form?.contact ?? data.user} delivery={!pickup} required />
      {/key}
      <p class="muted">Changes here apply to this order only.</p>
    </div>
    <aside class="panel stack">
      <h2>Your order</h2>
      {#each data.lines as line (line.id)}
        {#if line.product}
          <div class="item">
            <div class="photo"><ProductImage image={line.product.image} /></div>
            <span>{line.product.name}<br /><span class="muted">Qty {line.quantity}</span></span>
            <span>{money(line.product.price * line.quantity, currency)}</span>
          </div>
        {/if}
      {/each}
      <div class="row"><span>Subtotal</span><span>{money(subtotal(data.lines), currency)}</span></div>
      <div class="row"><span>{pickup ? 'Pickup' : 'Delivery'}</span><span>{data.offer.shippingCost ? money(data.offer.shippingCost, currency) : 'Free'}</span></div>
      <div class="row total"><span>Total</span><span>{money(total, currency)}</span></div>
      <p>Pay in cash {pickup ? 'at pickup' : 'on delivery'}. No payment is taken online.</p>
      <button class="button" disabled={busy}>{busy ? 'Placing order…' : 'Place order'} <ArrowRight /></button>
    </aside>
  </form>
</div>

<style>
  .split { grid-template-columns: minmax(0, 1.1fr) minmax(360px, .9fr); }
  h2 { font-size: clamp(1.7rem, 2.6vw, 2.4rem); }
  p + h2 { margin-top: 12px; }
  .alert { margin-bottom: 28px; }
  nav a { display: grid; grid-template-columns: auto 1fr; align-items: center; column-gap: 14px; padding: 18px;
    border: 1px solid #aaa99d; border-radius: 4px; font-weight: 600; }
  nav :global(svg) { grid-row: 1 / 3; }
  nav small { color: var(--muted); font-weight: 450; }
  nav a[aria-current], nav a:hover { background: #f2e8d6; border-color: var(--pine); }
  nav a[aria-current] { box-shadow: inset 0 0 0 1px var(--pine); }
  .item { display: grid; grid-template-columns: 66px 1fr auto; gap: 16px; align-items: center; font-size: .95rem; }
  .item span { overflow-wrap: anywhere; }
  .photo { aspect-ratio: 1; mix-blend-mode: multiply; }
  @media (max-width: 940px) { .split { grid-template-columns: minmax(0, 1fr); } }
  @media (max-width: 500px) {
    nav a { padding: 12px 15px; }
    .item { grid-template-columns: 52px minmax(0, 1fr) auto; gap: 10px; }
  }
</style>

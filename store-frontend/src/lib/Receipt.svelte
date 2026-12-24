<script lang="ts">
  import { handoff, orderDate, reference, statusLabels, type Order } from './orders.ts';
  import { money } from './catalog.ts';
  import ProductImage from './ProductImage.svelte';
  let { order, currency, admin = false }: { order: Order; currency: string; admin?: boolean } = $props();
  let unit = $derived(order.currency || currency);
</script>

<div class="section-head">
  <h1>Order {reference(order)}</h1>
  <p class="muted">{orderDate(order.createdAt)}</p>
</div>
<div class="split">
  <section class="stack">
    <h2>Order details</h2>
    {#if order.lines}
      {#each order.lines as line}
        <div class="line">
          <div class="thumb"><ProductImage image={line.image} /></div>
          <div>
            <p>{line.name}</p>
            <p class="muted">{line.quantity} × {money(line.price, unit)}</p>
          </div>
          <strong>{money(line.quantity * line.price, unit)}</strong>
        </div>
      {/each}
    {:else}
      <p class="muted">This earlier order has no product snapshots.</p>
      {#each Object.entries(order.products || {}) as [id, quantity]}
        <p>Item {id} × {quantity}</p>
      {/each}
    {/if}
    {#if order.total != null && order.subtotal != null && order.shippingCost != null}
      <div class="row"><span>Subtotal</span><span>{money(order.subtotal, unit)}</span></div>
      <div class="row"><span>{order.method === 'PICKUP' ? 'Pickup' : 'Delivery'}</span>
        <span>{order.shippingCost ? money(order.shippingCost, unit) : 'Free'}</span></div>
      <div class="row total"><span>Order total</span><span>{money(order.total, unit)}</span></div>
    {/if}
  </section>
  <aside class="panel stack">
    <h2>{order.status ? statusLabels[order.status] : 'Archived'}</h2>
    {#if order.payment === 'DUE' && order.total != null}
      <p class="cash">{money(order.total, unit)} due in cash {order.method === 'PICKUP' ? 'at pickup' : 'on delivery'}.</p>
    {:else if order.payment === 'PAID'}
      <p class="cash">Paid in cash</p>
    {:else if order.payment === 'VOID'}
      <p>No payment due.</p>
    {/if}
    {#if order.contact}
      <div>
        <h3>{handoff(order.method)}</h3>
        <p>{order.contact.name}</p>
        <p>{order.contact.phone}</p>
        {#if order.method === 'PICKUP'}
          <p>{order.pickup}</p>
        {:else}
          <p class="address">{order.contact.address}, {order.contact.country}</p>
        {/if}
      </div>
    {/if}
    {#if !admin && order.payment === 'DUE'}
      <p class="muted">{order.status === 'READY'
        ? 'Your order is ready. Confirm the handoff time with the shop.'
        : 'The shop will call to arrange the handoff.'}</p>
    {/if}
    <p class="muted reference">Receipt ID {order.id}</p>
  </aside>
</div>

<style>
  h1 { font-size: clamp(2rem, 4vw, 4.2rem); }
  h2 { font-size: 2rem; }
  h3 { font: 600 1rem 'DM Sans', sans-serif; margin-bottom: 14px; letter-spacing: 0; }
  .line { display: grid; grid-template-columns: 74px minmax(0, 1fr) auto; gap: 16px; align-items: center; border-bottom: 1px solid var(--line); padding-bottom: 18px; }
  .thumb { aspect-ratio: 1; }
  p + p { margin-top: 6px; }
  .cash { font-weight: 600; color: var(--pine); }
  .address { white-space: pre-line; }
  aside > div { padding-block: 18px; border-block: 1px solid #cbc9bc; }
  .reference { font-size: .82rem; }
  @media (max-width: 450px) {
    .line { grid-template-columns: 54px minmax(0, 1fr) auto; gap: 12px; font-size: .92rem; }
  }
</style>

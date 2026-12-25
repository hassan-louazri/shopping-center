<script lang="ts">
  import Receipt from '#lib/Receipt.svelte';
  import { money } from '#lib/catalog.ts';
  import { reference } from '#lib/orders.ts';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
  let order = $derived(data.order);
</script>

<svelte:head><title>{reference(order)} | Perfumera shop desk</title></svelte:head>
<nav class="breadcrumb" aria-label="Breadcrumb"><a href="/admin">Orders</a> / <span>Fulfillment</span></nav>
{#if form?.message}<p role="alert" class="alert">{form.message}</p>{/if}
<Receipt {order} currency={data.shop.currency} admin />
<div class="actions stack">
  {#if order.status && ['PLACED', 'PREPARING', 'READY'].includes(order.status)}
    <form method="POST" class="stack">
      <input type="hidden" name="account" value={data.operatorId} />
      <input type="hidden" name="version" value={order.version} />
      {#if !order.method}
        <p class="muted">This earlier order has no handoff details. Review it directly with the customer before cancelling.</p>
      {:else if order.status === 'PLACED'}
        <button class="button" name="status" value="PREPARING">Start preparing</button>
      {:else if order.status === 'PREPARING'}
        <button class="button" name="status" value="READY">Mark ready</button>
      {:else if order.status === 'READY' && order.total != null}
        <label class="inline">
          <input type="checkbox" name="cash" value="yes" required />
          I received {money(order.total, order.currency || data.shop.currency)} in cash and handed over all items.
        </label>
        <button class="button" name="status" value="COMPLETED">Record payment and complete</button>
      {/if}
    </form>
    <details>
      <summary class="underline">Cancel order</summary>
      <form method="POST" class="stack">
        <input type="hidden" name="account" value={data.operatorId} />
        <p>Release all reserved stock and void the cash payment. This cannot be undone.</p>
        <input type="hidden" name="version" value={order.version} />
        <input type="hidden" name="status" value="CANCELLED" />
        <button class="button outline" name="confirm" value="yes">Confirm cancellation</button>
      </form>
    </details>
  {/if}
  <a class="link" href="/admin">Back to open orders</a>
</div>

<style>
  .alert { margin-bottom: 24px; }
  .actions { margin-top: 32px; justify-items: start; }
  form { justify-items: start; }
  details form { margin-top: 16px; }
  summary { color: var(--rust); cursor: pointer; }
</style>

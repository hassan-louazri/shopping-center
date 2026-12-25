<script lang="ts">
  import Receipt from '#lib/Receipt.svelte';
  import { reference } from '#lib/orders.ts';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
</script>

<svelte:head><title>Order {reference(data.order)} | Perfumera</title></svelte:head>
<div class="wrap section">
  <nav class="breadcrumb" aria-label="Breadcrumb"><a href="/account">My account</a> / <span>Order receipt</span></nav>
  {#if data.placed && data.order.status === 'PLACED'}
    <p class="alert success" role="status">Order received. Thank you, {data.order.contact?.name}.</p>
  {/if}
  {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
  <Receipt order={data.order} currency={data.shop.currency} />
  <div class="actions stack">
    <a class="link" href="/account">View all orders</a>
    {#if data.order.status === 'PLACED'}
      <details>
        <summary class="underline">Cancel order</summary>
        <form class="stack" method="POST" action="?/cancel">
          <input type="hidden" name="account" value={data.order.user} />
          <p>This will cancel your whole order and release all reserved bottles.</p>
          <button class="button outline" name="confirm" value="yes">Confirm cancellation</button>
        </form>
      </details>
    {/if}
  </div>
</div>

<style>
  .alert { margin-bottom: 26px; }
  .actions { margin-top: 36px; justify-items: start; }
  summary { cursor: pointer; font-size: .95rem; color: var(--rust); }
  form { margin-top: 24px; justify-items: start; }
</style>

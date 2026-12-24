<script lang="ts">
  import ChevronRight from '@lucide/svelte/icons/chevron-right';
  import { orderDate, reference, handoff, statusLabels, type Order } from './orders.ts';
  import { money } from './catalog.ts';
  import ProductImage from './ProductImage.svelte';
  let { orders, currency, page, total, admin = false, filter = '' }: {
    orders: Order[]; currency: string; page: number; total: number; admin?: boolean; filter?: string;
  } = $props();
  let url = $derived(admin ? '/admin' : '/account');
  let query = $derived(url + '?' + (filter ? 'status=' + filter + '&' : '') + 'page=');
</script>

<div>
  {#each orders as order (order.id)}
    <a class="order" href={(admin ? '/admin' : '') + '/orders/' + order.id}>
      <div class="thumb"><ProductImage image={order.lines?.[0]?.image ?? null} /></div>
      <div>
        <strong>{reference(order)}</strong>
        <p class="muted">{orderDate(order.createdAt)} · {handoff(order.method)}</p>
        {#if admin}<p>{order.contact?.name ?? 'Previous customer'}</p>{/if}
      </div>
      <div>
        <span>{order.status ? statusLabels[order.status] : 'Archived'}</span>
        {#if order.total != null}<p class="muted">{money(order.total, order.currency ?? currency)}</p>{/if}
      </div>
      <ChevronRight />
    </a>
  {:else}
    <p>No orders to display.</p>
  {/each}
  {#if total > 20 || page}
    <nav class="pages" aria-label="Order history pages">
      {#if page}<a class="underline" href={query + (page - 1)}>Previous</a>{/if}
      <span>Page {page + 1}</span>
      {#if total > (page + 1)*20}<a class="underline" href={query + (page + 1)}>Next</a>{/if}
    </nav>
  {/if}
</div>

<style>
  .order { display: grid; grid-template-columns: 72px minmax(0, 1fr) auto 24px; align-items: center;
    gap: 20px; padding: 18px 0; border-top: 1px solid var(--line); }
  .order:hover strong { text-decoration: underline; text-underline-offset: 3px; }
  .thumb { aspect-ratio: 1; }
  .order div:nth-child(3) { text-align: right; }
  .order p { margin-top: 3px; }
  @media (max-width: 650px) {
    .order { grid-template-columns: minmax(0, 1fr) auto 20px; gap: 12px; font-size: .93rem; }
    .thumb { display: none; }
  }
</style>

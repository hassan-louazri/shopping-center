<script lang="ts">
  import RefreshCw from '@lucide/svelte/icons/refresh-cw';
  import { page } from '$app/state';
  import { statusLabels } from '#lib/orders.ts';
  import OrderList from '#lib/OrderList.svelte';
  import type { PageProps } from './$types';
  let { data }: PageProps = $props();
</script>

<svelte:head><title>Orders | Perfumera shop desk</title></svelte:head>
<div class="section-head">
  <h1>Orders</h1>
  <a href={page.url.pathname + page.url.search} class="link" data-sveltekit-reload><RefreshCw /> Refresh</a>
</div>
<nav aria-label="Filter orders">
  {#each Object.entries({ OPEN: 'All open', ...statusLabels }) as [key, label]}
    <a href={'/admin?status=' + key} aria-current={key === data.filter ? 'page' : undefined}>{label}</a>
  {/each}
</nav>
<p class="muted">{data.total} {data.total === 1 ? 'order' : 'orders'} · {data.filter === 'OPEN' ? 'Oldest first' : 'Newest first'}</p>
<OrderList admin orders={data.orders} page={data.page} total={data.total} filter={data.filter} currency={data.shop.currency} />

<style>
  nav { display: flex; flex-wrap: wrap; gap: 8px; }
  nav a { border: 1px solid var(--line); border-radius: 30px; padding: 8px 17px; font-size: .9rem; }
  nav a:hover { border-color: var(--pine); }
  nav a[aria-current] { background: var(--pine); color: white; }
  .muted { margin-block: 24px 12px; }
</style>

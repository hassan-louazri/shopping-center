<script lang="ts">
  import { money } from '#lib/catalog.ts';
  import Plus from '@lucide/svelte/icons/plus';
  import ChevronRight from '@lucide/svelte/icons/chevron-right';
  import ProductImage from '#lib/ProductImage.svelte';
  import type { PageProps } from './$types';
  let { data }: PageProps = $props();
  let query = $derived('?' + new URLSearchParams({ q: data.q, category: data.category }) + '&page=');
</script>

<svelte:head><title>Products | Perfumera shop desk</title></svelte:head>
<div class="section-head">
  <h1>Products</h1>
  <a class="button small" href="/admin/products/new"><Plus /> Add product</a>
</div>
{#if data.deleted}<p class="alert success" role="status">Product removed.</p>{/if}
{#key query}
  <form action="/admin/products">
    <input type="search" aria-label="Search inventory" name="q" placeholder="Search inventory" defaultValue={data.q} maxlength="100" />
    <select aria-label="Category" name="category" defaultValue={data.category}>
      <option value="">All categories</option>
      {#each data.shop.categories as category}<option value={category}>{category}</option>{/each}
    </select>
    <button class="button small">Search</button>
  </form>
{/key}
<div class="row">
  <p class="muted">{data.total} {data.total === 1 ? 'result' : 'results'}</p>
  {#if data.q || data.category || data.page}<a class="underline" href="/admin/products">Clear filters</a>{/if}
</div>
{#each data.products as product (product.id)}
  <a class="item" href={'/admin/products/' + product.id}>
    <div class="photo"><ProductImage image={product.image} /></div>
    <div>
      <strong>{product.name}</strong>
      <p class="muted">{product.category || 'Uncategorized'} {product.featured ? '· Featured' : ''}</p>
    </div>
    <span>{money(product.price, data.shop.currency)}</span>
    <span class={product.quantity === 0 ? 'error' : ''}>{product.quantity ? product.quantity + ' in stock' : 'Sold out'}</span>
    <ChevronRight />
  </a>
{:else}
  <div class="empty"><p>No matching products.</p></div>
{/each}
{#if data.page || data.total > data.size}
  <nav class="pages" aria-label="Product pages">
    {#if data.page}<a href={query + (data.page - 1)} class="underline">Previous</a>{/if}
    Page {data.page + 1}
    {#if data.total > data.size * (data.page + 1)}<a class="underline" href={query + (data.page + 1)}>Next</a>{/if}
  </nav>
{/if}

<style>
  form { display: grid; grid-template-columns: minmax(0, 2fr) minmax(0, 1fr) auto; gap: 16px; }
  .alert { margin-bottom: 28px; }
  .row { margin-block: 24px 12px; font-size: .9rem; }
  .item { display: grid; grid-template-columns: 70px minmax(0, 1fr) minmax(8rem, auto) 9rem 22px;
    align-items: center; gap: 20px; border-top: 1px solid var(--line); padding: 15px 0; overflow-wrap: anywhere; }
  .photo { aspect-ratio: 1; }
  .item:hover strong { text-decoration: underline; text-underline-offset: 4px; }
  @media (max-width: 710px) {
    form { grid-template-columns: 1fr auto; gap: 12px; }
    form input { grid-column: 1 / -1; }
    .item { grid-template-columns: 54px 1fr 20px; gap: 2px 14px; font-size: .92rem; }
    .photo, .item :global(> svg) { grid-row: 1 / 4; }
    .item :global(> svg) { grid-column: 3; }
    .item span { grid-column: 2; }
  }
</style>

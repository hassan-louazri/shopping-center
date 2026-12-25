<script lang="ts">
  import Search from '@lucide/svelte/icons/search';
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import ArrowLeft from '@lucide/svelte/icons/arrow-left';
  import { shopUrl, sortOptions } from '#lib/catalog.ts';
  import Card from '#lib/Card.svelte';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
  let c = $derived(data.criteria);
  let title = $derived(c.q ? 'Search results' : c.category || 'Shop all');
  let pages = $derived(Math.ceil(data.total / data.size));
</script>

<svelte:head><title>{title} | Perfumera</title></svelte:head>
<div class="wrap section">
  <div class="section-head">
    <h1>{title}</h1>
    <p class="muted" aria-live="polite">{data.total} {data.total === 1 ? 'perfume' : 'perfumes'}</p>
  </div>
  {#key shopUrl(c)}
    <form action="/shop">
      <label class="search">
        <span class="sr-only">Search products</span>
        <Search />
        <input type="search" name="q" defaultValue={c.q} maxlength="100" placeholder="Search by perfume or note" />
      </label>
      <label>
        <span class="sr-only">Category</span>
        <select name="category" defaultValue={c.category}>
          <option value="">All scent families</option>
          {#each data.shop.categories as category}<option value={category}>{category}</option>{/each}
        </select>
      </label>
      <label>
        <span class="sr-only">Sort by</span>
        <select name="sort" defaultValue={c.sort}>
          {#each Object.entries(sortOptions) as [key, label]}<option value={key}>{label}</option>{/each}
        </select>
      </label>
      <label class="inline"><input type="checkbox" name="available" value="true" defaultChecked={c.available} /> In stock</label>
      <button class="button small">Apply</button>
    </form>
  {/key}
  {#if c.q || c.category || c.available || c.page || c.sort !== 'featured'}
    <div class="row filters">
      <p>{c.q ? 'Results for “' + c.q + '”' : ''}</p>
      <a class="underline" href="/shop">Clear filters</a>
    </div>
  {/if}
  {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
  {#if data.products.length}
    <div class="grid">
      {#each data.products as product (product.id)}
        <Card {product} saved={data.saved} currency={data.shop.currency}/>
      {/each}
    </div>
    {#if pages > 1}
      <nav class="pages" aria-label="Shop results">
        {#if c.page > 0}<a class="icon" aria-label="Previous page" href={shopUrl({ ...c, page: c.page - 1 })}><ArrowLeft /></a>{/if}
        <span>Page {c.page + 1} of {pages}</span>
        {#if c.page + 1 < pages}<a class="icon" aria-label="Next page" href={shopUrl({ ...c, page: c.page + 1 })}><ArrowRight /></a>{/if}
      </nav>
    {/if}
  {:else}
    <div class="empty">
      <h2>No matching perfumes</h2>
      <p>Try a shorter search or browse the collection.</p>
      <a class="button" href="/shop">Shop all</a>
    </div>
  {/if}
</div>

<style>
  form { display: grid; grid-template-columns: minmax(200px, 2fr) repeat(2, minmax(145px, 1fr)) auto auto; gap: 16px;
    padding: 22px 0; margin-bottom: 32px; border-block: 1px solid var(--line); }
  label { min-width: 0; }
  .search { position: relative; }
  .search :global(svg) { position: absolute; left: 14px; top: 14px; width: 20px; height: 20px; }
  .search input { padding-left: 44px; }
  select { text-overflow: ellipsis; }
  .filters { margin: -8px 0 26px; font-size: .9rem; }
  .filters a { white-space: nowrap; }
  .inline { justify-content: center; }
  @media (max-width: 900px) {
    form { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
    .search { grid-column: 1 / -1; }
    .inline { justify-content: start; }
  }
  @media (max-width: 440px) {
    label:has(select) { grid-column: 1 / -1; }
  }
</style>

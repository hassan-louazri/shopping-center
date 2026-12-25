<script lang="ts">
  import ArrowUpRight from '@lucide/svelte/icons/arrow-up-right';
  import ProductImage from '#lib/ProductImage.svelte';
  import { productUrl } from '#lib/catalog.ts';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
  let item = $derived(data.product);
  let values = $derived(form?.values ?? item);
  let description = $derived(values?.description ?? '');
  let version = $derived(form?.version ?? item?.version ?? 'legacy');
  let title = $derived(item ? 'Edit product' : 'New product');
  let conflict = $derived(!!(item && form && 'conflict' in form && form.conflict));
</script>

<svelte:head><title>{title} | Perfumera shop desk</title></svelte:head>
<nav class="breadcrumb" aria-label="Breadcrumb"><a href="/admin/products">Products</a> / <span>{title}</span></nav>
<div class="section-head">
  <h1>{title}</h1>
  {#if item}<a class="link" href={productUrl(item.id)}>View in shop <ArrowUpRight /></a>{/if}
</div>
{#if form?.message}
  <p class="alert" role="alert">{form.message}
    {#if conflict}<a class="underline" href={'/admin/products/' + item?.id} data-sveltekit-reload>Reload current values</a>{/if}
  </p>
{:else if item && data.saved}
  <p class="alert success" role="status">Product saved.</p>
{/if}
<div class="split">
  {#key item?.id}
    <form method="POST" action="?/save" class="stack">
      <input type="hidden" name="account" value={data.operatorId} />
      <input type="hidden" name="version" value={version} />
      <label>Product name<input name="name" defaultValue={values?.name || ''} required maxlength="120" /></label>
      <label>Category
        <input name="category" defaultValue={values?.category || ''} required maxlength="50" list="categories" />
        <datalist id="categories">
          {#each data.shop.categories as category}<option value={category}></option>{/each}
        </datalist>
        <span class="muted">Use a scent family such as Floral or Woody, or type a new one.</span>
      </label>
      <div class="pair">
        <label>Price ({data.shop.currency})<input type="number" step="0.01" min="0.01" max="9999999.99" name="price" required defaultValue={values?.price ?? ''} /></label>
        <label>Available stock<input type="number" step="1" min="0" max="2147483647" name="quantity" required defaultValue={values?.quantity ?? 0} /></label>
      </div>
      <label>Description<textarea rows="5" maxlength="2000" name="description" placeholder="Eau de parfum · 50 ml&#10;Rose · Pink pepper · Musk" bind:value={description}></textarea>
        <span class="muted">For a price per 100 ml, start with a line like “Eau de parfum · 50 ml”. Separate notes on the next line with “ · ”.</span></label>
      <label>Image URL
        <input name="image" maxlength="1500" defaultValue={values?.image ?? ''} placeholder="/images/product.webp" />
        <span class="muted">Use a trusted HTTPS address or a local shop image. Leave blank for an illustration.</span>
      </label>
      <label class="inline"><input type="checkbox" name="featured" defaultChecked={values?.featured ?? false} /> Feature in the collection</label>
      <button class="button" disabled={conflict}>{item ? 'Save changes' : 'Create product'}</button>
    </form>
  {/key}
  <aside class="stack">
    {#if item}
      <div class="preview"><ProductImage image={item.image} alt={item.name} /></div>
      <p class="muted">Product ID {item.id}</p>
      <details>
        <summary class="error underline">Remove product</summary>
        <form method="POST" action="?/remove" class="stack">
          <input type="hidden" name="account" value={data.operatorId} />
          <p>Remove {item.name} from the catalog permanently. To keep it listed as sold out, set stock to zero instead.</p>
          <input type="hidden" name="version" value={version} />
          <button class="button outline" name="confirm" value="yes" disabled={conflict}>Confirm removal</button>
        </form>
      </details>
    {:else}
      <div class="panel stack">
        <h2>Before publishing</h2>
        <p>Only include units available to sell. Existing orders already reserve their bottles.</p>
        <p>The first four products in featured order appear on the homepage. Newly created products are visible immediately.</p>
      </div>
    {/if}
  </aside>
</div>

<style>
  .alert { margin-bottom: 24px; }
  .alert a { display: inline-block; }
  .preview { aspect-ratio: 1; max-width: 460px; }
  h2 { font-size: 1.95rem; }
  p + p { margin-top: 0; }
  summary { cursor: pointer; }
  details form { margin-top: 16px; }
</style>

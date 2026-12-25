<script lang="ts">
  import Card from '#lib/Card.svelte';
  import Save from '#lib/Save.svelte';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
</script>

<svelte:head><title>Saved perfumes | Perfumera</title></svelte:head>
<div class="wrap section">
  <div class="section-head"><h1>Saved perfumes</h1><a class="link" href="/shop">Continue shopping</a></div>
  {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
  {#if data.lines.length}
    <div class="grid">
      {#each data.lines as line (line.id)}
        {#if line.product}
          <Card product={line.product} saved={data.saved} currency={data.shop.currency}/>
        {:else}
          <div class="row"><p>No longer available</p><Save id={line.id} name="unavailable item" saved /></div>
        {/if}
      {/each}
    </div>
  {:else}
    <div class="empty">
      <h2>Find something you love</h2>
      <p>Use the heart on a perfume to save it on this device.</p>
      <a class="button" href="/shop">Explore the collection</a>
    </div>
  {/if}
</div>

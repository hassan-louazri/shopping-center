<script lang="ts">
  import { money } from '#lib/catalog.ts';
  import type { PageProps } from './$types';
  let { data }: PageProps = $props();
</script>

<svelte:head><title>Delivery &amp; pickup | Perfumera</title></svelte:head>
<article class="narrow section prose">
  <h1>Delivery &amp; pickup</h1>
  <h2>Pay at handoff</h2>
  <p>Bring the exact amount in cash. You’ll see the total before you place your order and on the receipt in your account.</p>
  <h2>Home delivery</h2>
  <p>{data.shop.shipping ? 'Delivery costs ' + money(data.shop.shipping, data.shop.currency) + ' per order.' : 'Delivery is free.'}
    Enter your full address and a phone number at checkout. The shop will contact you to agree on a delivery time.</p>
  <details>
    <summary>Where we deliver</summary>
    <p>{data.countries.join(', ')}</p>
  </details>
  <h2>Studio pickup</h2>
  <p>{data.shop.pickup}. There is no collection charge. Wait for your order to be marked ready and agree on a time with the shop before coming in.</p>
  <h2>Changed your mind?</h2>
  <p>You can cancel an order in <a href="/account" class="underline">your account</a> until the shop starts preparing it. After that, speak with the shop when arranging handoff.</p>
</article>

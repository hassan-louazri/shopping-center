<script lang="ts">
  import LogOut from '@lucide/svelte/icons/log-out';
  import ContactFields from '#lib/ContactFields.svelte';
  import OrderList from '#lib/OrderList.svelte';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
</script>

<svelte:head><title>My account | Perfumera</title></svelte:head>
<div class="wrap section">
  <div class="section-head">
    <h1>My account</h1>
    <form method="POST" action="?/logout"><button class="link">Sign out <LogOut /></button></form>
  </div>
  <div class="split">
    <section class="stack">
      <div class="stack">
        <h2>My orders</h2>
        <p class="muted">{data.user.name} · {data.user.mail}</p>
        {#if data.user.role === 'ADMIN'}<a class="button" href="/admin">Manage shop</a>{/if}
      </div>
      {#if data.total}
        <OrderList orders={data.orders} currency={data.shop.currency} page={data.page} total={data.total}/>
      {:else}
        <p>You haven’t placed an order yet.</p>
        <a class="link" href="/shop">Browse the collection</a>
      {/if}
    </section>
    <section class="panel stack">
      <h2>Contact details</h2>
      <p class="muted">You can leave both address fields blank for pickup.</p>
      {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
      {#if form?.saved}<p role="status" class="alert success">Contact details saved.</p>{/if}
      <form class="stack" method="POST" action="?/contact">
        <input type="hidden" name="account" value={data.user.id} />
        <ContactFields countries={data.countries} contact={form?.contact ?? data.user} />
        <button class="button">Save details</button>
      </form>
    </section>
  </div>
</div>

<style>
  h2 { font-size: 2.15rem; }
  .stack a { justify-self: start; }
</style>

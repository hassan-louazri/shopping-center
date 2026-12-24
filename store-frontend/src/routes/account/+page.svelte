<script lang="ts">
  import { enhance } from '$app/forms';
  import LogOut from '@lucide/svelte/icons/log-out';
  import ContactFields from '#lib/ContactFields.svelte';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
</script>

<svelte:head><title>My account | Orma</title></svelte:head>
<div class="wrap section">
  <div class="section-head">
    <h1>My account</h1>
    <form method="POST" action="?/logout"><button class="link">Sign out <LogOut /></button></form>
  </div>
  <div class="split">
    <section class="stack">
      <h2>{data.user.name}</h2>
      <p>{data.user.mail}</p>
      <a class="link" href="/shop">Browse the collection</a>
    </section>
    <section class="panel stack">
      <h2>Contact details</h2>
      <p class="muted">You can leave both address fields blank for pickup.</p>
      {#if form?.message}<p class="alert" role="alert">{form.message}</p>{/if}
      {#if form?.saved}<p role="status" class="alert success">Contact details saved.</p>{/if}
      <form class="stack" method="POST" action="?/contact" {@attach enhance()}>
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

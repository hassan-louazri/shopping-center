<script lang="ts">
  import { page } from '$app/state';
</script>

<svelte:head><title>{page.status} | Perfumera</title></svelte:head>
<div class="wrap empty">
  <p class="kicker">{page.status}</p>
  <h1>{page.status === 404 ? 'Page not found' : 'We hit a snag'}</h1>
  <p>{page.status === 404 ? 'This page may have moved or an item may have sold out.' : page.error?.message}</p>
  <a class="button" href="/" data-sveltekit-reload>Return home</a>
</div>

<script lang="ts">
  import Illustration from './Illustration.svelte';
  let { image, alt = '', eager = false }: {
    image: string | null; alt?: string; eager?: boolean;
  } = $props();
  let failed = $state<string | null>(null);
  let available = $derived(image && failed !== image && (__PHOTOS__.includes(image) || image.startsWith('https://')));

  // Native listeners avoid inline event handlers in server-rendered HTML.
  function watch(node: HTMLImageElement) {
    const onError = () => failed = image;
    if (node.complete && !node.naturalWidth) onError();
    node.addEventListener('error', onError);
    return () => node.removeEventListener('error', onError);
  }
</script>

{#if image && available}
  <img src={image} {alt} loading={eager ? 'eager' : 'lazy'} fetchpriority={eager ? 'high' : 'auto'}
    referrerpolicy="no-referrer" {@attach watch} />
{:else}
  <Illustration model={image?.split('/').pop()?.split('.')[0]} {alt} />
{/if}

<style>
  img { display: block; width: 100%; height: 100%; object-fit: cover; }
</style>

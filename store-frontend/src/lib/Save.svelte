<script lang="ts">
  import { shoppingForm } from '#lib/shopping.ts';
  import Heart from '@lucide/svelte/icons/heart';

  let { id, name, saved }: { id: string; name: string; saved: boolean } = $props();
</script>

<form method="POST" action="?/save" {@attach shoppingForm}>
  <input type="hidden" name="id" value={id} />
  <input type="hidden" name="intent" value={saved ? 'unsave' : 'save'} />
  <button class="icon" aria-pressed={saved} aria-label={(saved ? 'Unsave ' : 'Save ') + name}>
    <Heart fill={saved ? 'currentColor' : 'none'} />
  </button>
</form>

<style>
  button { background: #fffefae6; color: var(--pine); }
  button:hover { background: white; }
  button[aria-pressed=true] { color: var(--rust); }
  button :global(svg) { width: 1.22rem; height: 1.22rem; }
</style>

<script lang="ts">
  import { page } from '$app/state';
  import Store from '@lucide/svelte/icons/store';
  import type { LayoutProps } from './$types';
  let { data, children }: LayoutProps = $props();
</script>

<div class="wrap section">
  <div class="staff">
    <p class="inline"><Store /> <span class="kicker">Shop desk</span></p>
    <nav aria-label="Shop management">
      <a href="/admin" aria-current={!page.url.pathname.startsWith('/admin/products') ? 'page' : undefined}>Orders</a>
      <a href="/admin/products" aria-current={page.url.pathname.startsWith('/admin/products') ? 'page' : undefined}>Products</a>
    </nav>
    <a class="underline" href="/account">{data.operator}</a>
  </div>
  {@render children()}
</div>

<style>
  .staff, nav { display: flex; align-items: center; flex-wrap: wrap; gap: 12px 32px; }
  .staff { margin-bottom: 32px; border-bottom: 1px solid var(--line); padding-bottom: 20px; }
  nav { font-size: .95rem; }
  nav a { padding-block: 5px; }
  nav a[aria-current] { border-bottom: 2px solid var(--pine); font-weight: 650; }
  .staff > a { margin-left: auto; font-size: .92rem; overflow-wrap: anywhere; }
  @media (max-width: 620px) {
    nav { order: 1; width: 100%; }
    .staff { padding-bottom: 10px; }
  }
</style>

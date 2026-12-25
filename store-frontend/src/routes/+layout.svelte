<script lang="ts">
  import { page } from '$app/state';
  import { afterNavigate } from '$app/navigation';
  import { tick } from 'svelte';
  import Menu from '@lucide/svelte/icons/menu';
  import X from '@lucide/svelte/icons/x';
  import Search from '@lucide/svelte/icons/search';
  import Heart from '@lucide/svelte/icons/heart';
  import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
  import UserRound from '@lucide/svelte/icons/user-round';
  import Rosette from '#lib/Rosette.svelte';
  import { shopUrl, money } from '#lib/catalog.ts';
  import type { LayoutProps } from './$types';
  import '../app.css';

  let { data, children }: LayoutProps = $props();
  let menu = $state(false);
  let search = $state(false);
  let query = $state<HTMLInputElement>();
  let searchButton = $state<HTMLButtonElement>();
  let menuButton = $state<HTMLButtonElement>();

  function closePanels() {
    menu = false;
    search = false;
  }

  afterNavigate(closePanels);
  async function toggleSearch() {
    menu = false;
    search = !search;
    await tick();
    if (search) query?.focus();
    else searchButton?.focus();
  }
  function escape(event: KeyboardEvent) {
    if (event.key !== 'Escape') return;
    if (search) searchButton?.focus();
    if (menu) menuButton?.focus();
    closePanels();
  }

  // Keep navigation short even with a large catalog. All categories are available in Shop.
  const featured = ['Woody', 'Floral', 'Fresh', 'Amber'];
  let categories = $derived(featured.filter(c => data.shop.categories.includes(c))
    .concat(data.shop.categories.filter(c => !featured.includes(c))).slice(0, 4));
</script>

<svelte:window onkeydown={escape} />
<a class="skip" href="#content">Skip to content</a>
<div class="notice">
  {data.shop.shipping ? money(data.shop.shipping, data.shop.currency) + ' delivery' : 'Free delivery'}
  <span aria-hidden="true"><Rosette /></span> Pay on delivery or pickup
</div>
<header>
  <div class="wrap top">
    <button class="icon menu" aria-label={menu ? 'Close menu' : 'Open menu'} aria-expanded={menu} aria-controls="navigation"
      bind:this={menuButton} onclick={() => { menu = !menu; search = false; }}>
      {#if menu}<X />{:else}<Menu />{/if}
    </button>
    <a class="wordmark" href="/" aria-label="Perfumera home"><Rosette /> Perfumera</a>
    <nav id="navigation" aria-label="Main" class={{ open: menu }}>
      <a href="/shop" aria-current={page.url.pathname === '/shop' && !page.url.searchParams.get('category') ? 'page' : undefined}>Shop all</a>
      {#each categories as category}
        <a href={shopUrl({ category })} aria-current={page.url.searchParams.get('category') === category ? 'page' : undefined}>{category}</a>
      {/each}
      <a href="/journal" aria-current={page.url.pathname.startsWith('/journal') ? 'page' : undefined}>Journal</a>
      <a class="mobile-only" href="/saved">Saved perfumes ({data.saved.length})</a>
      <a class="mobile-only" href="/account">My account</a>
    </nav>
    <div class="controls">
      <button class="icon" aria-label="Search" aria-expanded={search} bind:this={searchButton} onclick={toggleSearch}><Search /></button>
      <a class="icon desktop" href="/saved" aria-label={'Saved perfumes, ' + data.saved.length}>
        <Heart />{#if data.saved.length}<span class="dot"></span>{/if}
      </a>
      <a class="icon desktop" href="/account" aria-label="My account"><UserRound /></a>
      <a class="icon" href="/bag" aria-label={'Shopping bag, ' + data.count}>
        <ShoppingBag />
        {#if data.count}<span class="counter">{data.count}</span>{/if}
      </a>
    </div>
  </div>
  {#if search}
    <form role="search" class="wrap search" action="/shop">
      <Search />
      <input name="q" type="search" bind:this={query} maxlength="100" value={page.url.searchParams.get('q') ?? ''}
        placeholder="Search by perfume or note" aria-label="Search the shop" />
      <button class="button small">Search</button>
      <button class="icon" type="button" aria-label="Close search" onclick={toggleSearch}><X /></button>
    </form>
  {/if}
</header>
<main id="content">{@render children()}</main>
<footer>
  <div class="wrap footer">
    <div>
      <a class="wordmark" href="/">Perfumera</a>
      <p>Perfumes inspired by North Africa and the Middle East.</p>
    </div>
    <nav aria-label="Shop links">
      <a href="/shop">Shop all</a>
      <a href="/saved">Saved perfumes</a>
      <a href="/journal">Journal</a>
    </nav>
    <nav aria-label="Order links">
      <a href="/account">My account</a>
      <a href="/bag">Shopping bag</a>
      <a href="/delivery">Delivery &amp; pickup</a>
    </nav>
  </div>
</footer>

<style>
  .skip { position: absolute; left: -100vw; padding: 12px; background: white; z-index: 5; }
  .skip:focus { left: 1rem; }
  .notice, .top, .controls, header nav, .search, .footer { display: flex; align-items: center; }
  .notice { justify-content: center; gap: 10px; min-height: 34px; padding: 4px 10px; background: var(--pine); color: var(--paper); font-size: .795rem; letter-spacing: .02em; text-align: center; }
  .notice span { color: #edc889; display: flex; width: 14px; margin-inline: 3px; }
  header { position: relative; z-index: 3; border-bottom: 1px solid var(--line); }
  .top { min-height: 82px; justify-content: space-between; gap: 24px; }
  .wordmark { display: inline-flex; align-items: center; gap: 10px; font: 480 2.26rem/.95 var(--serif); letter-spacing: -.045em; padding-top: .16em; }
  .wordmark :global(svg) { width: 38px; height: 38px; color: #915927; margin-top: -.16em; }
  header nav { gap: clamp(1.2rem, 2.3vw, 2.6rem); }
  nav { font-size: .94rem; font-weight: 500; }
  nav a { overflow-wrap: anywhere; }
  nav a:hover, nav a[aria-current] { text-decoration: underline; text-underline-offset: .4em; }
  header nav a { max-width: 13ch; }
  .controls { gap: 6px; margin-right: -10px; }
  .controls a { position: relative; }
  .counter, .dot { position: absolute; right: 2px; top: 2px; border-radius: 1em; color: white; background: var(--pine); }
  .counter { font-size: .72rem; line-height: 19px; min-width: 19px; padding-inline: 4px; }
  .dot { width: 8px; height: 8px; right: 6px; top: 7px; }
  .menu, .mobile-only { display: none; }
  .search { gap: 12px; padding-block: 15px; border-top: 1px solid var(--line); }
  .search input { border: none; flex: 1; width: 5rem; background: transparent; padding: 8px; }
  footer { background: var(--pine); color: var(--paper); }
  .footer { padding-block: 64px; gap: 48px clamp(2rem, 8vw, 9rem); align-items: start; }
  .footer div { margin-right: auto; }
  .footer p { max-width: 34ch; color: #e2d2c7; font-size: .93rem; margin: .8rem 0 0; }
  footer nav { display: grid; gap: 14px; }
  @media (max-width: 1000px) {
    header nav { display: none; position: absolute; left: 0; right: 0; top: 100%; background: var(--paper);
      padding: 0 var(--gutter) 24px; max-height: 74vh; overflow: auto; box-shadow: 0 24px 35px #21170c22; }
    header nav.open { display: grid; gap: 0; }
    header nav a { padding-block: 12px; max-width: none; border-top: 1px solid var(--line); }
    .menu, .mobile-only { display: flex; }
    .menu { margin-left: -10px; }
    .top { min-height: 68px; gap: 12px; }
    .wordmark { font-size: 2rem; margin-right: auto; }
  }
  @media (max-width: 620px) {
    header .wordmark { font-size: clamp(1.65rem, 6vw, 2rem); gap: 5px; }
    header .wordmark :global(svg) { width: 27px; height: 27px; }
    .notice { font-size: .73rem; gap: 6px; min-height: 32px; }
    .controls { gap: 0; }
    .desktop { display: none; }
    .search { gap: 4px; }
    .search :global(> svg) { display: none; }
    .footer { display: grid; grid-template-columns: 1fr 1fr; padding-block: 42px; gap: 32px 20px; }
    .footer div { grid-column: 1 / -1; }
  }
  @media (max-width: 379px) {
    .top { gap: 0; }
    header .wordmark :global(svg) { display: none; }
    .notice { font-size: .68rem; gap: 2px; }
  }
  @media (scripting: none) {
    header button.icon { display: none; }
  }
  @media (scripting: none) and (max-width: 1000px) {
    .top { flex-wrap: wrap; padding-top: 10px; }
    header nav { display: flex; flex-wrap: wrap; flex-basis: 100%; position: static; order: 1; box-shadow: none; padding: 0 0 10px; gap: 0 18px; }
    header nav a { border: none; padding-block: 7px; }
  }
  @media (scripting: none) and (min-width: 621px) {
    header nav .mobile-only { display: none; }
  }
</style>

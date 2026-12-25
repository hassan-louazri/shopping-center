<script lang="ts">
  import ArrowUpRight from '@lucide/svelte/icons/arrow-up-right';
  import ProductImage from '#lib/ProductImage.svelte';
  import { articles, articleUrl } from '#lib/journal.ts';
</script>

<svelte:head>
  <title>Journal | Perfumera</title>
  <meta name="description" content="Explore rose, oud and neroli through the Perfumera fragrance journal." />
</svelte:head>

<div class="wrap section">
  <h1>Journal</h1>
  <div class="stories">
    {#each articles as article}
      <a class="stack" href={articleUrl(article.slug)}>
        <div class="photo"><ProductImage image={article.image} alt={article.alt}/></div>
        <p class="kicker">{article.category}</p>
        <h2>{article.title}</h2>
        <p>{article.intro}</p>
        <span class="link">Read story <ArrowUpRight /></span>
      </a>
    {/each}
  </div>
</div>

<style>
  .stories { display: grid; grid-template-columns: repeat(3, 1fr); gap: 48px 3vw; margin-top: 36px; }
  .photo { aspect-ratio: 1; overflow: hidden; margin-bottom: 8px; }
  h2 { font-size: clamp(2rem, 2.8vw, 3.2rem); }
  a:hover .link { color: var(--rust); }
  .link { justify-self: start; }
  @media (max-width: 760px) {
    .stories { grid-template-columns: 1fr; }
    .stack { gap: 14px; }
  }
</style>

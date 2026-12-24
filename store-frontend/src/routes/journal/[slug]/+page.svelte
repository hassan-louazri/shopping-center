<script lang="ts">
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import ProductImage from '#lib/ProductImage.svelte';
  import { shopUrl } from '#lib/catalog.ts';
  import type { PageProps } from './$types';
  let { data }: PageProps = $props();
  let story = $derived(data.article);
</script>

<svelte:head>
  <title>{story.title} | Orma Journal</title>
  <meta name="description" content={story.intro} />
</svelte:head>
<article class="wrap section">
  <div class="intro">
    <div>
      <a class="link kicker" href="/journal">Journal</a>
      <h1>{story.title}</h1>
      <p>{story.intro}</p>
    </div>
    <div class="photo"><ProductImage image={story.image} alt={story.alt} eager /></div>
  </div>
  <div class="prose">
    {#each story.sections as [heading, text]}
      <h2>{heading}</h2>
      <p>{text}</p>
    {/each}
    <a class="button" href={shopUrl({category:story.category})}>Explore {story.category.toLowerCase()} <ArrowRight /></a>
  </div>
</article>

<style>
  .intro { display: grid; grid-template-columns: 1fr 1fr; align-items: center; gap: 5vw; background: #f1eee9; }
  .intro > div:first-child { padding: clamp(24px, 4.5vw, 70px); padding-right: 0; }
  .intro p { font-size: clamp(1.1rem, 1.5vw, 1.4rem); }
  h1 { margin-block: .6em .4em; }
  .photo { aspect-ratio: 1.15; mix-blend-mode: multiply; }
  .prose { margin: 60px auto; }
  .button { margin-top: 32px; }
  @media (max-width: 780px) {
    .intro { grid-template-columns: 1fr; gap: 0; }
    .intro > div:first-child { padding-right: 24px; }
    .photo { aspect-ratio: 1.5; }
  }
</style>

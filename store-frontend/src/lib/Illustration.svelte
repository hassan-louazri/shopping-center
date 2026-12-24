<script lang="ts">
  let { model = '', alt }: { model?: string; alt: string } = $props();
  const id = $props.id();
</script>

{#snippet lounge()}
  <g stroke-linejoin="round">
    <path d="M51 153L66 84L84 84L75 156Z M140 150L147 63L155 64L157 152Z" fill="#4d2b19" />
    <path d="M99 43L158 43L146 119H83Z" fill="#4d2b19" />
    <path d="M64 129L147 135L159 115L88 102L63 112Z" fill="#63361c"/>
    <path d="M90 97L100 49Q101 42 107 42H146Q154 42 152 50L144 101Z" fill="#ab5216" />
    <path d="M90 97L101 51Q102 46 107 46H145Q150 46 148 50L140 99 M105 50L96 94" fill="none" stroke="#c3762a"/>
    <path d="M64 114Q64 108 89 95L145 94L156 102L148 122L68 119Z" fill="#c07025"/>
    <path d="M65 111L143 113L143 124L66 121Z" fill="#ac5719"/>
    <path d="M49 88L102 83M130 88L164 84" stroke="#57321c" stroke-width="9" stroke-linecap="round"/>
    <path d="M120 162L131 87L143 86L133 162Z M47 150L55 88L68 87L60 151Z" fill="#764223"/>
    <path d="M47 85L100 80M131 85L165 81" stroke="#976344" stroke-width="3" stroke-linecap="round"/>
  </g>
{/snippet}

{#snippet lamp()}
  <path d="M76 161L98 68H104L124 161Q100 168 76 161Z" fill="#dfbc87"/>
  <path d="M83 160L101 84L111 161Z" fill="#f2d6a7"/>
  <path d="M42 85A58 58 0 0 1 158 85Q101 89 42 85Z" fill="#ebca9c"/>
  <path d="M57 66Q63 50 85 42" stroke="#fff0d3" stroke-width="8" stroke-linecap="round" fill="none"/>
{/snippet}

{#snippet table()}
  <path d="M66 61V155Q100 177 134 155V62Z" fill="#8d4f2a"/>
  <path d="M100 65L99 165Q129 164 134 155V62Z" fill="#683a22"/>
  <path d="M38 55V72C38 100 162 100 162 72V55Z" fill="#65341b"/>
  <ellipse cx="100" cy="56" rx="62" ry="22" fill="#a2643f"/>
  <path d="M62 45L142 60M46 53L119 69M85 39L142 49" stroke="#925736" stroke-width="2"/>
{/snippet}

<svg viewBox={model === 'room' ? '0 0 520 200' : '0 0 200 200'} preserveAspectRatio="xMidYMid slice"
  role={alt ? 'img' : undefined} aria-hidden={!alt} aria-label={alt}>
  <defs>
    <linearGradient id={id} x1="0" x2="1" y1="1" y2="0">
      <stop offset="0" stop-color="#82492c" />
      <stop offset=".65" stop-color="#c68a5b" />
      <stop offset="1" stop-color="#f4d2a0" />
    </linearGradient>
  </defs>
  {#if model === 'room'}
    <rect width="520" height="200" fill={'url(#' + id + ')'} />
    <path d="M222 129L385 0H455L270 131ZM310 130L462 0H487L403 124Z" fill="#ffe3ac" opacity=".43"/>
    <path d="M0 154H520V200H0Z" fill="#b57847"/>
    <path d="M172 164H520V200H140Z" fill="#d49c63"/>
    <ellipse cx="344" cy="175" rx="140" ry="8" fill="#462717" opacity=".45"/>
    <g transform="translate(375,65) scale(.65)">{@render table()}</g>
    <g transform="translate(391,24) scale(.48)">{@render lamp()}</g>
    <g transform="translate(158,1) scale(1.12)">{@render lounge()}</g>
  {:else}
    <rect width="200" height="200" fill="#efece5" />
    <ellipse cx="106" cy="163" rx="62" ry="6" fill="#362515" opacity=".1"/>
    {#if model === 'lounge'}
      {@render lounge()}
    {:else if model === 'dome'}
      {@render lamp()}
    {:else if model === 'round'}
      {@render table()}
    {:else if model === 'vessel' || model === 'pitcher'}
      <g fill={model === 'vessel' ? '#b98958' : '#2a3972'}>
        <path d="M115 54C159 29 159 85 119 93" stroke={model === 'vessel' ? '#a27550' : '#2a3972'} fill="none" stroke-width="9"/>
        <path d="M72 35H128C109 62 155 73 151 111Q148 156 123 162H76Q53 155 50 112C45 73 88 64 72 35Z"/>
        <ellipse cx="100" cy="36" rx="28" ry="5" fill="#2d211c" opacity=".7"/>
      </g>
      <path d="M70 88Q47 123 79 149" stroke="white" opacity=".2" stroke-width="8" fill="none"/>
    {:else if model === 'linen'}
      <path d="M30 36Q100 54 170 36Q157 100 170 164Q100 153 30 164Q43 100 30 36Z" fill="#d9c6aa"/>
      <path d="M120 44L124 159M129 43L133 160M138 42L142 161" stroke="#523e34" stroke-width="4"/>
    {:else if model === 'throw' || model === 'weave'}
      <g transform="rotate(-15 100 100)">
        {#each [0, 1, 2] as i}
          <rect x="48" y={105 - 25*i} rx="12" width="110" height="28" fill={model === 'throw' ? '#585c3c' : '#b6512a'} stroke="#e2d3ba" stroke-width="2"/>
        {/each}
        <path d="M64 54V136M79 54V136" stroke="#efd7b6" stroke-width="7"/>
      </g>
    {:else if model === 'stool'}
      <path d="M80 78L55 146M129 75L152 146M107 82L102 156" stroke="#b27c49" stroke-width="21" stroke-linecap="round"/>
      <ellipse cx="100" cy="64" rx="60" ry="28" fill="#c18c4f"/>
      <ellipse cx="100" cy="54" rx="59" ry="23" fill="#dfb27b"/>
    {:else if model === 'paper'}
      <path d="M91 120L77 166M109 120L123 166" stroke="#3d3020" stroke-width="3"/>
      <rect x="50" y="26" width="100" height="115" rx="49" fill="#f2d8b2"/>
      {#each [0,1,2,3,4,5,6,7] as i}
        <path d={'M55 ' + (53 + i*9) + ' q45 5 90 0'} stroke="#c6955c" fill="none"/>
      {/each}
    {:else if model === 'tray'}
      <rect x="21" y="69" width="158" height="65" rx="32" fill="#875835" stroke="#ab7951" stroke-width="9" transform="rotate(25 100 100)"/>
    {:else if model === 'glass'}
      <path d="M74 128H126V143Q100 154 74 143Z" fill="#747834"/>
      <path d="M28 77C42 152 158 152 172 77Z" fill="#9b9e4b"/>
      <ellipse cx="100" cy="77" rx="72" ry="24" fill="#b4b958" stroke="#747834" stroke-width="4"/>
    {:else}
      <path d="M65 74L100 55L135 74V118L100 139L65 118Z M65 74L100 95L135 74 M100 95V139 M83 64L117 84" fill="none" stroke="#716b5e" stroke-width="3" />
    {/if}
  {/if}
</svg>

<style>
  svg { width: 100%; height: 100%; display: block; }
</style>

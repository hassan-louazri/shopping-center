<svg aria-hidden="true" viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="1.35">
  {#each [0, 45, 90, 135, 180, 225, 270, 315] as angle}
    <path transform={'rotate(' + angle + ' 24 24)'} d="M24 2Q38 16 24 24Q10 16 24 2Z" />
  {/each}
  <circle cx="24" cy="24" r="4" fill="currentColor" />
</svg>

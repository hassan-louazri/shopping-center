<script lang="ts">
  import Illustration from './Illustration.svelte';
  const id = $props.id();
  const paint = (key: string) => 'url(#' + id + key + ')';
</script>

<div class="scene" aria-hidden="true">
  <svg class="arch" viewBox="0 0 720 620" fill="none">
    <defs>
      <linearGradient id={id+'sky'} x1=".4" y1=".05" x2=".6" y2="1">
        <stop stop-color="#d17a48"/><stop offset=".42" stop-color="#ffd68d"/><stop offset=".86" stop-color="#e69859"/>
      </linearGradient>
      <linearGradient id={id+'brass'}>
        <stop stop-color="#602a23"/><stop offset=".28" stop-color="#edb777"/><stop offset=".48" stop-color="#fff0ac"/>
        <stop offset=".74" stop-color="#c58648"/><stop offset="1" stop-color="#4f211e"/>
      </linearGradient>
      <linearGradient id={id+'plinth'} x1="0" x2="1" y2=".15">
        <stop stop-color="#5a251b"/><stop offset=".09" stop-color="#b45b31"/><stop offset=".29" stop-color="#e89a55"/>
        <stop offset=".57" stop-color="#944325"/><stop offset="1" stop-color="#32111b"/>
      </linearGradient>
      <pattern id={id+'flutes'} width="13" height="20" patternUnits="userSpaceOnUse">
        <path d="M1 0V20" stroke="#230b10" stroke-opacity=".45" stroke-width="4"/>
        <path d="M6 0V20" stroke="#ffcf82" stroke-opacity=".4" stroke-width="2"/>
      </pattern>
      <pattern id={id+'lattice'} width="54" height="54" patternUnits="userSpaceOnUse">
        <path d="M0 16L16 0H38L54 16V38L38 54H16L0 38ZM0 0H54V54H0ZM0 27L27 0L54 27L27 54ZM16 16H38V38H16Z"
          stroke="#ffdc9d" opacity=".46" stroke-width="1"/>
      </pattern>
      <path id={id+'portal'} d="M160 612V408C39 215 215 132 360 46C505 132 681 215 560 408V612Z"/>
      <clipPath id={id+'window'}><use href={'#'+id+'portal'}/></clipPath>
      <g id={id+'frond'} fill="currentColor">
        <path d="M0 0Q50-96 154-171Q60-94 0 0"/>
        {#each [0,1,2,3,4,5,6,7,8] as i}
          <g transform={'translate('+(i*13+i*i*.48)+' '+(-22*i+i*i*.52)+') rotate('+(i*2)+') scale('+(1-i*.06)+')'}>
            <path d="M0 0Q-4-54 14-95Q9-36 0 0M0 0Q47-38 110-40Q37-22 0 0"/>
          </g>
        {/each}
      </g>
    </defs>
    <g stroke={paint('brass')} stroke-width="1.1">
      {#each [1.23,1.19,1.14,1.095,1.07] as scale}
        <use href={'#'+id+'portal'} transform={'translate(360 210) scale('+scale+') translate(-360 -210)'} opacity={scale === 1.14 ? .92 : .5}/>
      {/each}
    </g>
    <use href={'#'+id+'portal'} stroke="#572729" stroke-width="20" fill={paint('sky')}/>
    <use href={'#'+id+'portal'} stroke={paint('brass')} stroke-width="4"/>
    <g clip-path={paint('window')}>
      <circle cx="414" cy="279" r="151" fill="#ffe5aa"/>
      <circle cx="414" cy="279" r="163" stroke="#fff1ce" stroke-width="1.4"/>
      <path d="M70 302L134 289L254 354L365 349L515 286L670 328V620H70Z" fill="#d7844e"/>
      <path d="M70 313Q250 428 373 372T640 361V620H70Z" fill="#b65e39"/>
      <path d="M70 369Q204 325 367 418T650 381V620H70Z" fill="#8d4031"/>
      <path d="M74 404Q277 505 460 422T659 454V620H74Z" fill="#602333"/>
      <use href={'#'+id+'frond'} transform="translate(615 413) scale(-1.3 1.3)" color="#7e3123" opacity=".53"/>
      <use href={'#'+id+'frond'} transform="translate(127 488) rotate(-22) scale(1.1)" color="#471920" opacity=".8"/>
      <path d="M124 570H596" stroke={paint('lattice')} stroke-width="138"/>
    </g>
    <path d="M157 524H563V633H157Z" fill={paint('plinth')}/>
    <path d="M157 525H563V625H157Z" fill={paint('flutes')}/>
    <ellipse cx="360" cy="528" rx="203" ry="28" fill="#632621" stroke={paint('brass')} stroke-width="5"/>
    <ellipse cx="360" cy="518" rx="206" ry="31" fill="#48161a" stroke={paint('brass')} stroke-width="6"/>
    <ellipse cx="360" cy="512" rx="206" ry="30" fill={paint('brass')}/>
    <ellipse cx="375" cy="511" rx="157" ry="20" fill="#49161b" opacity=".8"/>
    <use href={'#'+id+'frond'} transform="translate(660 657) rotate(-18) scale(-1.2 1.35)" color="#200d18"/>
    <use href={'#'+id+'frond'} transform="translate(24 657) rotate(8) scale(1.1 1.35)" color="#210e18"/>
    <g fill="#f9d796">
      {#each [[82,207,1],[124,127,.44],[620,105,.65],[665,335,1],[74,369,.4],[593,451,.45]] as [x,y,scale]}
        <path d="M0-18Q1 0 12 0Q1 1 0 18Q-1 1-12 0Q-1 0 0-18" transform={'translate('+x+' '+y+') scale('+scale+')'}/>
      {/each}
    </g>
  </svg>
  <div class="bottle"><Illustration model="ward" alt="" display /></div>
</div>

<style>
  .scene { position: relative; width: 100%; aspect-ratio: 720 / 620; }
  .arch { width: 100%; height: 100%; }
  .bottle { position: absolute; width: 37%; left: 31.5%; bottom: 14.6%; filter: drop-shadow(13px 8px 7px #380f123d); }
</style>

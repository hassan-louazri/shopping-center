<script lang="ts">
  import Rosette from './Rosette.svelte';

  let { model = '', alt, display = false }: {
    model?: string; alt: string; display?: boolean;
  } = $props();
  const id = $props.id();
  const paint = (key: string) => 'url(#' + id + '-' + key + ')';
  // Glass tint, highlight, paper backdrop and shoulder radius.
  const colors: Record<string, [string, string, string, number]> = {
    layl: ['#270f0c', '#c16c24', '#eadac9', 13],
    ward: ['#791d32', '#f4a28a', '#efe1da', 48],
    zahr: ['#184237', '#b7c37a', '#e2e5d9', 22],
    dune: ['#944111', '#ffca52', '#efe1ca', 32],
    taif: ['#39182b', '#ad5470', '#e9dadd', 13],
    sidr: ['#36311b', '#b99d39', '#ece6d5', 48],
    souk: ['#69190a', '#e97925', '#f0ddcd', 22],
    tanger: ['#33504e', '#97cdab', '#e3ebe6', 32],
    yasmin: ['#805740', '#ffdba0', '#f0e7db', 22],
    sahara: ['#67300c', '#fda131', '#f2dfc9', 13],
    bahar: ['#173545', '#76aca8', '#e0e7e6', 48],
    jabal: ['#492017', '#c68a5e', '#e9dfd7', 32]
  };
  let palette = $derived(Object.hasOwn(colors, model) ? colors[model] : colors.sahara);
  let [dark, light, paper, radius] = $derived(palette);
</script>

<svg class="bottle" viewBox={display ? '100 38 300 408' : '0 0 500 500'} preserveAspectRatio="xMidYMid meet"
  role={alt ? 'img' : undefined} aria-hidden={!alt} aria-label={alt}>
  <defs>
    <linearGradient id={id+'-back'} x2=".85" y2="1">
      <stop stop-color={paper}/><stop offset=".46" stop-color="#fff9ed"/>
      <stop offset=".96" stop-color={paper}/>
    </linearGradient>
    <linearGradient id={id+'-gold'}>
      <stop stop-color="#522509"/><stop offset=".04" stop-color="#b97933"/><stop offset=".14" stop-color="#ffedac"/>
      <stop offset=".21" stop-color="#fff9d6"/><stop offset=".32" stop-color="#d9a55c"/>
      <stop offset=".59" stop-color="#a05a16"/><stop offset=".79" stop-color="#50230c"/>
      <stop offset=".92" stop-color="#dc9740"/><stop offset=".97" stop-color="#fff1ad"/><stop offset="1" stop-color="#66370e"/>
    </linearGradient>
    <linearGradient id={id+'-edge'}>
      <stop stop-color="#331905"/><stop offset=".017" stop-color="#feeec0"/><stop offset=".045" stop-color={dark}/>
      <stop offset=".08" stop-color={light}/><stop offset=".19" stop-color={dark}/><stop offset=".68" stop-color={light}/>
      <stop offset=".88" stop-color={dark}/><stop offset=".96" stop-color="#ffc778"/><stop offset="1" stop-color={dark}/>
    </linearGradient>
    <linearGradient id={id+'-glass'} x1=".15" x2=".85" y2="1">
      <stop stop-color={light}/><stop offset=".25" stop-color={dark}/><stop offset=".66" stop-color={dark}/>
      <stop offset=".94" stop-color={light}/><stop offset="1" stop-color={dark}/>
    </linearGradient>
    <radialGradient id={id+'-liquid'} cx=".78" cy=".93" r=".99">
      <stop stop-color="#fff2ae"/><stop offset=".14" stop-color={light}/><stop offset=".8" stop-color={dark}/>
      <stop offset="1" stop-color="#150907"/>
    </radialGradient>
    <linearGradient id={id+'-glint'} x2=".7" y2=".45">
      <stop stop-color="white" stop-opacity=".92"/><stop offset=".48" stop-color="white" stop-opacity=".04"/>
      <stop offset="1" stop-color="white" stop-opacity="0"/>
    </linearGradient>
    <linearGradient id={id+'-label'} x2=".91" y2=".3">
      <stop stop-color="#d2b184"/><stop offset=".15" stop-color="#fdf2d7"/>
      <stop offset=".55" stop-color="#f4e5c6"/><stop offset="1" stop-color="#c4a477"/>
    </linearGradient>
    <linearGradient id={id+'-cap'}>
      <stop stop-color="#110706"/><stop offset=".09" stop-color="#4c3024"/><stop offset=".15" stop-color="#795d48"/>
      <stop offset=".29" stop-color="#352016"/><stop offset=".65" stop-color="#160c09"/><stop offset=".88" stop-color="#090403"/>
      <stop offset="1" stop-color="#4f2d1e"/>
    </linearGradient>
    <radialGradient id={id+'-shadow'}>
      <stop stop-color="#2b1006" stop-opacity=".71"/><stop offset="1" stop-color="#2b1006" stop-opacity="0"/>
    </radialGradient>
    <pattern id={id+'-reed'} width="4" height="6" patternUnits="userSpaceOnUse">
      <path d="M0 0V6" stroke="#150800" stroke-width="1.6"/><path d="M1 0V6" stroke="#fff1c4" stroke-opacity=".19"/>
    </pattern>
  </defs>
  {#if !display}
    <rect width="500" height="500" fill={paint('back')}/>
    <path d="M0 0H232L0 337ZM500 0V500H208Z" fill={dark} opacity=".035"/>
    <ellipse cx="313" cy="426" rx="215" ry="24" fill={paint('shadow')} opacity=".48"/>
  {/if}
  <ellipse cx="251" cy="424" rx="143" ry="15" fill={paint('shadow')}/>
  <rect x="206" y="121" width="88" height="59" rx="5" fill={paint('gold')}/>
  <rect x="198" y="145" width="104" height="13" rx="3" fill={paint('gold')}/>
  <rect x="181" y="57" width="138" height="75" rx="9" fill={paint('cap')} stroke="#311b0e" stroke-width="2"/>
  <rect x="183" y="62" width="134" height="65" rx="5" fill={paint('reed')}/>
  <rect x="181" y="119" width="138" height="8" rx="2" fill={paint('gold')}/>
  <rect x="181" y="58" width="138" height="3" rx="2" fill={paint('gold')}/>
  <path d="M184 63H244M185 118H309M199 146H266" stroke="#ffe6b0" stroke-opacity=".7"/>
  <rect x="118" y="158" width="264" height="269" rx={radius} fill={paint('edge')} stroke="#341706" stroke-width="2"/>
  <rect x="123" y="161" width="254" height="261" rx={radius} fill={paint('glass')} stroke="#fff5c6" stroke-opacity=".6"/>
  <rect x="136" y="175" width="228" height="228" rx={radius} fill={paint('liquid')} stroke={dark} stroke-width="4"/>
  <path d="M146 204Q250 199 354 204" fill="none" stroke={light} opacity=".55" stroke-width="2"/>
  <rect x="128" y="165" width="240" height="246" rx={radius} fill={paint('glint')} opacity=".56"/>
  <rect x="123" y="161" width="254" height="256" rx={radius} fill="none" stroke={paint('edge')} stroke-width="9" opacity=".55"/>
  <path d="M132 212V350M139 210V310M372 192V369" stroke="#fff3c5" stroke-opacity=".55" stroke-width="2"/>
  <path d="M161 164H297M156 419H330" stroke="#fff7c9" stroke-width="3" stroke-linecap="round" opacity=".62"/>
  <path d="M146 393Q252 422 355 393" fill="none" stroke={light} opacity=".7" stroke-width="3"/>
  <rect x="157" y="215" width="186" height="154" rx="2" fill="#1c0907" opacity=".4"/>
  <rect x="157" y="212" width="186" height="154" rx="2" fill={paint('label')} stroke={paint('gold')} stroke-width="3"/>
  <path d="M176 220H324Q324 231 335 231V347Q324 347 324 358H176Q176 347 165 347V231Q176 231 176 220Z"
    fill="none" stroke="#9a6a32"/>
  <svg x="233" y="231" width="34" height="34" color="#935e21"><Rosette /></svg>
  <g fill="#311a12" text-anchor="middle">
    <text x="250" y="301" font-family="Georgia,serif" font-size="22" letter-spacing="1">PERFUMERA</text>
    <path d="M196 329H240M260 329H304M244 329L250 323L256 329L250 335Z" fill="#a67c42" stroke="#a67c42"/>
  </g>
</svg>

<style>
  .bottle { width: 100%; height: 100%; display: block; }
</style>

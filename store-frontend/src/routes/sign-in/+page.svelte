<script lang="ts">
  import ArrowRight from '@lucide/svelte/icons/arrow-right';
  import type { PageProps } from './$types';
  let { data, form }: PageProps = $props();
  let create = $derived(form?.create ?? data.create);
  let next = $derived(form?.next ?? data.next);
</script>

<svelte:head><title>{create ? 'Create account' : 'Sign in'} | Perfumera</title></svelte:head>
<section class="narrow section stack">
  <h1>{create ? 'Create account' : 'Sign in'}</h1>
  {#if next.startsWith('/checkout')}
    <p>Keep your bag and track your order. {create ? 'You can enter a delivery address at checkout.' : 'Sign in to continue to checkout.'}</p>
  {:else}
    <p class="muted">{create ? 'Save your details and follow your orders.' : 'Access your orders and contact details.'}</p>
  {/if}
  {#if form?.message}<p role="alert" class="alert">{form.message}</p>{/if}
  <form method="POST" class="stack">
    <input type="hidden" name="next" value={next} />
    {#if create}
      <input type="hidden" name="create" value="1" />
      <label>Full name<input name="name" required autocomplete="name" maxlength="120" defaultValue={form?.values.name ?? ''} /></label>
      <label>Phone number<input type="tel" name="phone" required autocomplete="tel" maxlength="30" defaultValue={form?.values.phone ?? ''} />
        <span class="muted">Use 10 local digits or include your country code with +.</span>
      </label>
    {/if}
    <label>Email address<input type="email" name="mail" defaultValue={form?.values.mail ?? ''} required autocomplete="username" maxlength="254" /></label>
    <label>Password
      <input type="password" name="password" required minlength={create ? 8 : 1} maxlength="72"
        autocomplete={create ? 'new-password' : 'current-password'} />
      {#if create}<span class="muted">At least 8 characters, up to 72 UTF-8 bytes.</span>{/if}
    </label>
    <button class="button">{create ? 'Create account' : 'Sign in'} <ArrowRight /></button>
  </form>
  <p>
    {create ? 'Already registered?' : 'New to Perfumera?'}
    <a class="underline" href={'/sign-in?next=' + encodeURIComponent(next) + (create ? '' : '&create=1')}>
      {create ? 'Sign in' : 'Create account'}
    </a>
  </p>
</section>

<style>
  section { max-width: 460px; }
  .stack > p { margin-top: 0; }
  button { margin-block: 8px; }
</style>

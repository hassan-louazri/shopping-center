<script lang="ts">
  import type { Contact } from './account.ts';
  let { contact, countries, delivery = true, required = false }: {
    contact: Contact; countries: string[]; delivery?: boolean; required?: boolean;
  } = $props();
  let address = $derived(contact.address || '');
</script>

<label>Full name<input name="name" required autocomplete="name" maxlength="120" defaultValue={contact.name} /></label>
<label>Phone number<input type="tel" name="phone" required autocomplete="tel" maxlength="30" defaultValue={contact.phone} /></label>
{#if delivery}
  <label>Country
    <select name="country" {required} autocomplete="country-name" defaultValue={contact.country || ''}>
      <option value="">Select a country</option>
      {#each countries as country}<option value={country}>{country}</option>{/each}
    </select>
  </label>
  <label>Delivery address
    <textarea name="address" {required} autocomplete="street-address" maxlength="500" rows="3"
      placeholder="Street, apartment, city and postal code" bind:value={address}></textarea>
  </label>
{/if}

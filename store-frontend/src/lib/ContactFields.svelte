<script lang="ts">
  import type { Contact } from './account.ts';
  let { contact, countries, delivery = true, required = false }: {
    contact: Contact; countries: string[]; delivery?: boolean; required?: boolean;
  } = $props();
</script>

<label>Full name<input name="name" required autocomplete="name" maxlength="120" value={contact.name} /></label>
<label>Phone number<input type="tel" name="phone" required autocomplete="tel" maxlength="30" value={contact.phone} /></label>
{#if delivery}
  <label>Country
    <select name="country" {required} autocomplete="country-name" value={contact.country || ''}>
      <option value="">Select a country</option>
      {#each countries as country}<option value={country}>{country}</option>{/each}
    </select>
  </label>
  <label>Delivery address
    <textarea name="address" {required} autocomplete="street-address" maxlength="500" rows="3"
      placeholder="Street, apartment, city and postal code" value={contact.address || ''}></textarea>
  </label>
{/if}

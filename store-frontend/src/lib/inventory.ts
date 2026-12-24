import { field } from './account.ts';

export function productFields(form: FormData) {
  return {
    name: field(form, 'name'),
    category: field(form, 'category'),
    description: field(form, 'description'),
    image: field(form, 'image'),
    price: field(form, 'price'),
    quantity: field(form, 'quantity'),
    featured: form.get('featured') === 'on'
  };
}

export function validImage(value: string) {
  if (!value || /^\/images\/[a-zA-Z0-9_-]+\.(jpg|jpeg|png|webp)$/.test(value)) return true;
  if (value.length > 1500 || !value.startsWith('https://') || !URL.canParse(value)) return false;
  const url = new URL(value);
  return !!url.hostname && !url.username && !url.password && !/[\s\\]/.test(value);
}

export function productError(input: ReturnType<typeof productFields>) {
  if (!input.name || input.name.length > 120) return 'Enter a name up to 120 characters.';
  if (!input.category || input.category.length > 50) return 'Enter a category up to 50 characters.';
  if (input.description.length > 2000) return 'Shorten the description to 2,000 characters.';
  if (!/^\d{1,7}(\.\d{1,2})?$/.test(input.price) || Number(input.price) <= 0) {
    return 'Use a positive price up to 9,999,999.99 with no more than two decimal places.';
  }
  if (!/^\d{1,10}$/.test(input.quantity) || Number(input.quantity) > 2147483647) {
    return 'Available stock must be a whole number between 0 and 2,147,483,647.';
  }
  if (!validImage(input.image)) return 'Use a trusted HTTPS URL or an /images/ filename ending in .webp, .jpg, .jpeg or .png.';
}

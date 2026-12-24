import { error, fail, redirect, type Cookies, type RequestEvent } from '@sveltejs/kit';
import { parseBag, pack, validId, MAX_LINES, MAX_QUANTITY, type Line, type BasketLine } from '#lib/bag.ts';
import { request } from './api.ts';
import { cookieOptions } from './session.ts';
import { randomUUID } from 'node:crypto';
import type { Product } from '#lib/catalog.ts';

export async function items(cookies: Cookies, key = 'perfumera_bag'): Promise<BasketLine[]> {
  return Promise.all(parseBag(cookies.get(key)).map(async line => {
    const response = await request('/api/v1/products/' + line.id);
    if (response.status === 404) return { ...line, product: null };
    if (!response.ok) error(503, 'Couldn’t check current stock. Please retry.');
    return { ...line, product: await response.json() as Product };
  }));
}

function write(event: RequestEvent, key: string, lines: Line[]) {
  event.cookies.set(key, pack(lines), { ...cookieOptions(event.url), maxAge: 60 * 60 * 24 * 30 });
}

export async function save(event: RequestEvent) {
  const form = await event.request.formData();
  const id = String(form.get('id') ?? '');
  const intent = form.get('intent');
  if (!validId(id) || (intent !== 'save' && intent !== 'unsave')) {
    return fail(400, { message: 'Reload the page and try again.' });
  }
  const saved = parseBag(event.cookies.get('perfumera_saved'));
  if (saved.some(line => line.id === id) === (intent === 'save')) return { message: '' };
  if (intent === 'unsave') write(event, 'perfumera_saved', saved.filter(line => line.id !== id));
  else {
    if (saved.length >= MAX_LINES) return fail(400, { message: 'Remove an item from your saved list first.' });
    write(event, 'perfumera_saved', [...saved, { id, quantity: 1 }]);
  }
  return { message: '' };
}

export async function changeBag(event: RequestEvent) {
  const form = await event.request.formData();
  const id = String(form.get('id') ?? '');
  const intent = form.get('intent');
  if (!validId(id) || !['add', 'increase', 'decrease', 'remove'].includes(String(intent))) {
    return fail(400, { message: 'Reload the bag and try again.' });
  }
  const count = intent === 'add' ? Number(form.get('quantity') ?? 1) : 1;
  if (!Number.isInteger(count) || count < 1 || count > MAX_QUANTITY) {
    return fail(400, { message: 'Choose a whole number between 1 and 99.' });
  }
  const lines = parseBag(event.cookies.get('perfumera_bag'));
  const line = lines.find(item => item.id === id);
  // Older tabs send an operation. Use the latest cookie and refresh on a no-op.
  if (intent !== 'add' && !line) return { message: '' };
  if (intent === 'remove') write(event, 'perfumera_bag', lines.filter(item => item.id !== id));
  else {
    if (!line && lines.length >= MAX_LINES) return fail(400, { message: 'Your bag holds up to 20 different items.' });
    const result = await request('/api/v1/products/' + id);
    if (result.status === 404) return fail(409, { message: 'That item is no longer available.' });
    if (!result.ok) return fail(503, { message: 'Couldn’t check stock. Please retry.' });
    const product = await result.json() as Product;
    const limit = Math.min(product.quantity, MAX_QUANTITY);
    const current = line?.quantity ?? 0;
    const quantity = intent === 'decrease' ? Math.max(1, Math.min(current - 1, limit)) : current + count;
    if (quantity === current) return { message: '' };
    if (quantity > limit) return fail(409, { message: 'You can order up to ' + limit + ' of this item. Check your bag.' });
    if (line) line.quantity = quantity;
    else lines.push({ id, quantity });
    write(event, 'perfumera_bag', lines);
  }
  // Open tabs reviewing the same basket must share the same idempotency key.
  event.cookies.set('perfumera_checkout', randomUUID(), { ...cookieOptions(event.url), maxAge: 60 * 60 * 24 * 30 });
  if (intent === 'add') redirect(303, '/bag');
  return { message: '' };
}

export const shopping = { save, changeBag };

import { error, fail, redirect } from '@sveltejs/kit';
import { field } from '#lib/account.ts';
import { validId } from '#lib/bag.ts';
import { productError, productFields } from '#lib/inventory.ts';
import type { Product } from '#lib/catalog.ts';
import { read } from '#lib/server/api.ts';
import { authenticated, checkAccount } from '#lib/server/session.ts';
import type { Actions, PageServerLoad } from './$types';

export const load = (async ({ params, url }) => {
  if (!validId(params.id)) error(404, 'Product not found.');
  const product = params.id === 'new' ? null : await read<Product>('products/' + params.id);
  return { product, saved: url.searchParams.has('saved') };
}) satisfies PageServerLoad;

export const actions = {
  save: async event => {
    const { id } = event.params;
    if (!validId(id)) error(404, 'Product not found.');
    const form = await event.request.formData();
    const conflict = await checkAccount(event, form);
    if (conflict) return conflict;
    const values = productFields(form);
    const message = productError(values);
    const version = field(form, 'version');
    if (message) return fail(400, { message, values, version });
    if (version !== 'legacy' && !/^\d+$/.test(version)) error(400, 'Invalid product version.');
    const product = { ...values, version: version === 'legacy' ? null : Number(version),
      price: Number(values.price), quantity: Number(values.quantity), image: values.image || null };
    const create = id === 'new';
    const result = await authenticated(event, create ? 'products' : 'products/' + id, {
      method: create ? 'POST' : 'PUT', body: JSON.stringify(product)
    });
    if (result.status === 409) {
      return fail(409, { message: 'Product changed or name already used. Reload current values before trying again.',
        values, version, conflict: true });
    }
    if (result.status === 400) return fail(400, { message: 'Check the fields and choose a unique product name.', values, version });
    if (!result.ok) return fail(503, { message: 'Couldn’t confirm the change. Check inventory before retrying.', values, version });
    const savedId = create ? (await result.json() as Product).id : id;
    redirect(303, '/admin/products/' + savedId + '?saved=1');
  },
  remove: async event => {
    const { id } = event.params;
    if (id === 'new' || !validId(id)) error(404, 'Product not found.');
    const form = await event.request.formData();
    const conflict = await checkAccount(event, form);
    if (conflict) return conflict;
    const version = field(form, 'version');
    if (field(form, 'confirm') !== 'yes' || !/^(legacy|\d+)$/.test(version)) {
      return fail(400, { message: 'Confirm removal after reviewing the current product.' });
    }
    const result = await authenticated(event, 'products/' + id + '?version=' + version, { method: 'DELETE' });
    if (result.status === 409) return fail(409, {
      message: 'This product changed or is reserved by an open order. Review the latest stock and orders.', conflict: true
    });
    if (!result.ok) return fail(503, { message: 'Couldn’t confirm removal. Check inventory before retrying.' });
    redirect(303, '/admin/products?deleted=1');
  }
} satisfies Actions;

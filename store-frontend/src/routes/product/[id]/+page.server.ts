import { read } from '#lib/server/api.ts';
import { error } from '@sveltejs/kit';
import { validId } from '#lib/bag.ts';
import type { Product } from '#lib/catalog.ts';
import type { PageServerLoad } from './$types';

export const load = (async ({ params }) => {
  if (!validId(params.id)) error(404, 'Item not found.');
  const product = await read<Product>('products/' + encodeURIComponent(params.id));
  return { product };
}) satisfies PageServerLoad;
export { shopping as actions } from '#lib/server/bag.ts';

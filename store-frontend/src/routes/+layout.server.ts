import { read } from '#lib/server/api.ts';
import { parseBag } from '#lib/bag.ts';
import type { Shop } from '#lib/catalog.ts';
import type { LayoutServerLoad } from './$types';

export const load = (async ({ cookies }) => {
  return {
    shop: await read<Shop>('shop'),
    count: parseBag(cookies.get('perfumera_bag')).reduce((sum, line) => sum + line.quantity, 0),
    saved: parseBag(cookies.get('perfumera_saved')).map(line => line.id)
  };
}) satisfies LayoutServerLoad;

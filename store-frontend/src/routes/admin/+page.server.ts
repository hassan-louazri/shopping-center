import { error } from '@sveltejs/kit';
import { orderList } from '#lib/server/orders.ts';
import { statusLabels } from '#lib/orders.ts';
import type { PageServerLoad } from './$types';

export const load = (async event => {
  const filter = event.url.searchParams.get('status') || 'OPEN';
  if (filter !== 'OPEN' && !Object.hasOwn(statusLabels, filter)) error(400, 'Invalid order status.');
  return { filter, ...await orderList(event, 'orders?status=' + filter) };
}) satisfies PageServerLoad;

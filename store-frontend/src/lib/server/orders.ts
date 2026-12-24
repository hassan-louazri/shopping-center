import { error, type RequestEvent } from '@sveltejs/kit';
import { validId } from '#lib/bag.ts';
import type { Order } from '#lib/orders.ts';
import { authenticated } from './session.ts';

export async function receipt(event: RequestEvent, id: string): Promise<Order> {
  if (!validId(id)) error(404, 'Order not found.');
  const result = await authenticated(event, 'orders/' + id);
  if (result.status === 404) error(404, 'Order not found.');
  if (!result.ok) error(503, 'Couldn’t load your order. Try again.');
  return result.json();
}

export async function orderList(event: RequestEvent, path: string) {
  const page = Number(event.url.searchParams.get('page'));
  if (!Number.isInteger(page) || page < 0 || page > 10000) error(400, 'Invalid page number.');
  const response = await authenticated(event, path + (path.includes('?') ? '&' : '?') + 'page=' + page);
  if (!response.ok) error(503, 'Couldn’t load the orders. Please retry.');
  return { orders: await response.json() as Order[], page, total: Number(response.headers.get('x-total-count')) };
}

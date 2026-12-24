import type { Contact } from './account.ts';
import type { BasketLine } from './bag.ts';
import type { Shop } from './catalog.ts';

export const statusLabels = {
  PLACED: 'Placed', PREPARING: 'Preparing', READY: 'Ready', COMPLETED: 'Completed', CANCELLED: 'Cancelled'
};
export type Status = keyof typeof statusLabels;
export type Method = 'PICKUP' | 'DELIVERY';
export type ReceiptLine = {
  id: string; name: string; image: string | null; quantity: number; price: number;
};
export type Order = {
  id: string; user: string; products: Record<string, number>; lines: ReceiptLine[] | null;
  method: Method | null; contact: Contact | null; pickup: string | null; currency: string | null;
  subtotal: number | null; shippingCost: number | null; total: number | null;
  status: Status | null; payment: 'DUE' | 'PAID' | 'VOID' | null;
  createdAt: string | null; paidAt: string | null; version: number | null;
};

export function reference(order: Order) {
  return '#' + order.id.slice(-10).toUpperCase();
}

export function orderDate(value: string | null) {
  if (!value) return 'Earlier order';
  return new Intl.DateTimeFormat('en-GB', {
    year: 'numeric', month: 'short', day: 'numeric', timeZone: 'UTC'
  }).format(new Date(value));
}

export function paymentTime(value: string) {
  const when = new Date(value);
  return orderDate(value) + ' at ' + when.toISOString().slice(11, 16) + ' UTC';
}

export function handoff(method: Method | null) {
  if (!method) return 'Legacy order';
  return method === 'PICKUP' ? 'Studio pickup' : 'Home delivery';
}

export function quote(lines: BasketLine[], shop: Shop, method: Method) {
  return {
    method, currency: shop.currency,
    shippingCost: method === 'PICKUP' ? 0 : shop.shipping,
    pickup: method === 'PICKUP' ? shop.pickup : null,
    items: Object.fromEntries(lines.map(({ id, product, quantity }) =>
      [id, { quantity, price: product?.price, name: product?.name }]))
  };
}

export function validRequestId(value = '') {
  return /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/.test(value);
}

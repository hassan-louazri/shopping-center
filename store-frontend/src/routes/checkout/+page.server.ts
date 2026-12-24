import { error, fail, isHttpError, redirect } from '@sveltejs/kit';
import { randomUUID } from 'node:crypto';
import { canOrder, parseBag } from '#lib/bag.ts';
import type { Shop } from '#lib/catalog.ts';
import { contactError, contactFields, field } from '#lib/account.ts';
import { quote, validRequestId, type Order } from '#lib/orders.ts';
import { read } from '#lib/server/api.ts';
import { items } from '#lib/server/bag.ts';
import { authenticated, checkAccount, cookieOptions, profile } from '#lib/server/session.ts';
import type { Actions, PageServerLoad, RequestEvent } from './$types';

function confirmed(event: RequestEvent, id: string): never {
  event.cookies.delete('perfumera_bag', { path: '/' });
  event.cookies.delete('perfumera_checkout', { path: '/' });
  redirect(303, '/orders/' + id + '?placed=1');
}

export const load = (async event => {
  if (!parseBag(event.cookies.get('perfumera_bag')).length) redirect(303, '/bag');
  const user = await profile(event);
  let requestId = event.cookies.get('perfumera_checkout');
  if (requestId && validRequestId(requestId)) {
    // A response may have been lost after the transaction committed, even for the last item in stock.
    const result = await authenticated(event, 'orders/co-' + requestId).catch(cause => {
      if (isHttpError(cause, 403)) accountConflict();
      throw cause;
    });
    if (result.ok) {
      const order: Order = await result.json();
      // A staff account can read another buyer's order but cannot claim it.
      if (order.user !== user.id) accountConflict();
      confirmed(event, order.id);
    }
    if (result.status !== 404) error(503, 'Check your orders before submitting this bag again.');
  } else {
    requestId = randomUUID();
    event.cookies.set('perfumera_checkout', requestId, { ...cookieOptions(event.url), maxAge: 60 * 60 * 24 * 30 });
  }
  const lines = await items(event.cookies);
  if (!canOrder(lines)) redirect(303, '/bag');
  const method = event.url.searchParams.get('method') === 'PICKUP' ? 'PICKUP' : 'DELIVERY';
  // Re-read shop settings on entry even after a long-lived client navigation.
  const [shop, countries] = await Promise.all([read<Shop>('shop'), read<string[]>('shop/countries?delivery=true')]);
  const country = countries.find(name => name.toLowerCase() === user.country?.toLowerCase());
  const outsideArea = !!user.country && !country;
  // Never pair an old address with a newly selected destination.
  const buyer = { ...user, country: country ?? null, address: country ? user.address : null };
  return { user: buyer, outsideArea, requestId, lines, countries, shop, offer: quote(lines, shop, method) };
}) satisfies PageServerLoad;

function accountConflict(): never {
  error(409, 'Sign back in with the original account to check this order, or edit the bag to start a new purchase.');
}

export const actions = {
  default: async event => {
    const form = await event.request.formData();
    const requestId = field(form, 'requestId');
    if (!validRequestId(requestId) || requestId !== event.cookies.get('perfumera_checkout')) redirect(303, '/bag');
    const conflict = await checkAccount(event, form);
    if (conflict) return conflict;
    const method = event.url.searchParams.get('method') === 'PICKUP' ? 'PICKUP' : 'DELIVERY';
    const contact = contactFields(form, method === 'PICKUP');
    const message = contactError(contact, method === 'DELIVERY');
    if (message) return fail(400, { message, contact });
    const [lines, shop] = await Promise.all([items(event.cookies), read<Shop>('shop')]);
    const offer = quote(lines, shop, method);
    if (!canOrder(lines) || field(form, 'offer') !== JSON.stringify(offer)) {
      return fail(409, { message: 'Your checkout changed. Review these details before placing your order.', contact });
    }
    const result = await authenticated(event, 'orders/checkout', {
      method: 'POST', body: JSON.stringify({ ...offer, contact, requestId })
    });
    if (result.status === 409) {
      return fail(409, { message: 'Stock or pricing changed. Review your bag and try again.', contact });
    }
    if (result.status === 400) {
      if (contact.country && !(await read<string[]>('shop/countries?delivery=true')).includes(contact.country)) {
        return fail(400, { message: 'Choose a supported delivery address or select pickup.',
          contact: { ...contact, country: null, address: null } });
      }
      return fail(400, { message: 'Check the order and contact details.', contact });
    }
    if (!result.ok) error(503, 'Couldn’t confirm the order. Check My account before trying again.');
    const order: Order = await result.json();
    confirmed(event, order.id);
  }
} satisfies Actions;

import { error, fail, redirect } from '@sveltejs/kit';
import { validId } from '#lib/bag.ts';
import { receipt } from '#lib/server/orders.ts';
import { authenticated, checkAccount } from '#lib/server/session.ts';
import type { Actions, PageServerLoad } from './$types';

export const load = (async event => ({
  order: await receipt(event, event.params.id), placed: event.url.searchParams.get('placed') === '1'
})) satisfies PageServerLoad;

export const actions = {
  cancel: async event => {
    const id = event.params.id;
    if (!validId(id)) error(404, 'Order not found.');
    const form = await event.request.formData();
    const conflict = await checkAccount(event, form);
    if (conflict) return conflict;
    if (form.get('confirm') !== 'yes') {
      return fail(400, { message: 'Please confirm you want to cancel.' });
    }
    const result = await authenticated(event, 'orders/' + id, { method: 'DELETE' });
    if (result.status === 409) return fail(409, { message: 'The order changed. Check the latest status.' });
    if (!result.ok) return fail(503, { message: 'Couldn’t confirm cancellation. Refresh this page before retrying.' });
    redirect(303, '/orders/' + id);
  }
} satisfies Actions;

import { error, fail, redirect } from '@sveltejs/kit';
import { field } from '#lib/account.ts';
import { validId } from '#lib/bag.ts';
import { receipt } from '#lib/server/orders.ts';
import { authenticated, checkAccount } from '#lib/server/session.ts';
import type { Actions, PageServerLoad } from './$types';

export const load = (async event => ({
  order: await receipt(event, event.params.id)
})) satisfies PageServerLoad;

export const actions = {
  default: async event => {
    const { id } = event.params;
    if (!validId(id)) error(404, 'Order not found.');
    const form = await event.request.formData();
    const conflict = await checkAccount(event, form);
    if (conflict) return conflict;
    const status = field(form, 'status');
    const version = field(form, 'version');
    const cashReceived = field(form, 'cash') === 'yes';
    if (!/^\d+$/.test(version) || !['PREPARING', 'READY', 'COMPLETED', 'CANCELLED'].includes(status)
      || (status === 'CANCELLED' && field(form, 'confirm') !== 'yes') || (status === 'COMPLETED' && !cashReceived)) {
      return fail(400, { message: 'Review the action and confirm before continuing.' });
    }
    const result = await authenticated(event, 'orders/' + id + '/status', {
      method: 'PATCH', body: JSON.stringify({ version: Number(version), status, cashReceived })
    });
    if (result.status === 409) return fail(409, { message: 'This order has changed. Review its latest status before acting.' });
    if (!result.ok) return fail(503, { message: 'Couldn’t confirm the update. Refresh this order before retrying.' });
    redirect(303, '/admin/orders/' + id);
  }
} satisfies Actions;

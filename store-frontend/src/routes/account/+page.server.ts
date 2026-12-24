import { fail, redirect } from '@sveltejs/kit';
import { contactError, contactFields } from '#lib/account.ts';
import { read } from '#lib/server/api.ts';
import { authenticated, checkAccount, profile } from '#lib/server/session.ts';
import { orderList } from '#lib/server/orders.ts';
import type { Actions, PageServerLoad } from './$types';

export const load = (async event => {
  const user = await profile(event);
  const [countries, history] = await Promise.all([
    read<string[]>('shop/countries'), orderList(event, 'users/' + encodeURIComponent(user.id) + '/orders')
  ]);
  return { user, countries, ...history };
}) satisfies PageServerLoad;

export const actions = {
  contact: async event => {
    const form = await event.request.formData();
    const conflict = await checkAccount(event, form);
    if (conflict) return conflict;
    const contact = contactFields(form);
    const message = contactError(contact);
    if (message) return fail(400, { message, contact });
    const result = await authenticated(event, 'users/me/contact', { method: 'PUT', body: JSON.stringify(contact) });
    if (result.status === 400) return fail(400, { message: 'Check your contact details and try again.', contact });
    if (!result.ok) return fail(503, { message: 'Couldn’t confirm your changes. Reload to check your profile.', contact });
    return { saved: true };
  },
  logout: ({ cookies }) => {
    // The checkout ID belongs to the device bag. A lost receipt must survive sign-out.
    cookies.delete('session', { path: '/' });
    redirect(303, '/');
  }
} satisfies Actions;

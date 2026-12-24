import { fail, redirect } from '@sveltejs/kit';
import { contactError, contactFields } from '#lib/account.ts';
import { read } from '#lib/server/api.ts';
import { authenticated, profile } from '#lib/server/session.ts';
import type { Actions, PageServerLoad } from './$types';

export const load = (async event => {
  const user = await profile(event);
  const countries = await read<string[]>('shop/countries');
  return { user, countries };
}) satisfies PageServerLoad;

export const actions = {
  contact: async event => {
    const contact = contactFields(await event.request.formData());
    const message = contactError(contact);
    if (message) return fail(400, { message, contact });
    const result = await authenticated(event, 'users/me/contact', { method: 'PUT', body: JSON.stringify(contact) });
    if (!result.ok) return fail(400, { message: 'Couldn’t save your details. Check the fields and try again.', contact });
    return { saved: true };
  },
  logout: ({ cookies }) => {
    cookies.delete('session', { path: '/' });
    redirect(303, '/');
  }
} satisfies Actions;

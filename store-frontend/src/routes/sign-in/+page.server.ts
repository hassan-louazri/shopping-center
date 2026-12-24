import { fail, redirect } from '@sveltejs/kit';
import { field, contactError, contactFields, destination } from '#lib/account.ts';
import { register, signIn } from '#lib/server/session.ts';
import type { Actions, PageServerLoad } from './$types';

export const load = (({ url }) => ({
  create: url.searchParams.get('create') === '1',
  next: destination(url.searchParams.get('next'))
})) satisfies PageServerLoad;

export const actions = {
  default: async event => {
    const form = await event.request.formData();
    const create = field(form, 'create') === '1';
    const next = destination(field(form, 'next'));
    const mail = field(form, 'mail');
    const password = form.get('password');
    const contact = contactFields(form, true);
    const values = { mail, name: contact.name, phone: contact.phone };
    function invalid(message: string) {
      return fail(400, { message, values, create, next });
    }
    if (!mail || mail.length > 254 || typeof password !== 'string' || !password.trim()) {
      return invalid('Enter your email address and password.');
    }
    if (Buffer.byteLength(password, 'utf8') > 72) return invalid('Your password exceeds 72 UTF-8 bytes. Try a shorter one.');
    if (create) {
      const message = contactError(contact);
      if (message) return invalid(message);
      if (password.length < 8) return invalid('Use at least eight characters for your password.');
      if (!await register({ ...values, password })) {
        return invalid('Check your details. If you have an account, sign in with your original email.');
      }
    }
    if (!await signIn(event, mail, password)) {
      return invalid(create ? 'Your account was created. Please sign in.' : 'Check your email and password and try again.');
    }
    redirect(303, next);
  }
} satisfies Actions;

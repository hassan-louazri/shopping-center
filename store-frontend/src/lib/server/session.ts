import { error, fail, redirect, type RequestEvent } from '@sveltejs/kit';
import { destination, type Profile } from '#lib/account.ts';
import { request } from './api.ts';
import { isLoopback } from './origins.ts';

export function cookieOptions(url: URL) {
  return { httpOnly: true, secure: !isLoopback(url.hostname) || url.protocol === 'https:', path: '/', sameSite: 'lax' as const };
}

export async function signIn(event: RequestEvent, username: string, password: string) {
  const result = await request('/token', { method: 'POST', body: new URLSearchParams({ username, password }) });
  if (result.status === 401 || result.status === 400) return false;
  if (!result.ok) error(503, 'Couldn’t sign you in. Try again in a moment.');
  const { accessToken } = await result.json();
  event.cookies.set('session', accessToken, { ...cookieOptions(event.url), maxAge: 300 });
  return true;
}

export async function register(input: { name: string; phone: string; mail: string; password: string }) {
  const challenge = await request('/api/v1/shop');
  const cookie = challenge.headers.getSetCookie().find(c => c.startsWith('XSRF-TOKEN='))?.split(';')[0];
  if (!challenge.ok || !cookie) error(503, 'Account creation is temporarily unavailable.');
  const result = await request('/api/v1/users?profile=basic', {
    method: 'POST',
    headers: { cookie, 'X-XSRF-TOKEN': cookie.slice('XSRF-TOKEN='.length), 'content-type': 'application/json' },
    body: JSON.stringify(input)
  });
  if (result.status === 400) return false;
  if (!result.ok) error(503, 'We couldn’t confirm registration. Try signing in before registering again.');
  return true;
}

function requireLogin(event: RequestEvent) {
  event.cookies.delete('session', { path: '/' });
  const { pathname, searchParams } = event.url;
  const next = pathname === '/checkout' && searchParams.get('method') === 'PICKUP'
    ? '/checkout?method=PICKUP' : destination(pathname);
  redirect(303, '/sign-in?next=' + encodeURIComponent(next));
}

// Spring authorizes every private request. Only the server forwards the session credential.
export async function authenticated(event: RequestEvent, path: string, init: RequestInit = {}) {
  const token = event.cookies.get('session');
  if (!token || !/^[A-Za-z0-9._-]+$/.test(token)) requireLogin(event);
  const headers = new Headers(init.headers);
  headers.set('authorization', 'Bearer ' + token);
  if (init.body) headers.set('content-type', 'application/json');
  const response = await request('/api/v1/' + path, { ...init, headers });
  if (response.status === 401) requireLogin(event);
  if (response.status === 403) error(403, 'You don’t have access to this page.');
  return response;
}

export async function profile(event: RequestEvent, admin = false): Promise<Profile> {
  const result = await authenticated(event, 'users/me');
  if (result.status === 404) requireLogin(event);
  if (!result.ok) error(503, 'Your account is temporarily unavailable.');
  const user: Profile = await result.json();
  if (admin && user.role !== 'ADMIN') error(403, 'Shop staff only.');
  return user;
}

// Tabs share the session cookie. Reject old forms before echoing data or submitting a write.
export async function checkAccount(event: RequestEvent, form: FormData) {
  if (form.get('account') !== (await profile(event)).id) {
    return fail(409, { accountChanged: true, message: 'Your account changed. Review the current details before continuing.' });
  }
}

import { building, dev } from '$app/env';
import type { Handle, ServerInit } from '@sveltejs/kit/hooks';
import { checkOrigins } from '#lib/server/origins.ts';

export const init: ServerInit = () => {
  if (!dev && !building) checkOrigins(process.env);
};

export const handle: Handle = async ({ event, resolve }) => {
  if (!['GET', 'HEAD', 'OPTIONS'].includes(event.request.method)
      && event.request.headers.get('origin') !== event.url.origin) {
    return new Response('Send this form from the shop.', { status: 403 });
  }
  const response = await resolve(event);
  response.headers.set('cache-control', 'private, no-store');
  response.headers.set('x-content-type-options', 'nosniff');
  response.headers.set('referrer-policy', 'same-origin');
  response.headers.set('permissions-policy', 'camera=(), microphone=(), geolocation=()');
  return response;
};

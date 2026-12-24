import { error } from '@sveltejs/kit';
import type { Product } from '#lib/catalog.ts';

// Internal origin only. Do not forward browser cookies to Spring.
export async function request(path: string, init: RequestInit = {}) {
  const origin = process.env.SHOP_API_URL || 'http://127.0.0.1:8080';
  try {
    return await fetch(origin + path, { ...init, redirect: 'error', signal: init.signal ?? AbortSignal.timeout(10000) });
  } catch {
    error(503, 'The shop is temporarily unavailable. Please try again in a moment.');
  }
}

export async function read<T>(path: string): Promise<T> {
  const response = await request('/api/v1/' + path);
  if (response.status === 404) error(404, 'We couldn’t find that item.');
  if (!response.ok) error(503, 'We couldn’t load the shop. Please try again.');
  return response.json();
}

export async function catalog(params: Record<string, string | boolean | number>) {
  const query = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) query.set(k, String(v));
  const response = await request('/api/v1/products?' + query);
  if (!response.ok) error(503, 'The catalog is temporarily unavailable. Please try again.');
  return { products: await response.json() as Product[], total: Number(response.headers.get('x-total-count')) };
}

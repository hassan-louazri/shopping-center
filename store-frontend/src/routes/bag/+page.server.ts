import { items, shopping } from '#lib/server/bag.ts';
import type { PageServerLoad } from './$types';

export const load = (async ({ cookies }) => ({ lines: await items(cookies, 'bag') })) satisfies PageServerLoad;
export const actions = shopping;

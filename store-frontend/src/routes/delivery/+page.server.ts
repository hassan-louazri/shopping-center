import { read } from '#lib/server/api.ts';
import type { PageServerLoad } from './$types';

export const load = (async () => ({
  countries: await read<string[]>('shop/countries?delivery=true')
})) satisfies PageServerLoad;

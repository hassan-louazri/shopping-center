import { catalog } from '#lib/server/api.ts';
import { filters } from '#lib/catalog.ts';
import type { PageServerLoad } from './$types';

export const load = (async ({ url }) => {
  const criteria = filters(url.searchParams);
  const size = 12;
  return { ...await catalog({ ...criteria, size }), criteria, size };
}) satisfies PageServerLoad;
export { shopping as actions } from '#lib/server/bag.ts';

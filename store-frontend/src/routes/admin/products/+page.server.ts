import { catalog } from '#lib/server/api.ts';
import { filters } from '#lib/catalog.ts';
import type { PageServerLoad } from './$types';

export const load = (async ({ url }) => {
  const { q, page, category } = filters(url.searchParams);
  const size = 20;
  return { ...await catalog({ q, page, category, size, sort: 'name' }), q, page, category, size,
    deleted: url.searchParams.has('deleted') };
}) satisfies PageServerLoad;

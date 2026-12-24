import { profile } from '#lib/server/session.ts';
import type { LayoutServerLoad } from './$types';

export const load = (async event => {
  const staff = await profile(event, true);
  return { operator: staff.name, operatorId: staff.id };
}) satisfies LayoutServerLoad;

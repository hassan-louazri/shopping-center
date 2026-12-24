import { catalog } from '#lib/server/api.ts';

export const load = () => catalog({ size: 4, sort: 'featured' });
export { shopping as actions } from '#lib/server/bag.ts';

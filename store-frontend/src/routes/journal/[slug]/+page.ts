import { error } from '@sveltejs/kit';
import { articles } from '#lib/journal.ts';
import type { PageLoad } from './$types';

export const load = (({ params }) => {
  const article = articles.find(item => item.slug === params.slug);
  if (!article) error(404, 'This story could not be found.');
  return { article };
}) satisfies PageLoad;

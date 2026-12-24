import { enhance } from '$app/forms';

// Each response replaces a whole cookie. Hold a per-list lock through the
// response, then release it before navigation or any additional page loads.
export const shoppingForm = enhance(async ({ action }) => {
  if (!navigator.locks || !Promise.withResolvers) return;
  const key = action.searchParams.has('/save') ? 'saved' : 'bag';
  const acquired = Promise.withResolvers<void>();
  const finished = Promise.withResolvers<void>();
  navigator.locks.request('shop:' + key, () => {
    acquired.resolve();
    return finished.promise;
  }).catch(acquired.reject);
  await acquired.promise;
  return ({ update }) => {
    finished.resolve();
    return update();
  };
});

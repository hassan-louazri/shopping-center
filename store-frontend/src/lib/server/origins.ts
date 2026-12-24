export function isLoopback(host: string) {
  return ['localhost', '127.0.0.1', '[::1]'].includes(host);
}

/** The public origin protects form submissions. Spring receives credentials. */
export function checkOrigins(env: NodeJS.ProcessEnv) {
  if (!env.HOST?.trim()) throw new Error('Set HOST to an explicit bind address.');
  for (const name of ['ORIGIN', 'SHOP_API_URL']) {
    const value = env[name];
    const url = value && URL.parse(value);
    if (!url || url.origin !== value ||
        !(url.protocol === 'https:' || (url.protocol === 'http:' && isLoopback(url.hostname)))) {
      throw new Error('Set ' + name + ' to an HTTPS origin without a path. HTTP is allowed on loopback.');
    }
  }
  if (env.ORIGIN === env.SHOP_API_URL) throw new Error('Set SHOP_API_URL to the separate Spring origin.');
}

// Every scenario can write accounts or orders, including those that never log in as staff.
export function testShop(env: NodeJS.ProcessEnv) {
  const { ORIGIN: baseURL, SPRING_MONGODB_URI: uri, SHOP_API_URL: api } = env;
  if (baseURL !== 'http://127.0.0.1:15173' || api !== 'http://127.0.0.1:18080'
      || !uri || !/^mongodb:\/\/127\.0\.0\.1:27079\/shop_test_[0-9]+\?replicaSet=shop-local$/.test(uri)) {
    throw new Error('Browser tests require the isolated shop. Run ./scripts/check from the repository root.');
  }
  return { baseURL, uri, api };
}

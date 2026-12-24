import { request } from '#lib/server/api.ts';

// No forwarding of actuator details or its cookies to the public origin.
export async function GET() {
  const ready = await request('/actuator/health/readiness', { signal: AbortSignal.timeout(3000) })
    .then(response => response.ok)
    .catch(() => false);
  return new Response(ready ? 'Ready' : 'Unavailable', { status: ready ? 200 : 503 });
}

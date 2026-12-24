import type { Product } from './catalog.ts';

export type Line = { id: string; quantity: number };
export const MAX_LINES = 20;
export const MAX_QUANTITY = 99;

export function validId(id: string) {
  return /^[a-zA-Z0-9_-]{1,64}$/.test(id);
}

// Store IDs and quantities only. Prices and stock are always read from Spring.
export function parseBag(raw = ''): Line[] {
  const result: Line[] = [];
  for (const entry of raw.split(',')) {
    const [id, count, extra] = entry.split(':');
    const quantity = Number(count);
    if (extra !== undefined || !validId(id) || !Number.isInteger(quantity)
      || quantity < 1 || quantity > MAX_QUANTITY || result.some(line => line.id === id)) continue;
    result.push({ id, quantity });
    if (result.length === MAX_LINES) break;
  }
  return result;
}

export function pack(lines: Line[]) {
  return lines.map(({ id, quantity }) => id + ':' + quantity).join(',');
}

export type BasketLine = Line & { product: Product | null };

export function subtotal(lines: BasketLine[]) {
  return lines.reduce((sum, line) => sum + Math.round((line.product?.price ?? 0) * 100) * line.quantity, 0) / 100;
}

export function canOrder(lines: BasketLine[]) {
  return lines.length > 0 && lines.every(line => line.product && line.product.quantity >= line.quantity);
}

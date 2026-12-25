export type Product = {
  id: string;
  name: string;
  category: string | null;
  description: string | null;
  price: number;
  quantity: number;
  image: string | null;
  featured: boolean;
  version: number | null;
};

export type Shop = { currency: string; shipping: number; pickup: string; categories: string[] };

export function money(value: number, currency: string) {
  value = Math.round(value * 100) / 100;
  return new Intl.NumberFormat('en-IE', {
    style: 'currency', currency, minimumFractionDigits: Number.isInteger(value) ? 0 : 2
  }).format(value);
}

// Only the optional bottle heading drives comparisons. Checkout always uses the product price.
export function perfumeDetails({ description, price }: Pick<Product, 'description' | 'price'>) {
  const [heading, notes = ''] = (description ?? '').split(/\r?\n/, 2);
  const match = /^(?:Eau de parfum|Eau de toilette|Eau de cologne|Parfum|Extrait de parfum) · ([1-9]\d{0,3}) ml$/i.exec(heading);
  if (!match) return;
  const ml = Number(match[1]);
  const cents = Math.round(price * 100);
  return { ml, notes: notes.includes(' · ') && notes.length <= 80 ? notes : '',
    per100: Math.round(cents * 100 / ml) / 100 };
}

export const sortOptions = {
  featured: 'Featured', low: 'Price, low to high', high: 'Price, high to low', name: 'Name, A to Z'
};

export function filters(params: URLSearchParams) {
  const sort = params.get('sort') ?? '';
  const page = Number(params.get('page'));
  return {
    q: (params.get('q') ?? '').trim().slice(0, 100),
    category: (params.get('category') ?? '').trim().slice(0, 50),
    available: params.get('available') === 'true',
    sort: Object.hasOwn(sortOptions, sort) ? sort : 'featured',
    page: Number.isInteger(page) && page > 0 && page <= 10000 ? page : 0
  };
}

export function shopUrl(values: Partial<ReturnType<typeof filters>>) {
  const params = new URLSearchParams();
  for (const [k, v] of Object.entries(values)) {
    if (v && !(k === 'sort' && v === 'featured')) params.set(k, String(v));
  }
  return params.size ? '/shop?' + params : '/shop';
}

export function productUrl(id: string) {
  return '/product/' + encodeURIComponent(id);
}

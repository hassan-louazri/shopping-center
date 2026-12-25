import { Decimal128, Long } from 'mongodb';

// Deliberately fictional products. Keep these names, stock counts and prices out of production.
/** @type {[string, string, string, string, number, string, string][]} */
const perfumes = [
  ['layl', 'Layl Oud', 'Woody', '78', 6, 'Oud · Black tea · Cedar',
    'A curl of smoke over strong black tea. Dark oud settles into the dry warmth of cedar.'],
  ['ward', 'Ward Atlas', 'Floral', '58', 10, 'Rose · Pink pepper · Musk',
    'A peppery opening gives way to Damask rose, with the soft, powdery finish of musk.'],
  ['zahr', 'Zahr Neroli', 'Fresh', '42', 4, 'Neroli · Bitter orange · Mint',
    'Bitter orange peel and crushed mint brighten a heart of orange blossom. Inspired by the courtyards of Tunis.'],
  ['dune', 'Ambre Dune', 'Amber', '49.50', 14, 'Amber · Saffron · Vanilla',
    'Bright threads of saffron cut through vanilla and warm amber. A soft scent for the last light of the day.'],
  ['taif', 'Taif Nocturne', 'Floral', '68', 9, 'Rose · Incense · Oud',
    'A velvet rose with a smoky edge. Incense lingers as the flowers fade and a dark wood note emerges.'],
  ['sidr', 'Sidr Wood', 'Woody', '54', 8, 'Cedar · Honey · Vetiver',
    'Dry cedar shavings, a spoonful of honey and the earthy edge of vetiver. A quiet scent with little sweetness.'],
  ['souk', 'Souk des Épices', 'Amber', '56', 5, 'Cardamom · Cinnamon · Benzoin',
    'Freshly split cardamom and cinnamon on a warm resin base. Inspired by the spice stalls of Marrakesh.'],
  ['tanger', 'Tanger Matin', 'Fresh', '39', 7, 'Bergamot · Fig leaf · Sea salt',
    'A sharp citrus opening mellows into green fig leaves and a trace of salt on the breeze.'],
  ['yasmin', 'Yasmin El Nil', 'Floral', '46', 5, 'Jasmine · Rose · White musk',
    'Jasmine in the foreground, a hint of rose behind it. Soft white musk carries the flowers into the evening.'],
  ['sahara', 'Sahara Gold', 'Amber', '65', 18, 'Dates · Orange blossom · Amber',
    'A rich date accord softened by airy orange blossom, with a warm amber finish.'],
  ['bahar', 'Bahar', 'Fresh', '44', 0, 'Lemon · Basil · Sea salt',
    'A fresh green scent with crushed basil, bright lemon zest and a clean, salty finish.'],
  ['jabal', 'Jabal Santal', 'Woody', '62', 11, 'Sandalwood · Sage · Leather',
    'A dry sage opening, creamy sandalwood and a trace of worn leather. Inspired by the paths of the Atlas Mountains.']
];

/** @param {import('mongodb').Db} db */
export async function seed(db) {
  if (!/^(perfumera_dev|shop_test_[0-9]+)$/.test(db.databaseName)) throw new Error('Expected a local demo database');
  /** @type {import('mongodb').Collection<{_id: string}>} */
  const marker = db.collection('demo');
  /** @type {import('mongodb').Collection<{_id: string}>} */
  const catalog = db.collection('products');
  if (await catalog.findOne({}, { projection: { _id: 1 } })
      || await marker.findOne({ _id: 'seeded' })) return;

  const products = perfumes.map(([key, name, category, price, quantity, notes, story], index) => ({
    _id: String(index + 1).padStart(2, '0') + '-' + key, name, category,
    description: 'Eau de parfum · 50 ml\n' + notes + '\n\n' + story,
    image: '/images/' + key + '.webp', price: Decimal128.fromString(price), quantity,
    featured: index < 4, version: Long.ZERO
  }));
  await catalog.insertMany(products);
  await marker.insertOne({ _id: 'seeded' });
  console.log('Added 12 sample perfumes.');
}

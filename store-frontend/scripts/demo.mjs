import { Decimal128, Long } from 'mongodb';

// Deliberately fictional products. Keep these names, stock counts and prices out of production.
const pieces = [
  ['lounge', 'Sora Lounge Chair', 'Furniture', '645', 6,
    'A low, deep seat in toasted amber velvet, framed in solid walnut. Wide arms leave just enough room to rest a book.\n\n78 × 82 × 72 cm · Seat height 38 cm'],
  ['dome', 'Noma Table Lamp', 'Lighting', '165', 10,
    'A glossy cream dome casts a warm circle of light onto a book or bedside table. A matching tapered base keeps the footprint small.\n\nØ 32 × 40 cm · E14 LED bulb sold separately'],
  ['vessel', 'Etta Clay Vessel', 'Décor', '79', 4,
    'A rounded stoneware vessel with a pair of loop handles and a speckled sand finish. Display it alone or with dried stems.\n\nØ 24 × 27 cm · For dry arrangements'],
  ['linen', 'Lino Stripe Cushion', 'Textiles', '49.50', 14,
    'Natural linen, a soft fringed edge and three fine charcoal stripes. Includes a cotton-covered insert and a removable zip cover.\n\n50 × 50 cm · Cold wash cover separately'],
  ['round', 'Toma Side Table', 'Furniture', '225', 9,
    'A round walnut table with a pedestal base and a satin finish. Sized for a reading lamp, a cup and your current book.\n\nØ 42 × 48 cm · Wipe with a soft cloth'],
  ['throw', 'Moss Knit Throw', 'Textiles', '95', 8,
    'A soft olive wool blend with a chunky knit and twisted fringe. Fold it across a bench or keep it close on chilly evenings.\n\n130 × 180 cm · Hand wash cold'],
  ['glass', 'Olive Glass Bowl', 'Décor', '69', 5,
    'Ribbed olive glass with a low pedestal. The fluted sides pick up light from a window and cast a green shadow across the table.\n\nØ 26 × 13 cm · Hand wash'],
  ['stool', 'Koa Oak Stool', 'Furniture', '145', 7,
    'A small solid oak stool with three rounded legs and a gently curved seat. The grain runs through a clear oil finish.\n\nØ 32 × 38 cm · Indoor use'],
  ['paper', 'Yori Paper Lamp', 'Lighting', '105', 5,
    'A fine wire frame and layers of ivory paper diffuse the light into a soft glow. A quiet companion to a brighter task lamp.\n\nØ 30 × 46 cm · E14 LED bulb sold separately'],
  ['tray', 'Miro Walnut Tray', 'Décor', '65', 18,
    'A shallow carved tray for keys, small objects or a pair of cups. The raised edge follows the grain of the wood.\n\n34 × 16 × 3 cm · Wipe clean'],
  ['pitcher', 'Cobalt Pitcher', 'Décor', '85', 0,
    'A curved ceramic pitcher with a deep blue gloss glaze and generous ear handle. Use it at the breakfast table or for a small bunch of flowers.\n\n1.2 L · Hand wash'],
  ['weave', 'Alba Check Runner', 'Textiles', '89', 11,
    'Brick and oat checks woven in cotton, finished with a short fringe. A warm accent for the centre of a long dining table.\n\n40 × 155 cm · Machine wash cold']
];

export async function seed(db) {
  if (!/^shop_(dev|test_[a-z0-9_]+)$/.test(db.databaseName)) throw new Error('Expected a local demo database');
  if (await db.collection('products').findOne({}, { projection: { _id: 1 } })
      || await db.collection('demo').findOne({ _id: 'seeded' })) return;

  const products = pieces.map(([key, name, category, price, quantity, description], index) => ({
    _id: String(index + 1).padStart(2, '0') + '-' + key, name, category, description,
    image: '/images/' + key + '.webp', price: Decimal128.fromString(price), quantity,
    featured: index < 4, version: Long.ZERO
  }));
  await db.collection('products').insertMany(products);
  await db.collection('demo').insertOne({ _id: 'seeded' });
  console.log('Added 12 sample products.');
}

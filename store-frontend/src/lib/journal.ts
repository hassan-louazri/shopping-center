export const articles = [
  {
    slug: 'reading-corner',
    title: 'A corner for reading',
    image: '/images/paper.webp',
    alt: 'Ivory paper lamp on three short feet',
    intro: 'Pull a chair a little away from the wall, turn it towards the light and sit down. Where would your hand naturally put a cup? That’s where the table goes.',
    sections: [
      ['Start with the seat', 'Before ordering a chair, mark out its footprint on the floor with paper. Give the front of it enough room to stretch your legs. Check the space with the door wide open and the curtains drawn. A comfortable corner still has to work with the rest of the room.'],
      ['Put the light on the page', 'Sit with a book open in your lap. Try a shaded lamp just behind one shoulder, angled so that you see a pool of light across both pages without seeing the bulb. A glowing paper lamp across the room keeps the contrast gentle.'],
      ['Give everything a place', 'Measure the height of the chair arm from the floor. A side table close to that height means you can put the book down without leaning. Leave a clear spot for a glass and keep a throw within reach. Try the arrangement for a few evenings before adding anything else.']
    ],
    category: 'Lighting'
  },
  {
    slug: 'living-with-wood',
    title: 'Living with walnut',
    image: '/images/round.webp',
    alt: 'A round walnut side table with a wide pedestal',
    intro: 'Walnut can look almost black in a shaded hall and turn honey brown by a window. Take a small sample through the room before deciding what sits beside it.',
    sections: [
      ['Find a common undertone', 'Lay a sample next to the floor in daylight. If the two woods compete, try a plain woven rug between them. A pale ground gives the legs of a dark chair a clear outline.'],
      ['Repeat one detail', 'A small tray can echo a table on the other side of the room. Match the colour of the grain or the curve of the edge. Either gives the eye something familiar without filling the room with identical finishes.'],
      ['Look after the surface', 'Dust with a soft dry cloth and lift objects instead of sliding them. Blot spills promptly. Use coasters under drinks and keep hot dishes on trivets. Check the maker’s care instructions before using polish or oil, as different finishes need different treatment.']
    ],
    category: 'Furniture'
  },
  {
    slug: 'layering-textiles',
    title: 'Stripes, checks and a plain weave',
    image: '/images/weave.webp',
    alt: 'Rolled rust and cream checked runner with short fringe',
    intro: 'A stripe and a check can share the same room. Start with the colour that appears in both and let it lead the rest of the palette.',
    sections: [
      ['Change the scale', 'On a table with wide checks, try a napkin with a very fine stripe. Step back to the doorway. If both patterns still seem equally busy, replace the smaller one with plain linen.'],
      ['Keep one area quiet', 'A plain cushion or throw gives a bold pattern room to stand out. Look at the texture up close. A soft knit can sit beside a flat woven cover even when both are the same shade.'],
      ['Use the pieces you own', 'Gather your favourite textiles in one spot. Fold each to show a hand-sized swatch. Try them side by side in the morning and again after sunset. The most useful purchase might be a single colour that ties the others together.']
    ],
    category: 'Textiles'
  }
];

export function articleUrl(slug: string) {
  return '/journal/' + slug;
}

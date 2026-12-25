export const articles = [
  {
    slug: 'rose-three-ways',
    title: 'Rose, three ways',
    image: '/images/ward.webp',
    alt: 'A ruby glass perfume bottle with a brass collar',
    intro: 'A rose can smell like crushed petals, warm incense or clean linen. The quickest way to choose between them is to look at the notes that keep the rose company.',
    sections: [
      ['Rose and pink pepper', 'Imagine opening a box of rose petals just as someone cracks a peppercorn. Ward Atlas pairs that bright, dry edge with a softer musk. Start here if you like the scent of flowers in a cool room.'],
      ['Rose and oud', 'For a deeper rose, try Taif Nocturne. Incense and dark wood move the scent away from fresh petals and towards the warmth of a room after sunset. Give the fragrance time to settle before deciding.'],
      ['Rose and jasmine', 'Yasmin El Nil puts jasmine first. Rose adds a little roundness and white musk softens the edges. If you prefer a floral blend to a single flower, compare this one with Ward Atlas on separate paper strips.']
    ],
    category: 'Floral'
  },
  {
    slug: 'choosing-woods',
    title: 'How to choose a woody perfume',
    image: '/images/layl.webp',
    alt: 'A dark amber perfume bottle with a fluted cap',
    intro: 'Start with a familiar smell. Is it the dry edge of a freshly sharpened pencil, the softness of polished wood or a ribbon of smoke in the air?',
    sections: [
      ['For a dry finish', 'Try the cedar and vetiver in Sidr Wood. The honey note rounds out the sharp edges while keeping the dry grain of the wood in focus.'],
      ['For a soft finish', 'Jabal Santal pairs creamy sandalwood with sage. On a strip, notice how the green opening gives way to the warmer leather note.'],
      ['For a smoky finish', 'Layl Oud takes its cue from a glass of strong tea beside a smouldering incense burner. Compare it with Sidr Wood after half an hour. Both feature cedar, but the tea and oud give Layl its darker character.']
    ],
    category: 'Woody'
  },
  {
    slug: 'orange-blossom',
    title: 'Orange blossom in the courtyard',
    image: '/images/zahr.webp',
    alt: 'A green glass perfume bottle with a cream label',
    intro: 'The idea behind Zahr Neroli is a shaded courtyard in Tunis. There is a mint sprig in the glass, a curl of peel on the table and the scent of white flowers in the air.',
    sections: [
      ['The first impression', 'On the first spray, look for the bitter edge of the peel. The mint gives it a cool green lift, like the scent left on your fingers after tearing a leaf.'],
      ['Wait for the flower', 'Come back to the strip once the citrus has softened. The orange blossom is easier to pick out now, somewhere between a white flower and a spoonful of honey.'],
      ['Compare it with the coast', 'Tanger Matin takes a different route from citrus to green. Its fig leaf and salt notes bring out a breezier side of the same fragrance family. Try them side by side and see which one draws you back.']
    ],
    category: 'Fresh'
  }
];

export function articleUrl(slug: string) {
  return '/journal/' + slug;
}

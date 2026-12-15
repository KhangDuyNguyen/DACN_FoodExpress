// Match the catalog asset, never a tenant ID or a mutable display name.
// Only V1 catalog URLs may select a V1 storefront. Historical logo URLs retain
// their original covers for older clients and rollbacks.
const storefronts = new Set([
  'bepviet', 'micom', 'bepnuong', 'nhalau', 'burger', 'bephan', 'sushi', 'tiemngot', 'tracaphe',
])
type Artwork = { cover: string; front?: string }
const artwork: Record<string, Artwork> = {
  'restaurant-16-demo-bep-viet-logo.png': {
    cover: '/catalog/45dff725c9978a2f/restaurant-16-demo-bep-viet-cover.webp',
  },
  'restaurant-17-demo-mi-com-logo.png': {
    cover: '/catalog/066d0f43bf5922b8/restaurant-17-demo-mi-com-cover.webp',
  },
}

export function restaurantArt(logo: string | null, cover?: string | null) {
  const path = logo?.split(/[?#]/)[0].replace(/^https?:\/\/[^/]+/i, '')
  const slug = path?.match(/^\/catalog\/goal3\/([a-z]+)-logo\.png$/)?.[1]
  if (slug && storefronts.has(slug)) {
    const base = '/catalog/goal3/' + slug
    const originalCover = slug === 'bepviet' ? artwork['restaurant-16-demo-bep-viet-logo.png'].cover
      : slug === 'micom' ? artwork['restaurant-17-demo-mi-com-logo.png'].cover : null
    return {
      banner: cover || originalCover || base + '-cover.webp',
      front: base + '-front.webp',
    }
  }
  const file = path?.split('/').at(-1)
  const entry = file ? artwork[file] : undefined
  return {
    banner: cover || entry?.cover || null,
    front: entry?.front || cover || entry?.cover || logo || '/demo-placeholder.svg',
  }
}

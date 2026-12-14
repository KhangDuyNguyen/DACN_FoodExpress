// Match the catalog asset, never a tenant ID or a mutable display name.
// To add approved storefront art, set front to a local WebP path for the matching logo.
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
  const file = logo?.split(/[?#]/)[0].split('/').at(-1)
  const entry = file ? artwork[file] : undefined
  return {
    banner: cover || entry?.cover || null,
    front: entry?.front || cover || entry?.cover || logo || '/demo-placeholder.svg',
  }
}

import { useEffect, useState } from "react"
import { ScrollStory } from "../components/ScrollStory.jsx"
import { CollectionScroll } from "../components/CollectionScroll.jsx"
import { api } from "../lib/api.js"
import { withMeta } from "../lib/productMeta.js"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function Landing() {
  useDocumentTitle("Clarity in Motion")
  const [products, setProducts] = useState([])

  useEffect(() => {
    let cancelled = false
    api
      .getProducts()
      .then((data) => !cancelled && setProducts(data.map(withMeta)))
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [])

  return (
    <>
      <ScrollStory />
      {/* First 6, not the full catalog -- CollectionScroll's pinned
          scroll-jack height is products.length * 90vh, tuned back when
          there were only 3 mock products (270vh). The real catalog grew
          to 9 (V7 migration), which made this section 810vh tall -- so
          long it read as "stuck, won't scroll" rather than a deliberate
          horizontal pan. "Our collection" + a "View all" link to /shop
          was always meant as a teaser, not the whole inventory. */}
      <CollectionScroll products={products.slice(0, 6)} />
    </>
  )
}

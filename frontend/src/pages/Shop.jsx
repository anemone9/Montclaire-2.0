import { useEffect, useState } from "react"
import { ProductCard } from "../components/ProductCard.jsx"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"
import { api } from "../lib/api.js"
import { withMeta } from "../lib/productMeta.js"
import shopBannerVideo from "../../reference/video/shop_product_shorts.mp4"

function FilterIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 14 14" fill="none" aria-hidden="true">
      <path
        d="M2 3.5h10M4.25 7h5.5M6.25 10.5h1.5"
        stroke="currentColor"
        strokeWidth="1.3"
        strokeLinecap="round"
      />
    </svg>
  )
}

function SortIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 14 14" fill="none" aria-hidden="true">
      <path
        d="M4 2.5v9M4 11.5 1.5 9M4 11.5 6.5 9M10 11.5v-9M10 2.5 7.5 5M10 2.5 12.5 5"
        stroke="currentColor"
        strokeWidth="1.3"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}

// Small looping video banner introducing the season's collection — sits
// above the filter row, full-bleed against the page's own side/top
// padding (negative margins cancel it) rather than boxed inside it.
function ShopBanner() {
  return (
    <div className="relative -mx-6 -mt-12 mb-12 h-72 overflow-hidden sm:-mx-12 sm:h-96 lg:h-[480px]">
      <video
        src={shopBannerVideo}
        autoPlay
        muted
        loop
        playsInline
        className="absolute inset-0 h-full w-full object-cover"
      />
      <div className="absolute inset-0 bg-black/45" />
      <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 px-6 text-center text-paper">
        <p className="font-mono text-xs uppercase tracking-[0.32em] sm:text-sm">
          The 2026 Edition
        </p>
        <h2 className="font-serif text-3xl font-normal uppercase tracking-[0.1em] sm:text-5xl">
          New Collection 2026
        </h2>
      </div>
    </div>
  )
}

export function Shop() {
  useDocumentTitle("Shop")
  const [products, setProducts] = useState([])
  const [status, setStatus] = useState("loading")

  useEffect(() => {
    let cancelled = false
    api
      .getProducts()
      .then((data) => {
        if (cancelled) return
        setProducts(data.map(withMeta))
        setStatus("ready")
      })
      .catch(() => !cancelled && setStatus("error"))
    return () => {
      cancelled = true
    }
  }, [])

  return (
    <section className="px-6 pb-24 pt-12 sm:px-12">
      <ShopBanner />
      <div className="flex items-end justify-between gap-8 border-b border-ink/10 pb-4">
        <h1 className="font-serif text-4xl font-normal uppercase tracking-[0.2em] sm:text-5xl">
          Shop
        </h1>
        <div className="flex items-center gap-8">
          <button className="flex items-center gap-2 font-sans text-[11px] uppercase tracking-[0.14em] text-ink-dim transition-colors hover:text-ink">
            <FilterIcon />
            Filter
          </button>
          <button className="flex items-center gap-2 font-sans text-[11px] uppercase tracking-[0.14em] text-ink-dim transition-colors hover:text-ink">
            <SortIcon />
            Sort By
          </button>
        </div>
      </div>

      {status === "error" ? (
        <p className="py-12 text-center font-sans text-sm text-ink-dim">
          Couldn&rsquo;t reach store-app — is it running on :8080?
        </p>
      ) : (
        <>
          <p className="py-4 font-sans text-[11px] uppercase tracking-[0.18em] text-ink-dim">
            {status === "loading" ? "Loading…" : `${products.length} Results`}
          </p>

          <div className="grid gap-6 sm:grid-cols-3">
            {products.map((p) => (
              <ProductCard key={p.id} product={p} />
            ))}
          </div>
        </>
      )}
    </section>
  )
}

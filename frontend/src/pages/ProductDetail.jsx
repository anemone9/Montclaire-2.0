import { useEffect, useState } from "react"
import { Link, useNavigate, useParams } from "react-router-dom"
import { Mark } from "../components/Logo.jsx"
import { api } from "../lib/api.js"
import { withMeta } from "../lib/productMeta.js"
import { formatPrice } from "../lib/format.js"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function ProductDetail() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [product, setProduct] = useState(null)
  const [status, setStatus] = useState("loading")
  const [qty, setQty] = useState(1)
  const [activeIndex, setActiveIndex] = useState(0)
  useDocumentTitle(product?.name ?? "Product")

  useEffect(() => {
    let cancelled = false
    setStatus("loading")
    api
      .getProduct(id)
      .then((data) => {
        if (cancelled) return
        setProduct(withMeta(data))
        setStatus("ready")
      })
      .catch(() => !cancelled && setStatus("error"))
    return () => {
      cancelled = true
    }
  }, [id])

  if (status !== "ready" || !product) {
    return (
      <section className="mx-auto max-w-5xl px-6 py-20 text-center">
        <p className="text-ink-dim">
          {status === "loading" ? "Loading…" : "Product not found."}
        </p>
        <Link to="/shop" className="font-sans text-[11px] uppercase tracking-[0.14em] text-brass">
          Back to shop
        </Link>
      </section>
    )
  }

  const placeOrder = (e) => {
    e.preventDefault()
    navigate(`/checkout?product=${product.id}&qty=${qty}`)
  }

  // Floating studio cutout + wrist shot, same two images ProductCard's
  // hover swap uses — here as selectable thumbnails instead, since a
  // detail page can't rely on hover alone.
  const images = [product.image, product.hoverImage].filter(Boolean)
  const activeImage = images[activeIndex]
  const isFloatingShot = activeIndex === 0

  return (
    <section className="mx-auto grid max-w-5xl gap-12 px-6 py-16 sm:grid-cols-2">
      <div className="flex flex-col gap-3">
        <div className="flex aspect-[6/5] items-center justify-center overflow-hidden bg-surface">
          {activeImage ? (
            isFloatingShot ? (
              <img
                src={activeImage}
                alt={product.name}
                className="h-[70%] w-auto object-contain drop-shadow-[0_32px_28px_rgba(28,27,25,0.3)]"
              />
            ) : (
              <img
                src={activeImage}
                alt=""
                style={{ objectPosition: product.hoverImagePosition ?? "center" }}
                className="h-full w-full object-cover"
              />
            )
          ) : (
            <Mark className="h-40 w-52 text-ink/20" />
          )}
        </div>

        {images.length > 1 && (
          <div className="flex gap-4">
            {images.map((img, i) => (
              <button
                key={i}
                type="button"
                onClick={() => setActiveIndex(i)}
                aria-label={`View ${i === 0 ? "studio" : "wrist"} shot`}
                className={`h-16 w-16 shrink-0 overflow-hidden bg-surface transition-opacity ${
                  i === activeIndex
                    ? "opacity-100 ring-1 ring-ink"
                    : "opacity-55 hover:opacity-85"
                }`}
              >
                <img
                  src={img}
                  alt=""
                  style={i > 0 ? { objectPosition: product.hoverImagePosition ?? "center" } : undefined}
                  className={i === 0 ? "h-full w-full object-contain p-1.5" : "h-full w-full object-cover"}
                />
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="flex flex-col gap-4">
        <p className="font-sans text-[11px] uppercase tracking-[0.14em] text-brass">
          {product.variant}
        </p>
        {/* Serif uppercase, matching Sign in / Our collection — the old
            Syne extended-bold clashed with those once they'd been
            brought in line with each other. */}
        <h1 className="font-serif text-3xl font-normal uppercase tracking-[0.12em] sm:text-4xl">
          {product.name}
        </h1>
        <p className="font-sans text-lg tabular-nums">{formatPrice(product.price)}</p>

        <ul className="flex flex-col gap-2 font-normal text-ink-dim">
          <li>{product.caseSize} case</li>
          <li>{product.material}</li>
          <li>Water resistant to {product.waterResistance}</li>
        </ul>

        <p className="flex items-center gap-2 font-sans text-[11px] text-ink-dim">
          <span className="h-1.5 w-1.5 rounded-full bg-brass" aria-hidden="true" />
          {product.stock <= 5
            ? `Limited availability (${product.stock} remaining)`
            : "In stock"}
        </p>

        <form onSubmit={placeOrder} className="mt-4 flex items-end gap-6">
          <div className="flex flex-col gap-2">
            <span className="font-sans text-[10px] uppercase tracking-[0.14em] text-ink-dim">
              Quantity
            </span>
            {/* Bordered box, height-matched to the Place order button
                next to it — the old underline-only stepper sat visibly
                lower and read as an afterthought beside the solid button. */}
            <div className="flex h-12 items-center gap-4 border border-[#e5e5e5] px-4">
              <button
                type="button"
                onClick={() => setQty((q) => Math.max(1, q - 1))}
                aria-label="Decrease quantity"
                className="font-sans text-sm text-ink-dim transition-colors hover:text-ink"
              >
                &minus;
              </button>
              <span className="w-4 text-center font-sans text-sm tabular-nums">{qty}</span>
              <button
                type="button"
                onClick={() => setQty((q) => Math.min(product.stock, q + 1))}
                aria-label="Increase quantity"
                className="font-sans text-sm text-ink-dim transition-colors hover:text-ink"
              >
                +
              </button>
            </div>
          </div>
          <button
            type="submit"
            className="flex h-12 w-fit items-center justify-center bg-[#1a1a1a] px-6 font-sans text-sm font-normal uppercase tracking-[0.16em] text-[#f9f8f6] transition-opacity hover:opacity-85"
          >
            Place order
          </button>
        </form>
      </div>
    </section>
  )
}

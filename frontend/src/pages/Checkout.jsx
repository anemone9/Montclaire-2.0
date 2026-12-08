import { useEffect, useState } from "react"
import { Link, useNavigate, useSearchParams } from "react-router-dom"
import { api } from "../lib/api.js"
import { formatPrice } from "../lib/format.js"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

// Mirrors store-app's PlaceOrderRequest(productId, quantity, deliveryAddress)
// — the spec's Assumptions rule out a multi-item cart, so an order is
// always exactly one product plus a quantity, picked on the product page.
export function Checkout() {
  const [params] = useSearchParams()
  const productId = params.get("product")
  const qty = Math.max(1, Number(params.get("qty")) || 1)
  const [product, setProduct] = useState(null)
  const [status, setStatus] = useState("loading")
  const [placing, setPlacing] = useState(false)
  const [error, setError] = useState(null)
  const navigate = useNavigate()
  useDocumentTitle("Checkout")

  useEffect(() => {
    if (!productId) {
      setStatus("error")
      return
    }
    let cancelled = false
    api
      .getProduct(productId)
      .then((data) => {
        if (cancelled) return
        setProduct(data)
        setStatus("ready")
      })
      .catch(() => !cancelled && setStatus("error"))
    return () => {
      cancelled = true
    }
  }, [productId])

  if (status !== "ready" || !product) {
    return (
      <section className="mx-auto max-w-5xl px-6 py-20 text-center">
        <p className="text-ink-dim">
          {status === "loading" ? "Loading…" : "No product selected."}
        </p>
        <Link
          to="/shop"
          className="mt-4 inline-block font-sans text-[11px] uppercase tracking-[0.14em] text-brass"
        >
          Browse the collection
        </Link>
      </section>
    )
  }

  const total = product.price * qty

  const placeOrder = async (e) => {
    e.preventDefault()
    setError(null)
    setPlacing(true)
    const deliveryAddress = new FormData(e.target).get("deliveryAddress")
    try {
      const order = await api.placeOrder({ productId: product.id, quantity: qty, deliveryAddress })
      navigate(`/order-confirmation?id=${order.id}`)
    } catch (err) {
      setError(err.message)
      setPlacing(false)
    }
  }

  return (
    <section className="mx-auto max-w-3xl px-6 py-16">
      {/* Page-title rule: serif. */}
      <h1 className="mb-10 font-serif text-4xl font-normal uppercase tracking-[0.16em]">
        Checkout
      </h1>

      <div className="flex items-center justify-between border-y border-ink/10 py-4">
        <div>
          {/* Order-card rule: sans, medium, wide tracking — matches THE
              MERIDIAN on Orders/OrderDetail, not the serif used for a
              product's own page. */}
          <p className="font-sans text-lg font-medium uppercase tracking-[0.08em] text-ink-dim">
            {product.name}
          </p>
          <p className="font-sans text-[11px] text-ink-dim">
            Qty {qty} &middot; {formatPrice(product.price)} each
          </p>
        </div>
        <span className="font-sans tabular-nums">{formatPrice(total)}</span>
      </div>

      <div className="flex items-center justify-between py-6">
        <span className="font-sans text-[11px] uppercase tracking-[0.14em] text-ink-dim">
          Total
        </span>
        <span className="font-sans text-xl tabular-nums">{formatPrice(total)}</span>
      </div>

      <form onSubmit={placeOrder} className="flex flex-col gap-8">
        {/* Delivery above payment — the natural checkout order, and a
            plain-text address needs full width, not a half-width column
            squeezed next to the card number. */}
        <div className="flex flex-col gap-4">
          <span className="font-sans text-[11px] uppercase tracking-[0.16em] text-ink-dim">
            Delivery
          </span>
          <label className="flex flex-col gap-1.5">
            <span className="font-sans text-[10px] uppercase tracking-[0.12em] text-ink-dim">
              Delivery address
            </span>
            <input
              name="deliveryAddress"
              required
              defaultValue="1 Eastern Ave, Camperdown NSW"
              className="border border-ink/20 bg-paper px-3 py-2 font-sans text-sm font-normal text-ink/90 outline-none focus:border-ink"
            />
          </label>
        </div>

        <div className="flex flex-col gap-4">
          <span className="font-sans text-[11px] uppercase tracking-[0.16em] text-ink-dim">
            Payment
          </span>
          <label className="flex flex-col gap-1.5">
            <span className="font-sans text-[10px] uppercase tracking-[0.12em] text-ink-dim">
              Cardholder name
            </span>
            <input
              required
              defaultValue="Alex Morgan"
              className="border border-ink/20 bg-paper px-3 py-2 font-sans text-sm font-normal text-ink/90 outline-none focus:border-ink"
            />
          </label>
          <label className="flex flex-col gap-1.5">
            <span className="font-sans text-[10px] uppercase tracking-[0.12em] text-ink-dim">
              Card number
            </span>
            <input
              required
              defaultValue="4242 4242 4242 4242"
              className="border border-ink/20 bg-paper px-3 py-2 font-sans text-sm font-normal text-ink/90 outline-none focus:border-ink"
            />
          </label>
          <div className="grid grid-cols-2 gap-4">
            <label className="flex flex-col gap-1.5">
              <span className="font-sans text-[10px] uppercase tracking-[0.12em] text-ink-dim">
                Expiry (MM/YY)
              </span>
              <input
                required
                defaultValue="09/29"
                className="border border-ink/20 bg-paper px-3 py-2 font-sans text-sm font-normal text-ink/90 outline-none focus:border-ink"
              />
            </label>
            <label className="flex flex-col gap-1.5">
              <span className="font-sans text-[10px] uppercase tracking-[0.12em] text-ink-dim">
                CVV
              </span>
              <input
                required
                defaultValue="123"
                className="border border-ink/20 bg-paper px-3 py-2 font-sans text-sm font-normal text-ink/90 outline-none focus:border-ink"
              />
            </label>
          </div>
        </div>

        {error && (
          <p className="font-sans text-sm text-ink-dim">
            Couldn&rsquo;t place the order: {error}
          </p>
        )}

        {/* Full-width solid button — the primary action closing out the
            page, not a small outline tucked under one column. */}
        <button
          type="submit"
          disabled={placing}
          className="mt-2 w-full bg-[#1a1a1a] px-6 py-4 font-sans text-sm font-normal uppercase tracking-[0.2em] text-[#f9f8f6] transition-opacity hover:opacity-85 disabled:opacity-50"
        >
          {placing ? "Placing order…" : "Place order"}
        </button>
      </form>
    </section>
  )
}

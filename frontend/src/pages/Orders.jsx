import { useEffect, useState } from "react"
import { Link } from "react-router-dom"
import { Mark } from "../components/Logo.jsx"
import { OrderStepper } from "../components/OrderStepper.jsx"
import { api } from "../lib/api.js"
import { productMetaByName } from "../lib/productMeta.js"
import { formatPrice, formatDate } from "../lib/format.js"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function Orders() {
  useDocumentTitle("Your Orders")
  const [orders, setOrders] = useState([])
  const [status, setStatus] = useState("loading")

  useEffect(() => {
    let cancelled = false
    api
      .getOrders()
      .then((page) => {
        if (cancelled) return
        setOrders(page.content)
        setStatus("ready")
      })
      .catch((err) => {
        if (cancelled) return
        // 401 means "not signed in" -- a known, recoverable state with its
        // own CTA, not the same thing as the server actually being down.
        setStatus(err.status === 401 ? "signed-out" : "error")
      })
    return () => {
      cancelled = true
    }
  }, [])

  const titleBlock = (
    <h1 className="mb-12 font-serif text-4xl font-normal uppercase tracking-[0.2em] sm:text-5xl">
      Your orders
    </h1>
  )

  if (status === "loading") {
    return (
      <section className="mx-auto max-w-4xl px-6 py-16">
        {titleBlock}
        <p className="text-ink-dim">Loading…</p>
      </section>
    )
  }

  if (status === "signed-out") {
    return (
      <section className="mx-auto max-w-4xl px-6 py-16">
        {titleBlock}
        <p className="text-ink-dim">Please sign in to view your order history.</p>
        <Link
          to="/account/signin"
          className="mt-6 inline-block border border-ink/40 px-5 py-2.5 font-serif text-sm font-normal uppercase tracking-[0.12em] text-ink-dim transition-colors hover:border-ink hover:text-ink"
        >
          Sign in
        </Link>
      </section>
    )
  }

  if (status === "error") {
    return (
      <section className="mx-auto max-w-4xl px-6 py-16">
        {titleBlock}
        <p className="text-ink-dim">
          Unable to load your orders at this time. Please try again later.
        </p>
      </section>
    )
  }

  return (
    <section className="mx-auto max-w-4xl px-6 py-16">
      {titleBlock}

      {orders.length === 0 && (
        <p className="text-ink-dim">You have no active orders.</p>
      )}

      <ul className="flex flex-col gap-6">
        {orders.map((order) => {
          const firstItem = order.allocations[0]
          return (
            <li key={order.id} className="border border-ink/10 px-8 py-8">
              {/* Left cluster: bigger image + (id, item, date, total),
                  each line its own step down in visual weight. Right:
                  just View order, top-aligned (items-start on the row) so
                  it lands level with the order id line instead of the
                  image's bottom edge — no status badge anymore, the full
                  stepper below already covers that. */}
              <div className="flex items-start justify-between gap-6">
                <div className="flex items-start gap-6">
                  <div className="flex h-32 w-32 shrink-0 items-center justify-center">
                    {productMetaByName[firstItem?.productName]?.image ? (
                      <img
                        src={productMetaByName[firstItem.productName].image}
                        alt=""
                        className="h-full w-full object-contain"
                      />
                    ) : (
                      <Mark className="h-14 w-16 text-ink/20" />
                    )}
                  </div>
                  <div className="flex flex-col gap-1.5">
                    <Link to={`/orders/${order.id}`} className="font-serif text-2xl font-normal tracking-[0.02em]">
                      ORD-{order.id}
                    </Link>
                    <p className="font-sans text-sm font-medium uppercase tracking-[0.08em] text-ink-dim">
                      {firstItem?.productName}
                    </p>
                    <p className="font-sans text-xs text-ink-dim">{formatDate(order.createdAt)}</p>
                    <span className="mt-1 font-sans text-lg font-medium tabular-nums text-brass">
                      {formatPrice(order.totalAmount)}
                    </span>
                  </div>
                </div>

                <Link
                  to={`/orders/${order.id}`}
                  className="group relative mt-1.5 shrink-0 font-sans text-[11px] uppercase tracking-[0.14em] text-ink-dim hover:text-ink"
                >
                  View order &rarr;
                  <span className="absolute -bottom-1 left-0 h-px w-full origin-left scale-x-0 bg-current transition-transform duration-300 ease-out group-hover:scale-x-100" />
                </Link>
              </div>

              {/* Own row at the bottom of the card, full width this time —
                  the four steps space-between across the whole card
                  instead of bunching up in a capped column. No divider —
                  the whitespace plus the stepper's own dots already read
                  as a clean break without a line on top of it. */}
              <div className="mt-12 w-full">
                <OrderStepper status={order.status} />
              </div>
            </li>
          )
        })}
      </ul>
    </section>
  )
}

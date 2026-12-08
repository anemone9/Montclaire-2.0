import { Link, useSearchParams } from "react-router-dom"
import { Mark } from "../components/Logo.jsx"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function OrderConfirmation() {
  const [params] = useSearchParams()
  const orderId = params.get("id") ?? "ORD-0000"
  useDocumentTitle("Order Confirmed")

  return (
    <section className="mx-auto flex max-w-lg flex-col items-center gap-6 px-6 py-24 text-center">
      <Mark className="h-16 w-20 text-brass" />
      <p className="font-sans text-[11px] uppercase tracking-[0.18em] text-ink-dim">
        Order confirmed
      </p>
      {/* Page-title rule: serif — matches Shop / Your orders / Sign in. */}
      <h1 className="font-serif text-3xl font-normal uppercase tracking-[0.16em]">
        Thank you.
      </h1>
      <p className="text-ink-dim">
        {/* Order ID rule: serif, same as ORD-1042 everywhere else — a
            touch of weight (600, EB Garamond's only bold-ish cut) so it
            doesn't just blend into the surrounding sans sentence. */}
        Your order <span className="font-serif font-semibold text-ink">{orderId}</span> has
        been placed. We&rsquo;ll email you as it moves through payment and
        dispatch.
      </p>
      {/* Solid dark, not outline — matches Place order on Checkout, the
          same primary-action weight for the CTA that closes out the
          purchase flow. */}
      <Link
        to={`/orders/${orderId}`}
        className="mt-2 bg-[#1a1a1a] px-8 py-4 font-sans text-sm font-normal uppercase tracking-[0.16em] text-[#f9f8f6] transition-opacity hover:opacity-85"
      >
        Track order
      </Link>
    </section>
  )
}

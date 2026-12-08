import { orderStatusSteps } from "../lib/mockData.js"

export const STATUS_LABELS = {
  PLACED: "Placed",
  PAYMENT_CONFIRMED: "Paid",
  DISPATCHED: "Dispatched",
  DELIVERED: "Delivered",
  CANCELLED: "Cancelled",
  REFUNDED: "Refunded",
}

// The backend's real OrderStatus has more states than this 4-step display
// tracks (e.g. STOCK_RESERVED, PAYMENT_PENDING, DISPATCHING -- the ones an
// order sits in mid-retry during an outage). Each maps to the milestone it
// has most recently passed, so a retrying order still reads as "Placed",
// not as nothing at all -- orderStatusSteps.indexOf(status) alone returns
// -1 for any of these and lights up zero dots, which looks like the order
// never left the starting line even though it already reserved stock.
const MILESTONE_FOR_STATUS = {
  STOCK_RESERVED: "PLACED",
  PAYMENT_PENDING: "PLACED",
  PAYMENT_FAILED: "PLACED",
  DISPATCHING: "PAYMENT_CONFIRMED",
}

export function OrderStepper({ status }) {
  const terminal = status === "CANCELLED" || status === "REFUNDED"
  const currentIndex = orderStatusSteps.indexOf(MILESTONE_FOR_STATUS[status] ?? status)

  if (terminal) {
    return (
      <div className="font-sans text-[11px] uppercase tracking-[0.14em] text-ink-dim">
        {status === "CANCELLED" ? "Order cancelled" : "Refunded"}
      </div>
    )
  }

  return (
    <ol className="flex items-center">
      {orderStatusSteps.map((step, i) => {
        const done = i <= currentIndex
        // The connector reflects whether the step it leads TO is reached,
        // not the step it leads FROM — otherwise the segment right after
        // the current step (e.g. DISPATCHED→DELIVERED while still
        // DISPATCHED) reads as "done" a step early.
        const lineDone = i < currentIndex
        const isLast = i === orderStatusSteps.length - 1
        return (
          <li key={step} className="flex flex-1 items-center last:flex-none">
            <div className="flex flex-col items-center gap-2">
              <span
                className={`h-2.5 w-2.5 rounded-full ${
                  done ? "bg-brass" : "bg-ink/15"
                }`}
              />
              <span
                className={`font-sans text-[9px] uppercase tracking-[0.1em] ${
                  done ? "text-ink" : "text-ink-dim/50"
                }`}
              >
                {STATUS_LABELS[step]}
              </span>
            </div>
            {!isLast && (
              <span
                className={`mx-2 h-px flex-1 ${lineDone ? "bg-brass" : "bg-ink/8"}`}
              />
            )}
          </li>
        )
      })}
    </ol>
  )
}

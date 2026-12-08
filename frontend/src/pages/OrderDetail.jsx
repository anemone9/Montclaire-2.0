import { useEffect, useState } from "react"
import { useParams } from "react-router-dom"
import { Mark } from "../components/Logo.jsx"
import { OrderStepper } from "../components/OrderStepper.jsx"
import { api } from "../lib/api.js"
import { productMetaByName } from "../lib/productMeta.js"
import { formatPrice, formatDate } from "../lib/format.js"
import {
  getDeliveryStageLabel,
  shouldRefreshOrder,
  startOrderDetailRefresh,
} from "../lib/orderTracking.js"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

// Cancellation is only offered before the order leaves the warehouse —
// once it's DISPATCHING (or later), the customer can no longer self-cancel.
// Mirrors OrderStatus.canCustomerCancel() on the backend exactly, so the
// button doesn't show somewhere the real check would just reject.
const CANCELLABLE_STATUSES = ["PLACED", "STOCK_RESERVED", "PAYMENT_PENDING", "PAYMENT_CONFIRMED", "PAYMENT_FAILED"]

// WarehouseMatchingService (Member A's) splits one order line across
// multiple warehouses when no single one holds the full quantity -- so a
// 6-unit order can arrive as two allocations of the same product (e.g. 3
// from Sydney + 3 from Melbourne). That's a backend fulfillment detail,
// not something the customer ordered twice, so collapse allocations back
// into one row per product before rendering.
function itemsByProduct(allocations) {
  const byProduct = new Map()
  for (const allocation of allocations) {
    const existing = byProduct.get(allocation.productId)
    if (existing) {
      existing.quantity += allocation.quantity
    } else {
      byProduct.set(allocation.productId, {
        productId: allocation.productId,
        productName: allocation.productName,
        quantity: allocation.quantity,
      })
    }
  }
  return [...byProduct.values()]
}

export function OrderDetail() {
  const { id } = useParams()
  const [order, setOrder] = useState(null)
  const [status, setStatus] = useState("loading")
  const [cancelling, setCancelling] = useState(false)
  const [cancelError, setCancelError] = useState(null)
  const orderStatus = order?.status
  const deliveryStatus = order?.deliveryStatus
  const refreshOrder = shouldRefreshOrder({ status: orderStatus, deliveryStatus })
  useDocumentTitle(order ? `Order ORD-${order.id}` : "Order")

  const load = () => {
    setStatus("loading")
    return api
      .getOrder(id)
      .then((data) => {
        setOrder(data)
        setStatus("ready")
      })
      .catch(() => setStatus("error"))
  }

  useEffect(() => {
    let cancelled = false
    api
      .getOrder(id)
      .then((data) => {
        if (cancelled) return
        setOrder(data)
        setStatus("ready")
      })
      .catch(() => !cancelled && setStatus("error"))
    return () => {
      cancelled = true
    }
  }, [id])

  useEffect(() => {
    if (!refreshOrder) return undefined
    return startOrderDetailRefresh({
      orderId: id,
      initialOrder: { status: orderStatus, deliveryStatus },
      getOrder: api.getOrder,
      onOrder: setOrder,
    })
  }, [id, orderStatus, deliveryStatus, refreshOrder])

  const handleCancel = async () => {
    setCancelError(null)
    setCancelling(true)
    try {
      await api.cancelOrder(id)
      await load()
    } catch (err) {
      setCancelError(err.message)
    } finally {
      setCancelling(false)
    }
  }

  if (status !== "ready" || !order) {
    return (
      <section className="mx-auto max-w-2xl px-6 py-16 text-center">
        <p className="text-ink-dim">
          {status === "loading" ? "Loading…" : "Order not found."}
        </p>
      </section>
    )
  }

  const deliveryStageLabel = getDeliveryStageLabel(order.deliveryStatus)

  return (
    <section className="mx-auto max-w-2xl px-6 py-16">
      <div className="relative border border-ink/10 p-10 sm:p-14">
        <Mark className="absolute right-8 top-8 h-10 w-12 text-brass/20 sm:right-10 sm:top-10" />

        <p className="font-sans text-[11px] uppercase tracking-[0.14em] text-brass">
          Order
        </p>
        <h1 className="mt-2 font-serif text-4xl font-normal tracking-[0.02em]">ORD-{order.id}</h1>

        <div className="mt-12 pb-2">
          <OrderStepper status={order.status} />
          {deliveryStageLabel && (
            <p
              role="status"
              aria-live="polite"
              className="mt-5 font-sans text-sm text-ink-dim"
            >
              <span className="mr-2 text-[10px] uppercase tracking-[0.14em]">
                Delivery progress
              </span>
              <span className="font-medium text-ink">{deliveryStageLabel}</span>
            </p>
          )}
        </div>

        <div className="mt-16 divide-y divide-ink/10 border-t border-ink/10 text-sm">
          <div className="flex items-center justify-between py-4">
            <span className="font-sans uppercase tracking-[0.14em] text-ink-dim">
              Placed
            </span>
            <span className="font-sans">{formatDate(order.createdAt)}</span>
          </div>

          {order.deliveryAddress && (
            <div className="flex items-center justify-between py-4">
              <span className="font-sans uppercase tracking-[0.14em] text-ink-dim">
                Delivery
              </span>
              <span className="font-sans">{order.deliveryAddress}</span>
            </div>
          )}

          {itemsByProduct(order.allocations).map((item) => {
            const meta = productMetaByName[item.productName]
            return (
              <div
                key={item.productId}
                className="flex items-center justify-between py-4"
              >
                <span className="font-sans uppercase tracking-[0.14em] text-ink-dim">
                  Item
                </span>
                <span className="flex items-center gap-3 font-sans">
                  <span className="flex h-12 w-12 shrink-0 items-center justify-center">
                    {meta?.image ? (
                      <img
                        src={meta.image}
                        alt=""
                        className="h-full w-full object-contain"
                      />
                    ) : (
                      <Mark className="h-6 w-7 text-ink/20" />
                    )}
                  </span>
                  <span className="font-sans font-medium uppercase tracking-[0.08em]">
                    {item.productName} &times; {item.quantity}
                  </span>
                </span>
              </div>
            )
          })}

          {order.totalAmount !== null && (
            <div className="flex items-center justify-between py-5">
              <span className="font-sans uppercase tracking-[0.14em] text-ink-dim">
                Total
              </span>
              <span className="font-sans text-lg font-medium tabular-nums text-brass">
                {formatPrice(order.totalAmount)}
              </span>
            </div>
          )}
        </div>

        {CANCELLABLE_STATUSES.includes(order.status) && (
          <>
            <button
              type="button"
              onClick={handleCancel}
              disabled={cancelling}
              className="mt-10 border border-ink/40 px-5 py-2.5 font-serif text-sm font-normal uppercase tracking-[0.12em] text-ink-dim transition-colors hover:border-ink hover:text-ink disabled:opacity-50"
            >
              {cancelling ? "Cancelling…" : "Cancel order"}
            </button>
            {cancelError && (
              <p className="mt-3 font-sans text-sm text-ink-dim">
                Couldn&rsquo;t cancel: {cancelError}
              </p>
            )}
          </>
        )}
      </div>
    </section>
  )
}

export const ORDER_REFRESH_INTERVAL_MS = 3000

const DELIVERY_STAGE_LABELS = {
  REQUEST_RECEIVED: "Order received by delivery partner",
  PICKED_UP: "Picked up",
  IN_TRANSIT: "In transit",
  DELIVERED: "Delivered",
  LOST: "Package lost",
}

const REFRESHABLE_ORDER_STATUSES = new Set([
  "PLACED",
  "STOCK_RESERVED",
  "PAYMENT_PENDING",
  "PAYMENT_CONFIRMED",
  "DISPATCHING",
  "DISPATCHED",
])

export function getDeliveryStageLabel(stage) {
  return DELIVERY_STAGE_LABELS[stage] ?? null
}

export function shouldRefreshOrder(order) {
  if (!order) return false
  if (order.status === "CANCELLED" && order.deliveryStatus === "LOST") return true
  return REFRESHABLE_ORDER_STATUSES.has(order.status)
}

export function startOrderDetailRefresh({
  orderId,
  initialOrder,
  getOrder,
  onOrder,
  schedule = setTimeout,
  cancel = clearTimeout,
}) {
  if (!shouldRefreshOrder(initialOrder)) return () => {}

  let stopped = false
  let timerId
  const refresh = async () => {
    let latest
    try {
      latest = await getOrder(orderId)
    } catch (error) {
      if ([401, 403, 404].includes(error?.status)) stopped = true
      if (!stopped) timerId = schedule(refresh, ORDER_REFRESH_INTERVAL_MS)
      return
    }

    if (stopped) return
    onOrder(latest)
    if (shouldRefreshOrder(latest)) {
      timerId = schedule(refresh, ORDER_REFRESH_INTERVAL_MS)
    } else {
      stopped = true
    }
  }

  timerId = schedule(refresh, ORDER_REFRESH_INTERVAL_MS)
  return () => {
    stopped = true
    cancel(timerId)
  }
}

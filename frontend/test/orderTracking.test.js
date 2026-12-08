import assert from "node:assert/strict"
import test from "node:test"
import {
  getDeliveryStageLabel,
  shouldRefreshOrder,
  startOrderDetailRefresh,
} from "../src/lib/orderTracking.js"

test("delivery stage codes map to customer readable labels", () => {
  assert.equal(getDeliveryStageLabel("REQUEST_RECEIVED"), "Order received by delivery partner")
  assert.equal(getDeliveryStageLabel("PICKED_UP"), "Picked up")
  assert.equal(getDeliveryStageLabel("IN_TRANSIT"), "In transit")
  assert.equal(getDeliveryStageLabel("DELIVERED"), "Delivered")
  assert.equal(getDeliveryStageLabel("LOST"), "Package lost")
  assert.equal(getDeliveryStageLabel("UNKNOWN_STAGE"), null)
})

test("order details refresh while a workflow or lost package is still resolving", () => {
  for (const status of [
    "PLACED",
    "STOCK_RESERVED",
    "PAYMENT_PENDING",
    "PAYMENT_CONFIRMED",
    "DISPATCHING",
    "DISPATCHED",
  ]) {
    assert.equal(shouldRefreshOrder({ status }), true, `${status} should refresh`)
  }

  assert.equal(shouldRefreshOrder({ status: "CANCELLED", deliveryStatus: "LOST" }), true)
  assert.equal(shouldRefreshOrder({ status: "CANCELLED" }), false)
  assert.equal(shouldRefreshOrder({ status: "PAYMENT_FAILED" }), false)
  assert.equal(shouldRefreshOrder({ status: "DELIVERED" }), false)
  assert.equal(shouldRefreshOrder({ status: "REFUNDED" }), false)
  assert.equal(shouldRefreshOrder(null), false)
})

test("order detail refresh waits three seconds, updates from the server, and stops when terminal", async () => {
  const timers = []
  const cancelledTimers = []
  const seenOrders = []
  let requests = 0
  const stop = startOrderDetailRefresh({
    orderId: 17,
    initialOrder: { status: "DISPATCHED", deliveryStatus: "REQUEST_RECEIVED" },
    getOrder: async (id) => {
      assert.equal(id, 17)
      requests += 1
      return requests === 1
        ? { status: "DISPATCHED", deliveryStatus: "PICKED_UP" }
        : { status: "DELIVERED", deliveryStatus: "DELIVERED" }
    },
    onOrder: (order) => seenOrders.push(order),
    schedule: (callback, delay) => {
      const timer = { callback, delay, cancelled: false }
      timers.push(timer)
      return timer
    },
    cancel: (timer) => {
      cancelledTimers.push(timer)
    },
  })

  assert.equal(timers.length, 1)
  assert.equal(timers[0].delay, 3000)
  await timers[0].callback()
  assert.equal(seenOrders[0].deliveryStatus, "PICKED_UP")
  assert.equal(timers.length, 2)
  assert.equal(timers[1].delay, 3000)
  await timers[1].callback()
  assert.equal(seenOrders[1].status, "DELIVERED")
  assert.equal(timers.length, 2)
  stop()
  assert.deepEqual(cancelledTimers, [timers[1]])
})

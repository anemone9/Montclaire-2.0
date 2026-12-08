// Thin fetch wrapper for store-app's real API (localhost:8080). Handles the
// two things every call needs that a plain fetch() doesn't do for you:
//  - credentials: "include" -- sends/receives the HttpOnly session cookie
//    (SecurityConfig uses session auth, not a bearer token).
//  - X-CSRF-TOKEN header on every non-GET request -- SecurityConfig enables
//    CSRF protection for all state-changing requests, login included. The
//    token itself comes from GET /api/auth/csrf and rotates on login, so we
//    fetch a fresh one right before each mutating call rather than caching it.
const API_BASE = "http://localhost:8080/api"

async function getCsrfToken() {
  const res = await fetch(`${API_BASE}/auth/csrf`, { credentials: "include" })
  if (!res.ok) throw new Error("Could not reach store-app for a CSRF token")
  const data = await res.json()
  return data.token
}

// Errors carry a `.status` (HTTP code, or 0 when the request never got a
// response at all) so callers can tell "you're not signed in" (401) apart
// from "server-app is actually unreachable" (0) instead of showing the
// same generic message for both. The technical detail (host/port, raw
// network error) only ever goes to console.error -- never into the
// message a page might render, which stays polished on purpose.
async function request(path, { method = "GET", body } = {}) {
  const headers = { "Content-Type": "application/json" }
  if (method !== "GET") {
    headers["X-CSRF-TOKEN"] = await getCsrfToken()
  }

  let res
  try {
    res = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      credentials: "include",
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch (networkError) {
    console.error(`[api] ${method} ${API_BASE}${path} unreachable:`, networkError)
    const error = new Error("Unable to reach the server right now.")
    error.status = 0
    throw error
  }

  if (!res.ok) {
    const problem = await res.json().catch(() => null)
    console.error(`[api] ${method} ${API_BASE}${path} -> ${res.status}`, problem)
    const error = new Error(problem?.message ?? `Request failed (${res.status})`)
    error.status = res.status
    throw error
  }
  if (res.status === 204) return null
  return res.json()
}

export const api = {
  login: (username, password) => request("/auth/login", { method: "POST", body: { username, password } }),
  logout: () => request("/auth/logout", { method: "POST" }),
  currentUser: () => request("/auth/me"),

  getProducts: () => request("/products"),
  getProduct: (id) => request(`/products/${id}`),

  placeOrder: ({ productId, quantity, deliveryAddress }) =>
    request("/orders", { method: "POST", body: { productId, quantity, deliveryAddress } }),
  getOrders: (page = 0, size = 20) => request(`/orders?page=${page}&size=${size}`),
  getOrder: (id) => request(`/orders/${id}`),
  cancelOrder: (id) => request(`/orders/${id}/cancel`, { method: "POST" }),
}

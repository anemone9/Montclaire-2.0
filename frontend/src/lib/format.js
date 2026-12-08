export function formatPrice(amount) {
  return `$${amount.toLocaleString("en-US")}`
}

// "18 Sep, 2026" instead of the raw ISO string stored on orders — reads
// like a shipping confirmation, not a database dump. Accepts both a
// date-only string ("2026-09-18", mock data) and a full ISO instant
// ("2026-10-10T12:34:56.789Z", store-app's real Order.createdAt) — only
// a date-only string needs the local-midnight suffix to avoid shifting a
// day backward/forward in timezones behind/ahead of UTC.
export function formatDate(isoDate) {
  const date = new Date(isoDate.includes("T") ? isoDate : `${isoDate}T00:00:00`)
  const day = date.getDate()
  const month = date.toLocaleDateString("en-US", { month: "short" })
  const year = date.getFullYear()
  return `${day} ${month}, ${year}`
}

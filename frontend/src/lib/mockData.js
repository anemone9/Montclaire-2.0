// Sample data. store-app's /api/products and /api/orders endpoints are
// still TODO stubs (see backend README), so the shop/orders pages run on
// this until those land — swap for real fetch calls at that point.

// Products with real photography so far — a floating cutout for the card's
// resting state, a wrist shot for hover. The rest fall back to the Mark
// placeholder in ProductCard until their own shots exist (see the
// per-series prompt template from chat).
import meridianFloat from "../../reference/other products/classic_meridian/meridian_product.png"
import meridianWrist from "../../reference/other products/classic_meridian/meridian_onwrist.png"
import summitFloat from "../../reference/other products/classic_summit/summit_product.png"
import summitWrist from "../../reference/other products/classic_summit/summit_onwrist.png"
import solsticeFloat from "../../reference/other products/classic_solstice/solstice_product.png"
import solsticeWrist from "../../reference/other products/classic_solstice/solstice_onwrist.png"
import eclipseFloat from "../../reference/other products/noir_eclipse/eclipse.png"
import eclipseWrist from "../../reference/other products/noir_eclipse/eclipse_onwrist.png"
import equinoxFloat from "../../reference/other products/noir_equinox/equinox.png"
import equinoxWrist from "../../reference/other products/noir_equinox/equinox_onwrist.png"
import cascadeFloat from "../../reference/other products/noir_cascade/cascade.png"
import cascadeWrist from "../../reference/other products/noir_cascade/cascade_onwrist.png"
import alpineFloat from "../../reference/other products/blanc_alpine/alpine.png"
import alpineWrist from "../../reference/other products/blanc_alpine/alpine_onwrist.png"
import glacierFloat from "../../reference/other products/blanc_glacier/glacier.png"
import glacierWrist from "../../reference/other products/blanc_glacier/glacier_onwrist.png"
import horizonFloat from "../../reference/other products/blanc_horizon/horizon.png"
import horizonWrist from "../../reference/other products/blanc_horizon/horizon_onwrist.png"

// Three series (shared case finish + hand color), three products each with
// their own dial detail — not nine unrelated one-offs.
export const products = [
  {
    id: "meridian",
    name: "The Meridian",
    variant: "Classic Series",
    price: 1200,
    caseSize: "39mm",
    material: "316L steel, brass indices, sunburst dial",
    waterResistance: "10 bar",
    stock: 6,
    image: meridianFloat,
    hoverImage: meridianWrist,
  },
  {
    id: "summit",
    name: "The Summit",
    variant: "Classic Series",
    price: 1300,
    caseSize: "39mm",
    material: "316L steel, faceted brass indices",
    waterResistance: "10 bar",
    stock: 5,
    image: summitFloat,
    hoverImage: summitWrist,
  },
  {
    id: "solstice",
    name: "The Solstice",
    variant: "Classic Series",
    price: 1450,
    caseSize: "39mm",
    material: "316L steel, brass indices, rose-gold guilloché dial",
    waterResistance: "10 bar",
    stock: 3,
    image: solsticeFloat,
    hoverImage: solsticeWrist,
    // Source wrist shot is 1536×1024 (landscape) cropped into a 4:5
    // (portrait) card — a centered crop loses the watch, which sits in
    // the right third of the frame.
    hoverImagePosition: "78% center",
  },
  {
    id: "eclipse",
    name: "The Eclipse",
    variant: "Noir Series",
    price: 1250,
    caseSize: "39mm",
    material: "316L steel, PVD black coating, fumé dial",
    waterResistance: "10 bar",
    stock: 4,
    image: eclipseFloat,
    hoverImage: eclipseWrist,
  },
  {
    id: "equinox",
    name: "The Equinox",
    variant: "Noir Series",
    price: 1375,
    caseSize: "39mm",
    material: "316L steel, PVD black coating, split polished-skeleton dial",
    waterResistance: "10 bar",
    stock: 8,
    image: equinoxFloat,
    hoverImage: equinoxWrist,
  },
  {
    id: "cascade",
    name: "The Cascade",
    variant: "Noir Series",
    price: 1550,
    caseSize: "39mm",
    material: "316L steel, PVD black coating, tiered wave-textured dial",
    waterResistance: "10 bar",
    stock: 4,
    image: cascadeFloat,
    hoverImage: cascadeWrist,
  },
  {
    id: "alpine",
    name: "The Alpine",
    variant: "Blanc Series",
    price: 1450,
    caseSize: "39mm",
    material: "316L steel, sculpted 3D mountain-relief dial",
    waterResistance: "10 bar",
    stock: 9,
    image: alpineFloat,
    hoverImage: alpineWrist,
  },
  {
    id: "glacier",
    name: "The Glacier",
    variant: "Blanc Series",
    price: 1400,
    caseSize: "39mm",
    material: "316L steel, skeleton dial, ice-blue sub-dial",
    waterResistance: "10 bar",
    stock: 7,
    image: glacierFloat,
    hoverImage: glacierWrist,
  },
  {
    id: "horizon",
    name: "The Horizon",
    variant: "Blanc Series",
    price: 1350,
    caseSize: "39mm",
    material: "316L steel, two-tone horizon-split skeleton dial",
    waterResistance: "10 bar",
    stock: 6,
    image: horizonFloat,
    hoverImage: horizonWrist,
  },
]

export const orderStatusSteps = [
  "PLACED",
  "PAYMENT_CONFIRMED",
  "DISPATCHED",
  "DELIVERED",
]

export const orders = [
  {
    id: "ORD-1042",
    placedAt: "2026-09-18",
    status: "DISPATCHED",
    items: [{ productId: "meridian", qty: 1 }],
    total: 1200,
  },
  {
    id: "ORD-1039",
    placedAt: "2026-09-10",
    status: "DELIVERED",
    items: [{ productId: "alpine", qty: 1 }],
    total: 1250,
  },
]

// store-app's POST /api/orders is still a TODO stub, so Checkout has
// nowhere real to persist a placed order — this mutates the same in-memory
// array Orders/OrderDetail read from, so "Track order" and "Your orders"
// actually see it too. Session-only: a reload resets back to the two
// orders above, same as everything else here until the real API lands.
export function addOrder(order) {
  orders.unshift(order)
}

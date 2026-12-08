// store-app's Product entity only has {id, name, price} -- no columns for
// photography, variant, case specs, etc, since that's presentation detail,
// not something the backend needs to know about. This table supplies that
// detail locally, keyed by the product NAME the real API returns (V7's seed
// migration keeps names in sync with this file on purpose). A name with no
// entry here just falls back to the Mark placeholder in ProductCard/
// ProductDetail, same as it already does for a missing image.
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

export const productMetaByName = {
  "The Meridian": {
    variant: "Classic Series",
    caseSize: "39mm",
    material: "316L steel, brass indices, sunburst dial",
    waterResistance: "10 bar",
    image: meridianFloat,
    hoverImage: meridianWrist,
  },
  "The Summit": {
    variant: "Classic Series",
    caseSize: "39mm",
    material: "316L steel, faceted brass indices",
    waterResistance: "10 bar",
    image: summitFloat,
    hoverImage: summitWrist,
  },
  "The Solstice": {
    variant: "Classic Series",
    caseSize: "39mm",
    material: "316L steel, brass indices, rose-gold guilloché dial",
    waterResistance: "10 bar",
    image: solsticeFloat,
    hoverImage: solsticeWrist,
    hoverImagePosition: "78% center",
  },
  "The Eclipse": {
    variant: "Noir Series",
    caseSize: "39mm",
    material: "316L steel, PVD black coating, fumé dial",
    waterResistance: "10 bar",
    image: eclipseFloat,
    hoverImage: eclipseWrist,
  },
  "The Equinox": {
    variant: "Noir Series",
    caseSize: "39mm",
    material: "316L steel, PVD black coating, split polished-skeleton dial",
    waterResistance: "10 bar",
    image: equinoxFloat,
    hoverImage: equinoxWrist,
  },
  "The Cascade": {
    variant: "Noir Series",
    caseSize: "39mm",
    material: "316L steel, PVD black coating, tiered wave-textured dial",
    waterResistance: "10 bar",
    image: cascadeFloat,
    hoverImage: cascadeWrist,
  },
  "The Alpine": {
    variant: "Blanc Series",
    caseSize: "39mm",
    material: "316L steel, sculpted 3D mountain-relief dial",
    waterResistance: "10 bar",
    image: alpineFloat,
    hoverImage: alpineWrist,
  },
  "The Glacier": {
    variant: "Blanc Series",
    caseSize: "39mm",
    material: "316L steel, skeleton dial, ice-blue sub-dial",
    waterResistance: "10 bar",
    image: glacierFloat,
    hoverImage: glacierWrist,
  },
  "The Horizon": {
    variant: "Blanc Series",
    caseSize: "39mm",
    material: "316L steel, two-tone horizon-split skeleton dial",
    waterResistance: "10 bar",
    image: horizonFloat,
    hoverImage: horizonWrist,
  },
}

// Merges a real {id, name, price, availableQuantity} API product with its
// local presentation metadata -- the shape ProductCard/ProductDetail
// already render, so neither of those components need to know the data
// now comes from two different places.
export function withMeta(product) {
  const meta = productMetaByName[product.name] ?? {}
  return {
    ...product,
    stock: product.availableQuantity,
    ...meta,
  }
}

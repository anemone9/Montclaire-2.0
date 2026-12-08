import { motion } from "framer-motion"
import { Link } from "react-router-dom"
import { Mark } from "./Logo.jsx"
import { formatPrice } from "../lib/format.js"

export function ProductCard({ product }) {
  return (
    <motion.article
      initial={{ opacity: 0, y: 16 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, margin: "-40px" }}
      transition={{ duration: 0.5, ease: "easeOut" }}
      className="group flex flex-col overflow-hidden border border-ink/10 bg-paper"
    >
      {/* Resting state: the watch floats on a plain stage with a drop
          shadow, like real studio product photography. Hover swaps to a
          full-bleed lifestyle shot (wrist-worn) — until a product has both
          images, it just falls back to the Mark placeholder, no hover. */}
      <Link
        to={`/shop/${product.id}`}
        className="relative flex aspect-[4/5] items-center justify-center overflow-hidden bg-surface"
      >
        {product.image ? (
          <>
            <img
              src={product.image}
              alt={product.name}
              className="h-[56%] w-auto object-contain drop-shadow-[0_32px_28px_rgba(28,27,25,0.3)] transition-opacity duration-500 ease-out group-hover:opacity-0"
            />
            {product.hoverImage && (
              <img
                src={product.hoverImage}
                alt=""
                style={{ objectPosition: product.hoverImagePosition ?? "center" }}
                className="absolute inset-0 h-full w-full object-cover opacity-0 transition-opacity duration-500 ease-out group-hover:opacity-100"
              />
            )}
          </>
        ) : (
          <Mark className="h-24 w-28 text-ink/20" />
        )}
      </Link>

      <div className="flex flex-col gap-1 p-6">
        <p className="font-sans text-[10px] uppercase tracking-[0.14em] text-brass">
          {product.variant}
        </p>
        <div className="flex items-baseline justify-between gap-4">
          {/* font-serif uppercase, matching the name treatment on the
              product detail page — Syne's flared strokes (and even DM
              Sans's rounder weight) read as tech/modern next to the
              watch photography and the rest of the now-serif headings. */}
          <Link
            to={`/shop/${product.id}`}
            className="font-serif text-xl font-normal uppercase tracking-[0.06em]"
          >
            {product.name}
          </Link>
          <span className="font-sans text-sm tabular-nums">{formatPrice(product.price)}</span>
        </div>
      </div>

      <div className="flex items-center justify-between border-t border-ink/10 px-6 py-4">
        <span className="font-sans text-[11px] text-ink-dim">
          {product.caseSize} &middot; {product.material}
        </span>
        {/* product.stock is availableQuantity already summed across every
            warehouse (ProductCatalogService.response() on the backend) --
            not any one warehouse's row, so this always reads as the
            total the customer could actually order right now. */}
        {typeof product.stock === "number" && (
          <span
            className={`shrink-0 font-sans text-[11px] uppercase tracking-[0.1em] ${
              product.stock <= 5 ? "text-[#9E2A2B]" : "text-ink-dim"
            }`}
          >
            {product.stock > 0 ? `${product.stock} in stock` : "Out of stock"}
          </span>
        )}
      </div>
    </motion.article>
  )
}

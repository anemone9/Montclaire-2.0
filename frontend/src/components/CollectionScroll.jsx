import { useEffect, useRef, useState } from "react"
import { motion, useMotionValueEvent, useScroll, useTransform } from "framer-motion"
import { Link } from "react-router-dom"
import { ProductCard } from "./ProductCard.jsx"
import { useSetHeaderColor, useSetHeaderSolid, useSetCollectionActive } from "../lib/HeaderTheme.jsx"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function CollectionScroll({ products }) {
  const sectionRef = useRef(null)
  const trackRef = useRef(null)
  const [distance, setDistance] = useState(0)
  // The section's own scroll-jack height, in px -- NOT products.length *
  // some constant (that was tuned by eye against 3 placeholder products
  // and stopped meaning anything once the real catalog made distance
  // grow independently of count/gaps/padding). One viewport's worth of
  // height lets the pin engage, plus exactly `distance` more so scrolling
  // down 1px pans the row 1px -- the natural, bounded pacing regardless
  // of how many cards there are.
  const [sectionHeight, setSectionHeight] = useState(0)
  // Flips true the instant this section's sticky stage engages (its top
  // hits the viewport top) — exactly when ScrollStory's hero has fully
  // scrolled away and this light section takes over. Drives the header
  // out of "transparent, synced to the hero beat" mode and into its
  // normal solid/glass state with dark nav text.
  const [pastHero, setPastHero] = useState(false)

  useEffect(() => {
    const measure = () => {
      if (!trackRef.current) return
      const d = trackRef.current.scrollWidth - trackRef.current.clientWidth
      setDistance(d)
      setSectionHeight(window.innerHeight + d)
    }
    measure()
    window.addEventListener("resize", measure)
    return () => window.removeEventListener("resize", measure)
    // products.length, not [] -- Landing fetches products async, so this
    // mounts with products still [] (trackRef has no cards yet, measures
    // to ~0) well before the real list arrives. Without re-measuring when
    // the count changes, a slow API response left distance/sectionHeight
    // permanently wrong -- the section "froze" instead of panning,
    // depending on nothing but how fast the fetch happened to resolve.
  }, [products.length])

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ["start start", "end end"],
  })

  const x = useTransform(scrollYProgress, [0, 1], [0, -distance])

  useMotionValueEvent(scrollYProgress, "change", (v) => {
    setPastHero((prev) => (prev === v > 0 ? prev : v > 0))
  })

  // Same constant as the closing beat's navFg — the exact color the
  // header should snap back to the instant the user scrolls back up out
  // of this section and into the hero again.
  useSetHeaderColor(pastHero ? "#1A1A1A" : "#F9F8F6")
  useSetHeaderSolid(pastHero)
  useSetCollectionActive(pastHero)
  // Same trigger as the header handoff above — swaps the tab title in
  // and back out as this section scrolls in and out of view. Landing.jsx
  // sets "Clarity in Motion" on mount; this just overrides it while
  // pastHero is true and hands it back once it's false again.
  useDocumentTitle(pastHero ? "Our Collection" : "Clarity in Motion")

  return (
    <section
      id="collection"
      ref={sectionRef}
      // Falls back to a plain 100vh until the first post-mount measure
      // lands (sectionHeight starts at 0, same as distance) -- a brief
      // flash of "not yet pinned" on load, not a wrong final height.
      style={{ height: sectionHeight ? `${sectionHeight}px` : "100vh" }}
    >
      {/* top-24/h-[calc(100vh-6rem)] instead of top-0/h-screen — pins
          below the fixed header (h-24) instead of sticking to the very
          top of the viewport and colliding with it. */}
      {/* justify-start, not justify-center — the card grid's height varies
          (no longer a fixed aspect ratio), so centering it risked pushing
          the heading row above the viewport and clipping it. */}
      <div className="sticky top-24 flex h-[calc(100vh-6rem)] flex-col justify-start overflow-hidden">
        <div className="flex items-end justify-between px-6 pb-6 pt-10 sm:px-12">
          <h2 className="font-serif text-3xl font-normal uppercase tracking-[0.2em] sm:text-4xl">
            Our collection
          </h2>
          <Link
            to="/shop"
            className="group relative font-sans text-sm uppercase tracking-[0.14em] text-ink-dim hover:text-ink"
          >
            View all
            <span className="absolute -bottom-1 left-0 h-px w-full origin-left scale-x-0 bg-current transition-transform duration-300 ease-out group-hover:scale-x-100" />
          </Link>
        </div>

        <motion.div ref={trackRef} style={{ x }} className="flex gap-6 px-6 sm:px-12">
          {products.map((p) => (
            <div key={p.id} className="w-[78vw] shrink-0 sm:w-[26vw]">
              <ProductCard product={p} />
            </div>
          ))}
        </motion.div>
      </div>
    </section>
  )
}

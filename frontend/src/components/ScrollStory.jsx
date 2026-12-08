import { useRef, useState } from "react"
import { motion, useMotionValueEvent, useScroll, useTransform } from "framer-motion"
import { Link } from "react-router-dom"
import { useSetHeaderColor } from "../lib/HeaderTheme.jsx"
import { ScrubVideo } from "./ScrubVideo.jsx"
// AI-generated Montclaire hero shot (black DLC case, brass hands) —
// swap for the Higgsfield/Gemini video clip once it's rendered.
import heroPreview from "../../reference/main watch/mainherowatch.png"
// Same watch, background removed — layered above the title so the
// marquee text reads as running behind the watch, not just under a flat
// rectangular photo.
import heroCutout from "../../reference/main watch/mainwatchfacenobg.png"
// Same watch, five more crops — one per beat that was text-only before,
// each picked to match its copy (wrist shot for "profile", skeleton dial
// for "mechanism", the case's own 316L stamp for "steel", the case/crystal
// edge for "crystal", droplets on the dial for "water").
import profileShot from "../../reference/main watch/wristworn.png"
import mechanismShot from "../../reference/main watch/mainwatchface.png"
import steelShot from "../../reference/main watch/316lsteel.png"
import crystalShot from "../../reference/main watch/steelcase.jpg"
import waterShot from "../../reference/main watch/raindropwatch.png"
// The three series lined up together — closes the story on the full
// catalog, not just the one hero watch every earlier beat features.
import closingShot from "../../reference/collections/collection2026.png"
// Real generated clips for the three beats that have an actual directional
// story to scrub through (see steelSweepLeft below for why "steel" stays a
// static photo instead). Mechanism has two takes rendered from the same
// prompt — went with the 8s one.
import mechanismVideoLong from "../../reference/video/components_assembly_2.mp4"
// eslint-disable-next-line no-unused-vars -- other take, swap back in below if the 8s one stops holding up
import mechanismVideoShort from "../../reference/video/components_assembly.mp4"
import waterVideo from "../../reference/video/water.mp4"
import crystalVideo from "../../reference/video/sapphire.mp4"

// Hooks can't be called a variable number of times inside another
// component's render (one useTransform per character, and the character
// count depends on the text) -- pulled into its own component so each
// character's useTransform is the one and only hook call in ITS render,
// same as any other component, instead of living inside ScrubText's
// .map() callback where the rules of hooks don't allow it.
function ScrubChar({ ch, progress, charStart, charEnd, color }) {
  const opacity = useTransform(progress, [charStart, charEnd], [0.28, 1])
  return (
    <motion.span style={{ opacity, color }}>
      {ch === " " ? " " : ch}
    </motion.span>
  )
}

// Each character eases from a faint tint of the text color up to full
// strength as the viewer scrolls through this beat's own slice of the
// section — no shadow, just opacity tracking scroll position both ways.
function ScrubText({ text, progress, rangeStart, rangeEnd, color, className }) {
  const chars = text.split("")
  return (
    <p className={className}>
      {chars.map((ch, i) => {
        const charStart = rangeStart + (i / chars.length) * (rangeEnd - rangeStart)
        const charEnd = rangeStart + ((i + 1) / chars.length) * (rangeEnd - rangeStart)
        return (
          <ScrubChar
            key={i}
            ch={ch}
            progress={progress}
            charStart={charStart}
            charEnd={charEnd}
            color={color}
          />
        )
      })}
    </p>
  )
}

// Two identical copies scrolling left, looping seamlessly: shifting by
// exactly half the row's width (one copy + its trailing gap) lands back on
// the same visual state, so the loop reset is invisible.
function Marquee({ text, className, opacity = 1 }) {
  return (
    <div
      className="w-full overflow-hidden"
      style={{
        opacity,
        maskImage:
          "linear-gradient(to right, transparent, black 8%, black 92%, transparent)",
        WebkitMaskImage:
          "linear-gradient(to right, transparent, black 8%, black 92%, transparent)",
      }}
    >
      {/* Plain CSS animation (not framer-motion) so hovering anywhere in
          the hero — including the CTA button — can pause it via
          animation-play-state; framer's declarative repeat loop has no
          clean pause/resume. Slow (50s/loop): fast motion here reads as
          rushed, works against the calm/luxury feel. */}
      <div className="flex w-max shrink-0 animate-[marquee-scroll_50s_linear_infinite] group-hover:[animation-play-state:paused] motion-reduce:animate-none">
        {[0, 1].map((i) => (
          <h2
            key={i}
            className={`${className} pr-16 transition-colors duration-500 group-hover:text-[#E5D3B3]`}
          >
            {text}
          </h2>
        ))}
      </div>
    </div>
  )
}

// Colors match the tokens in src/index.css — kept as literal hex here
// because these get read straight into motion-value color interpolation.
const LIGHT = { bg: "#fafaf7", fg: "#1c1b19" }
const DARK = { bg: "#141210", fg: "#f4f1ea" }

// #rrggbb + alpha (0-1) -> #rrggbbaa, for a beat's fg/bg — both always
// plain 6-digit hex, so this is safe without a real color-parsing lib.
function withAlpha(hex, alpha) {
  const a = Math.round(alpha * 255)
    .toString(16)
    .padStart(2, "0")
  return `${hex}${a}`
}

// Placeholder sequence for the Higgsfield cinematic footage (see the 7
// prompts drafted in chat: hero / profile / mechanism / steel / crystal /
// water / closing). Swap `beat.video` in once clips are rendered.
//
// \n in a title is a deliberate line break — at this size, natural wrapping
// puts words in awkward places, so breaks are hand-placed instead of left
// to the browser.
//
// titlePos/subPos are hand-placed rather than derived from a corner/
// opposite-corner rule — a formula reads as symmetric no matter which
// corners it picks. A couple of subPos entries deliberately push the text
// past the frame edge; the sticky stage clips it (overflow-hidden below).
// subPos always sits on the opposite vertical half from titlePos — titles
// can run 2 lines at this size, so a mid-screen sub risks colliding with
// one that grows tall.
const beats = [
  {
    key: "hero",
    ...DARK,
    titlePos: "top-[68%] left-0 items-start text-left",
    titleMaxW: "w-full max-w-none",
    titleSize: "text-8xl leading-[0.9] sm:text-[10rem]",
    title: "Clarity in Motion.",
    marquee: true,
    marqueeOpacity: 0.42,
    noScrub: true,
    subPos: "top-[26%] right-[6%] text-right items-end",
    subSize: "text-2xl sm:text-4xl",
    subFont: "font-serif italic font-normal",
    sub: "L’heure, élevée.",
    caption: "Crafted by French\nwatch connoisseurs.",
    captionGap: "mt-1",
    cta: "Explore collections",
  },
  {
    key: "profile",
    ...DARK,
    image: profileShot,
    titlePos: "top-[12%] right-[6%] text-right items-end",
    title: "A silhouette,\nconsidered.",
    subPos: "bottom-[18%] left-[6%] text-left items-start",
    // Spec (39MM) split from the description line — small-caps/tracked
    // above, the description reads as its own sentence below instead of
    // one run-on line mixing a measurement with a feeling.
    subLabel: "39MM",
    sub: "Brushed and polished by hand.",
  },
  {
    key: "mechanism",
    ...DARK,
    image: mechanismShot,
    video: mechanismVideoLong,
    // Nudges the visible crop right so the title/label block (bottom-left)
    // sits over darker, emptier frame instead of directly on the gear
    // stack — eyeball this against the actual clip and adjust the %s if
    // the framing drifts once you see it play.
    videoPosition: "object-[62%_40%]",
    titlePos: "bottom-[14%] left-[6%] text-left items-start",
    title: "Every gear,\nvisible.",
    // Paired with the title in the same bottom-left block instead of its
    // own top-left slot — that placement used to get cut by the case's
    // top edge and wash out against the moving footage.
    titleLabel: "Swiss quartz solar movement.",
  },
  {
    key: "steel",
    ...DARK,
    image: steelShot,
    titlePos: "top-[14%] left-[6%] text-left items-start",
    title: "316L Stainless\nSteel",
    subPos: "bottom-[16%] right-[6%] text-right items-end",
    sub: "Hypoallergenic. Corrosion-resistant.",
  },
  {
    key: "crystal",
    ...DARK,
    image: crystalShot,
    video: crystalVideo,
    titlePos: "bottom-[12%] right-[6%] text-right items-end",
    title: "Sapphire\nCrystal",
    subPos: "top-[18%] left-[6%] text-left items-start",
    sub: "9 Mohs. Scratch-resistant for life.",
  },
  {
    key: "water",
    ...DARK,
    image: waterShot,
    video: waterVideo,
    titlePos: "top-[14%] left-[6%] text-left items-start",
    title: "10 Bar Water\nResistance",
    subPos: "bottom-[14%] right-[6%] text-right items-end",
    sub: "Rain, wash-up, daily wear.",
  },
  {
    key: "closing",
    ...LIGHT,
    // The header needs a color that stays legible over this beat's own
    // gradient-scrimmed nav band (see the sticky container below) — LIGHT's
    // dark-ink fg is right for the slide's own text, but wrong for that.
    navFg: "#F9F8F6",
    title: "Collection 2026",
    sub: "A watch built to keep.",
    closing: true,
  },
]

// Serif titles read heavier at the same pixel size as the old bold Syne
// ones did, and want room to breathe (looser leading) instead of the tight
// tech-display stack — sized down a step and loosened accordingly.
const DEFAULT_TITLE_SIZE = "text-6xl leading-[1.15] sm:text-7xl"
const RAMP_FRACTION = 0.12
// The character-reveal finishes at this fraction through the beat's own
// slice, well before RAMP_FRACTION's exit fade kicks in — otherwise the
// last few characters are still mid-reveal exactly as the whole beat
// starts fading out, and the text never reads as "finished".
const REVEAL_FRACTION = 0.55
// Video beats finish scrubbing at this fraction of their own slice, well
// before the fade-out ramp starts (see useBeatOpacity's RAMP_FRACTION) —
// otherwise the clip was still mid-scrub exactly as the beat began fading,
// so it visually cut off before finishing. This leaves a real hold on the
// completed last frame before the fade even begins.
const VIDEO_END_FRACTION = 0.75
// Shrinks how much the viewer has to scroll to get through each beat,
// without touching any of the fade/reveal timing above (those are all
// fractions of a beat's own slice, not absolute vh) — 0.7 = 30% less
// scrolling per beat.
const SCROLL_SPEEDUP = 0.7

// Trapezoid opacity for beat i, computed directly as a function of scroll
// progress (not via array interpolation — that path was observed to get
// stuck mid-fade and never reach 0 for beats scrolled past). Fades in over
// the first RAMP_FRACTION of the beat's slice, holds, fades out over the
// last RAMP_FRACTION — except the first beat (already visible at rest, no
// fade-in) and the last (holds through to the very end, nothing follows it).
function useBeatOpacity(progress, index, total) {
  return useTransform(progress, (v) => {
    const start = index / total
    const end = (index + 1) / total
    const ramp = (end - start) * RAMP_FRACTION
    const isFirst = index === 0
    const isLast = index === total - 1

    let fadeIn = 1
    if (!isFirst) {
      if (v <= start) fadeIn = 0
      else if (v >= start + ramp) fadeIn = 1
      else fadeIn = (v - start) / ramp
    }

    let fadeOut = 1
    if (!isLast) {
      if (v <= end - ramp) fadeOut = 1
      else if (v >= end) fadeOut = 0
      else fadeOut = 1 - (v - (end - ramp)) / ramp
    }

    return Math.min(fadeIn, fadeOut)
  })
}

// Same ramp timing as beatOpacityStops, so the background/text color
// finishes blending into the next beat right as its content fades in —
// one continuous scene rather than a set of discrete slides.
function buildColorStops(key) {
  const input = [0]
  const output = [beats[0][key]]

  beats.forEach((b, i) => {
    const start = i / beats.length
    const end = (i + 1) / beats.length
    const ramp = (end - start) * RAMP_FRACTION
    input.push(end - ramp)
    output.push(b[key])
    if (i < beats.length - 1) {
      input.push(end)
      output.push(beats[i + 1][key])
    }
  })

  return { input, output }
}

const BG_STOPS = buildColorStops("bg")
const FG_STOPS = buildColorStops("fg")

function Beat({ beat, index, scrollYProgress }) {
  const opacity = useBeatOpacity(scrollYProgress, index, beats.length)
  const rangeStart = index / beats.length
  const rangeEnd = (index + 1) / beats.length
  // Hooks can't be called conditionally -- this used to live after the
  // `beat.closing` early return below, so the closing beat (which renders
  // and bails out before reaching it) skipped this call while every other
  // beat made it, violating the rules of hooks. Computed unconditionally
  // for every beat now; the closing beat just never reads the result.
  const steelSweepLeft = useTransform(scrollYProgress, [rangeStart, rangeEnd], ["-40%", "140%"])

  if (beat.closing) {
    return (
      <motion.div style={{ opacity }} className="absolute inset-0">
        <img
          src={closingShot}
          alt=""
          className="absolute inset-0 h-full w-full object-cover"
        />
        {/* Faint scrim in the beat's own bg color — just enough to lift
            the small text cluster above the photo without dulling the
            three watches themselves. */}
        <div className="absolute inset-0" style={{ backgroundColor: beat.bg, opacity: 0.32 }} />
        {/* Parked below the watches, on the open tabletop, well clear of
            the bottom edge — not centered over the watches, and not up
            near the logo either. Small and serif throughout (title/
            tagline/CTA) to match the wordmark instead of the display-bold
            treatment every other beat uses. A few px left of dead-center:
            nudge translate-x if it still doesn't sit on the middle
            watch's axis on your screen — can't eyeball that without a
            live render. */}
        <div className="absolute inset-x-0 bottom-0 flex -translate-x-1.5 flex-col items-center gap-2 pb-24 text-center sm:pb-28">
          <h2 className="font-serif text-2xl font-normal uppercase tracking-[0.32em] sm:text-3xl">
            {beat.title}
          </h2>
          <p className="font-serif text-base italic opacity-85 sm:text-lg">
            {beat.sub}
          </p>
          {/* Plain text CTA, not a button — a filled block here read as a
              sticker pasted over the wood grain. Just a thin underline.
              Smaller + wider-tracked than the title so it reads as the
              secondary action, not a second headline. */}
          <Link
            to="/shop"
            className="mt-3 border-b border-current/70 pb-1 font-serif text-xs font-normal uppercase tracking-[0.22em] transition-opacity hover:opacity-70"
          >
            Explore the collection &rarr;
          </Link>
        </div>
      </motion.div>
    )
  }

  // The reveal itself uses a shorter window than the beat's full slice —
  // see REVEAL_FRACTION above.
  const revealEnd = rangeStart + (rangeEnd - rangeStart) * REVEAL_FRACTION
  const videoEnd = rangeStart + (rangeEnd - rangeStart) * VIDEO_END_FRACTION

  return (
    <motion.div style={{ opacity }} className="group absolute inset-0">
      {/* Full-bleed, painted first so the title/sub render on top of it
          instead of being covered by it. */}
      {beat.key === "hero" && (
        <img
          src={heroPreview}
          alt=""
          className="absolute inset-0 h-full w-full object-cover transition-transform duration-[800ms] ease-out group-hover:scale-[1.02]"
        />
      )}

      {/* Single-crop beats (no cutout layer) — a dark scrim keeps the
          title/sub legible over whatever tone the photo happens to be.
          Beats with a real generated clip (mechanism/crystal/water) scrub
          it exactly like the text above scrubs — same rangeStart/rangeEnd
          — everyone else keeps the static crop. */}
      {beat.image && (
        <>
          {beat.video ? (
            <ScrubVideo
              src={beat.video}
              poster={beat.image}
              progress={scrollYProgress}
              rangeStart={rangeStart}
              rangeEnd={videoEnd}
              className={`absolute inset-0 h-full w-full object-cover ${beat.videoPosition ?? ""}`}
            />
          ) : (
            <img
              src={beat.image}
              alt=""
              className="absolute inset-0 h-full w-full object-cover"
            />
          )}
          <div className="absolute inset-0 bg-black/35" />
          {beat.key === "mechanism" && (
            // Extra contrast behind the bottom-left title/label block on
            // top of the base scrim above — the moving footage under it
            // has bright metal passing through, which the flat 35% alone
            // doesn't reliably darken enough to keep serif text legible.
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-0"
              style={{
                background:
                  "linear-gradient(90deg, rgba(0,0,0,0.55) 0%, rgba(0,0,0,0.18) 45%, transparent 65%)",
              }}
            />
          )}
          {beat.key === "steel" && (
            // A tall, narrow ellipse rather than a skewed rectangle — a
            // radial-gradient's edge is a curve by default, which reads
            // as light rolling across a rounded case instead of a flat
            // diagonal band pasted over the photo.
            <motion.div
              aria-hidden="true"
              className="pointer-events-none absolute -inset-y-[30%] w-[45%]"
              style={{
                left: steelSweepLeft,
                background: "radial-gradient(rgba(255,255,255,0.45), transparent 70%)",
                mixBlendMode: "screen",
              }}
            />
          )}
        </>
      )}

      <div
        className={`absolute flex flex-col ${beat.titleMaxW ?? "max-w-[90vw]"} ${beat.titlePos}`}
      >
        {beat.marquee ? (
          <Marquee
            text={beat.title}
            className={`font-display font-bold ${beat.titleSize ?? DEFAULT_TITLE_SIZE}`}
            opacity={beat.marqueeOpacity ?? 1}
          />
        ) : (
          <>
            {beat.titleLabel && (
              <ScrubText
                text={beat.titleLabel}
                progress={scrollYProgress}
                rangeStart={rangeStart}
                rangeEnd={revealEnd}
                color={beat.fg}
                className="mb-2 font-mono text-xs uppercase tracking-[0.28em] sm:mb-3 sm:text-sm"
              />
            )}
            <h2
              className={`whitespace-nowrap font-serif font-normal ${
                beat.titleSize ?? DEFAULT_TITLE_SIZE
              }`}
            >
              {beat.title.split("\n").map((line, i) => (
                <span key={i} className="block">
                  {line}
                </span>
              ))}
            </h2>
          </>
        )}
      </div>

      {/* Cutout, no background — sits above the title so the marquee
          text reads as passing behind the watch instead of under a flat
          rectangular photo. */}
      {beat.key === "hero" && (
        <>
          <img
            src={heroCutout}
            alt=""
            className="absolute inset-0 h-full w-full object-cover transition-transform duration-[800ms] ease-out group-hover:scale-[1.02]"
          />
          {/* Showroom-light glow, not a hard zoom — soft radial wash near
              the crystal, barely-there even at full hover strength. */}
          <div
            className="pointer-events-none absolute inset-0 opacity-0 transition-opacity duration-[800ms] ease-out group-hover:opacity-[0.15]"
            style={{
              background:
                "radial-gradient(circle at 62% 32%, #fff4d6, transparent 55%)",
            }}
          />
        </>
      )}

      {beat.subPos && (
      <div className={`absolute flex max-w-md flex-col ${beat.subPos}`}>
        {beat.subLabel && (
          <ScrubText
            text={beat.subLabel}
            progress={scrollYProgress}
            rangeStart={rangeStart}
            rangeEnd={revealEnd}
            color={beat.fg}
            className="mb-2 font-mono text-xs uppercase tracking-[0.28em] sm:mb-3 sm:text-sm"
          />
        )}
        {beat.sub &&
          (beat.noScrub ? (
            <p
              style={{ color: beat.fg }}
              className={`mr-6 ${beat.subFont ?? "font-serif font-normal"} ${
                beat.subSize ?? "text-4xl sm:text-6xl"
              }`}
            >
              {beat.sub}
            </p>
          ) : (
            <ScrubText
              text={beat.sub}
              progress={scrollYProgress}
              rangeStart={rangeStart}
              rangeEnd={revealEnd}
              color={beat.fg}
              className={`${beat.subFont ?? "font-serif font-normal"} ${
                beat.subSize ?? "text-4xl sm:text-6xl"
              }`}
            />
          ))}
        {beat.caption &&
          (beat.noScrub ? (
            <p
              style={{ color: beat.fg }}
              className={`${
                beat.captionGap ?? "mt-4"
              } mr-6 font-sans text-lg font-semibold uppercase tracking-[0.12em] sm:text-xl`}
            >
              {beat.caption.split("\n").map((line, i) => (
                <span key={i} className="block">
                  {line}
                </span>
              ))}
            </p>
          ) : (
            <ScrubText
              text={beat.caption}
              progress={scrollYProgress}
              rangeStart={rangeStart}
              rangeEnd={revealEnd}
              color={beat.fg}
              className={`${
                beat.captionGap ?? "mt-4"
              } mr-6 font-sans text-lg font-semibold uppercase tracking-[0.12em] sm:text-xl`}
            />
          ))}
        {beat.cta && (
          // A soft light shift on hover, not a hard color-swap fill — a
          // faint champagne wash, the border brightening underneath it,
          // and the label nudging a couple px right with slightly wider
          // tracking. cubic-bezier(0.25,1,0.5,1): eases in with weight,
          // not the linear/ease-default snap a plain "ease" reads as.
          <Link
            to="/shop"
            className="group relative mt-6 mr-6 w-fit border border-[var(--cta-border-idle)] px-8 py-4 font-serif text-base font-normal uppercase tracking-[0.16em] transition-[border-color] duration-500 [transition-timing-function:cubic-bezier(0.25,1,0.5,1)] hover:border-[var(--cta-border-hover)]"
            style={{
              color: beat.fg,
              "--cta-border-idle": withAlpha(beat.fg, 0.2),
              "--cta-border-hover": withAlpha(beat.fg, 0.6),
            }}
          >
            <span
              className="pointer-events-none absolute inset-0 opacity-0 transition-opacity duration-500 [transition-timing-function:cubic-bezier(0.25,1,0.5,1)] group-hover:opacity-100"
              style={{
                background:
                  "linear-gradient(135deg, rgba(212,175,55,0.1), rgba(255,255,255,0.04))",
              }}
            />
            <span className="relative z-10 inline-block tracking-[0.16em] transition-[transform,letter-spacing] duration-500 [transition-timing-function:cubic-bezier(0.25,1,0.5,1)] group-hover:translate-x-[3px] group-hover:tracking-[0.18em]">
              {beat.cta}
            </span>
          </Link>
        )}
      </div>
      )}
    </motion.div>
  )
}

export function ScrollStory() {
  const sectionRef = useRef(null)
  const [beatIndex, setBeatIndex] = useState(0)

  // Extra vh at the end so the closing beat has room to hold still before
  // the sticky stage releases — otherwise the release can happen mid
  // cross-fade and an outgoing beat's text visibly rides off with it.
  // Kept small: this fraction is spread evenly across every beat's own
  // slice (rangeStart/rangeEnd below are computed off beats.length, not
  // this total), so a full extra unit here was making all seven beats
  // ~14% longer to scroll through, not just adding a hold to the last one.
  // The whole thing is then scaled by SCROLL_SPEEDUP so every beat's
  // physical scroll distance shrinks by the same proportion.
  const totalUnits = (beats.length + 0.3) * SCROLL_SPEEDUP

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ["start start", "end end"],
  })

  const backgroundColor = useTransform(scrollYProgress, BG_STOPS.input, BG_STOPS.output)
  const color = useTransform(scrollYProgress, FG_STOPS.input, FG_STOPS.output)

  useMotionValueEvent(scrollYProgress, "change", (v) => {
    const idx = Math.min(beats.length - 1, Math.max(0, Math.floor(v * beats.length)))
    setBeatIndex((prev) => (prev === idx ? prev : idx))
  })

  useSetHeaderColor(beats[beatIndex].navFg ?? beats[beatIndex].fg)

  return (
    <section
      ref={sectionRef}
      className="-mt-24"
      style={{ height: `${totalUnits * 100}vh` }}
    >
      <motion.div
        style={{ backgroundColor, color }}
        className="sticky top-0 h-screen w-full overflow-hidden"
      >
        {/* A permanent dark band behind the nav — every beat now has its
            own photo, and a couple (esp. the light-scrimmed closing shot)
            don't have enough contrast against the header on their own. */}
        <div className="pointer-events-none absolute inset-x-0 top-0 z-10 h-32 bg-gradient-to-b from-black/55 to-transparent" />
        {beats.map((beat, i) => (
          <Beat key={beat.key} beat={beat} index={i} scrollYProgress={scrollYProgress} />
        ))}
      </motion.div>
    </section>
  )
}

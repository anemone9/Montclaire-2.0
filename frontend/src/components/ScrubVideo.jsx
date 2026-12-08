import { useRef } from "react"
import { useMotionValueEvent } from "framer-motion"

// Ties a <video>'s playback position directly to scroll progress within
// [rangeStart, rangeEnd] of the given motion value — scrubs forward and
// backward exactly as the viewer scrolls, like Apple's product pages.
// The video never autoplays; only scroll ever moves it.
export function ScrubVideo({ src, poster, progress, rangeStart, rangeEnd, className }) {
  const videoRef = useRef(null)

  useMotionValueEvent(progress, "change", (v) => {
    const video = videoRef.current
    if (!video || !video.duration) return
    const local = Math.min(1, Math.max(0, (v - rangeStart) / (rangeEnd - rangeStart)))
    video.currentTime = local * video.duration
  })

  return (
    <video
      ref={videoRef}
      src={src}
      poster={poster}
      muted
      playsInline
      preload="auto"
      className={className}
    />
  )
}

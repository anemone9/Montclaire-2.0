const MARK_PATH = [
  "M30 120 Q100 150 170 120",
  "M30 120 L20 132 M170 120 L180 132",
  "M30 120 L65 55 L100 90 L135 55 L170 120",
]

export function Mark({ className = "h-8 w-10" }) {
  return (
    <svg viewBox="0 0 200 160" className={className} aria-hidden="true">
      {MARK_PATH.map((d) => (
        <path
          key={d}
          d={d}
          fill="none"
          stroke="currentColor"
          strokeWidth={4.5}
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      ))}
      <path
        d="M100 90 L100 74"
        fill="none"
        stroke="var(--color-brass)"
        strokeWidth={4.5}
        strokeLinecap="round"
      />
    </svg>
  )
}

export function Logo({ className = "" }) {
  return (
    <span
      className={`font-serif text-xl font-normal tracking-[0.22em] ${className}`}
    >
      MONTCLAIRE
    </span>
  )
}

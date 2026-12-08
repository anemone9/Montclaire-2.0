const LEGAL = ["Privacy", "Terms & Conditions", "Cookie Policy"]

export function Footer() {
  const year = new Date().getFullYear()

  return (
    <footer className="border-t border-ink/10">
      <div className="flex flex-col px-6 sm:px-12">
        <div className="flex flex-col items-center gap-3 border-b border-ink/10 py-6 text-center sm:flex-row sm:justify-between sm:text-left">
          <span className="font-serif text-sm font-normal uppercase tracking-[0.2em]">
            Montclaire
          </span>
          <span className="font-sans text-xs text-ink-dim">hello@montclaire.com</span>
          <span className="font-sans text-xs text-ink-dim">&copy; Montclaire {year}</span>
        </div>

        <div className="flex flex-col items-center gap-4 py-6 sm:flex-row sm:justify-between">
          <div className="flex flex-wrap items-center justify-center gap-6">
            {LEGAL.map((label) => (
              <span
                key={label}
                className="font-sans text-[11px] tracking-[0.02em] text-ink-dim/70"
              >
                {label}
              </span>
            ))}
          </div>
          {/* font-serif, matching the same French tagline's treatment in
              the hero — it was font-sans here, a visible mismatch since
              it's the identical phrase in both places. */}
          <p className="font-serif text-base italic text-ink-dim">
            Clarity in motion. &middot; L&rsquo;heure, &eacute;lev&eacute;e.
          </p>
        </div>
      </div>
    </footer>
  )
}

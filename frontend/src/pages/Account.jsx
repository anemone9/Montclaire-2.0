import { useState } from "react"
import { Link, useNavigate } from "react-router-dom"
import { useAuth } from "../lib/AuthContext.jsx"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function Account() {
  useDocumentTitle("Your Account")
  const { user, status, signOut } = useAuth()
  const navigate = useNavigate()
  const [signingOut, setSigningOut] = useState(false)

  if (status === "loading") {
    return (
      <section className="mx-auto max-w-md px-6 py-24 text-center">
        <p className="text-ink-dim">Loading…</p>
      </section>
    )
  }

  // !signingOut guards this: signOut() flips status to "signed-out"
  // before the navigate() below actually unmounts this page, so without
  // the guard there was a one-render flash of "You're not signed in"
  // here on the way out to "/".
  if (status === "signed-out" && !signingOut) {
    return (
      <section className="mx-auto flex max-w-md flex-col items-center gap-4 px-6 py-24 text-center">
        <p className="text-ink-dim">You&rsquo;re not signed in.</p>
        <Link
          to="/account/signin"
          className="mt-2 bg-[#1a1a1a] px-8 py-4 font-sans text-sm font-normal uppercase tracking-[0.16em] text-[#f9f8f6] transition-opacity hover:opacity-85"
        >
          Sign in
        </Link>
      </section>
    )
  }

  const handleSignOut = async () => {
    setSigningOut(true)
    // Navigate first, then clear the session in the background -- by the
    // time signOut() flips status to "signed-out", this page is already
    // unmounted and never renders the "not signed in" branch at all.
    navigate("/")
    await signOut()
  }

  return (
    <section className="mx-auto flex max-w-md flex-col gap-10 px-6 py-24">
      <div className="text-center">
        <p className="font-sans text-sm uppercase tracking-[0.18em] text-ink-dim">
          Account
        </p>
        {/* leading-[1.4]: a long name wraps to 2 lines here (uppercase +
            wide tracking eats width fast) — tight default line-height let
            the wrapped line's descenders brush the divider below it. */}
        <h1 className="font-serif text-4xl font-normal uppercase leading-[1.4] tracking-[0.2em] sm:text-5xl">
          Hi, {user.fullName ?? user.username}.
        </h1>
      </div>

      <div className="flex flex-col gap-4 border-y border-ink/10 py-8">
        <div className="flex items-center justify-between">
          <span className="font-sans text-xs uppercase tracking-[0.12em] text-ink-dim">
            Username
          </span>
          <span className="font-sans text-sm">{user.username}</span>
        </div>
        <div className="flex items-center justify-between">
          <span className="font-sans text-xs uppercase tracking-[0.12em] text-ink-dim">
            Email
          </span>
          <span className="font-sans text-sm">{user.email}</span>
        </div>
      </div>

      <Link
        to="/orders"
        className="group relative mx-auto w-fit font-sans text-[11px] uppercase tracking-[0.14em] text-ink-dim transition-colors hover:text-brass"
      >
        View your orders &rarr;
        <span className="absolute -bottom-1 left-0 h-px w-full origin-left scale-x-0 bg-current transition-transform duration-300 ease-out group-hover:scale-x-100" />
      </Link>

      <button
        type="button"
        onClick={handleSignOut}
        disabled={signingOut}
        className="border border-ink/40 px-5 py-2.5 font-serif text-sm font-normal uppercase tracking-[0.12em] text-ink-dim transition-colors hover:border-ink hover:text-ink disabled:opacity-50"
      >
        {signingOut ? "Signing out…" : "Sign out"}
      </button>
    </section>
  )
}

import { useEffect, useRef, useState } from "react"
import { Link, NavLink, useLocation } from "react-router-dom"
import { Logo } from "./Logo.jsx"
import { useHeaderTheme } from "../lib/HeaderTheme.jsx"
import { useAuth } from "../lib/AuthContext.jsx"

function MenuIcon({ open }) {
  return (
    <svg width="20" height="20" viewBox="0 0 20 20" fill="none" aria-hidden="true">
      {open ? (
        <path
          d="M4 4l12 12M16 4 4 16"
          stroke="currentColor"
          strokeWidth="1.4"
          strokeLinecap="round"
        />
      ) : (
        <path
          d="M2 5h16M2 10h16M2 15h16"
          stroke="currentColor"
          strokeWidth="1.4"
          strokeLinecap="round"
        />
      )}
    </svg>
  )
}

// Active page gets a real color change (brass), not just a brighter
// opacity of the same color — opacity alone read as "hover" not "you are
// here". Inactive links stay dim (70%) against the header's live theme
// color until hovered.
// font-sans, not font-serif — under the 2-font system, serif is reserved
// for the wordmark/page titles/order IDs/product names/primary CTAs; nav
// chrome belongs with the rest of the UI in sans.
// forceActive overrides NavLink's own route-based isActive — needed for
// "Collection", which is an anchor into the landing page rather than a
// real route, so it can't tell on its own that its section is on screen.
function NavItem({ to, children, forceActive, onClick, size = "text-xs", className = "" }) {
  return (
    <NavLink
      to={to}
      onClick={onClick}
      className={({ isActive }) => {
        const active = forceActive ?? isActive
        // self-start: without it, a NavLink stacked in a flex-col (the
        // mobile menu) stretches to the container's full width by
        // default — and the underline span below, sized to ITS parent,
        // then ran edge-to-edge instead of hugging the word.
        return `group relative w-fit self-start font-sans ${size} font-normal uppercase tracking-[0.14em] transition-[color,opacity] duration-300 ${
          active ? "text-brass opacity-100" : "text-current opacity-70 hover:opacity-100"
        } ${className}`
      }}
    >
      {children}
      {/* Sweeps out from the center, not from the left edge — a champagne
          hairline rather than the inherited theme color. */}
      <span className="absolute -bottom-1 left-1/2 h-px w-full origin-center -translate-x-1/2 scale-x-0 bg-[#D4AF37] transition-transform duration-[400ms] ease-out group-hover:scale-x-100" />
    </NavLink>
  )
}

// Desktop-only. Label always reads "Account" — a name of random length
// next to COLLECTION/ORDERS would shove the nav around on every login,
// and spelling out "Hi, <name>" up here reads as mass-market next to
// luxury nav chrome that's otherwise just short, fixed-width labels.
// Signed in, the same label becomes a dropdown trigger instead of a
// direct link, so sign-out is one click from anywhere, not just /account.
function AccountMenu({ solid }) {
  const { user, status, signOut } = useAuth()
  const [open, setOpen] = useState(false)
  // Measured from the trigger itself (getBoundingClientRect), not CSS
  // right:0 against some ancestor — "right:0 against <nav>" lined up with
  // the whole Collection/Orders/Account ROW's right edge, which only
  // equals Account's own right edge if nothing else in that row has any
  // width, so the panel ended up spanning back under Collection/Orders
  // instead of hanging directly off the word "Account".
  const [menuPos, setMenuPos] = useState(null)
  const triggerRef = useRef(null)
  const menuRef = useRef(null)
  const location = useLocation()

  useEffect(() => {
    setOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (!open) return
    const onClickAway = (e) => {
      if (triggerRef.current?.contains(e.target)) return
      if (menuRef.current?.contains(e.target)) return
      setOpen(false)
    }
    document.addEventListener("mousedown", onClickAway)
    return () => document.removeEventListener("mousedown", onClickAway)
  }, [open])

  if (status !== "signed-in") {
    return <NavItem to="/account/signin">Account</NavItem>
  }

  const toggleOpen = () => {
    if (!open && triggerRef.current) {
      const rect = triggerRef.current.getBoundingClientRect()
      setMenuPos({ top: rect.bottom + 16, right: window.innerWidth - rect.right })
    }
    setOpen((v) => !v)
  }

  // Full contrast by default (text-current, no opacity dimming) — only
  // the hover color says "this is clickable". Base has no hover color of
  // its own (Tailwind can't reliably pick a winner between two hover:text
  // utilities on one element), so each item appends its own below —
  // brass for navigation, muted burgundy for Sign Out.
  const itemClass =
    "block px-5 py-3.5 font-sans text-xs font-normal uppercase tracking-[0.12em] text-current transition-colors hover:bg-current/5"

  // No wrapping <div> around the trigger — a div there (even with
  // self-start) still sat off its NavLink siblings' baseline, because the
  // div, not the <a> inside it, was the actual flex child of <nav>. This
  // <a> is a direct flex child, literally NavItem's inactive-state
  // markup, so there's nothing left to differ.
  return (
    <>
      <a
        ref={triggerRef}
        href="#"
        onClick={(e) => {
          e.preventDefault()
          toggleOpen()
        }}
        aria-expanded={open}
        aria-haspopup="menu"
        className="group relative w-fit self-start font-sans text-xs font-normal uppercase tracking-[0.14em] transition-[color,opacity] duration-300 text-current opacity-70 hover:opacity-100"
      >
        Account
        <span className="absolute -bottom-1 left-1/2 h-px w-full origin-center -translate-x-1/2 scale-x-0 bg-[#D4AF37] transition-transform duration-[400ms] ease-out group-hover:scale-x-100" />
      </a>

      {open && menuPos && (
        <div
          ref={menuRef}
          role="menu"
          style={{ position: "fixed", top: menuPos.top, right: menuPos.right }}
          className={`z-30 w-56 border shadow-lg ${
            solid ? "border-ink/5 bg-paper text-ink" : "border-white/5 bg-[#141210] text-[#f4f1ea]"
          }`}
        >
          {/* Greeting is a label, not an action — smaller and visibly
              dimmer than the items below so it doesn't read as a 4th
              clickable row. font-serif matches the Account page's own
              "Hi, <name>." heading, not the sans used for the actions
              below. */}
          <p className="border-b border-current/5 px-5 py-4 font-serif text-[11px] uppercase tracking-[0.12em] text-current opacity-50">
            Hi, {user.fullName ?? user.username}
          </p>
          <Link to="/account" className={`${itemClass} hover:text-brass`}>
            Personal Details
          </Link>
          <Link to="/orders" className={`${itemClass} hover:text-brass`}>
            Order History
          </Link>
          {/* Muted burgundy on hover, not red — enough to read as the
              "exit" action without the alarm-red of an error state. */}
          <button
            type="button"
            onClick={() => {
              setOpen(false)
              signOut()
            }}
            className={`${itemClass} w-full border-t border-current/5 text-left hover:text-[#9E2A2B]`}
          >
            Sign Out
          </button>
        </div>
      )}
    </>
  )
}

export function Header() {
  const { color, solid, collectionActive } = useHeaderTheme()
  const { status, signOut } = useAuth()
  const accountTo = status === "signed-in" ? "/account" : "/account/signin"
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()

  // Closes the mobile menu on every navigation (including clicking
  // "Collection", which is a same-page hash change, not a path change —
  // location.hash is watched too so that still closes it).
  useEffect(() => {
    setMenuOpen(false)
  }, [location.pathname, location.hash])

  return (
    <header
      style={{ color }}
      // grid-cols-[1fr_auto_1fr], not flex justify-between + an
      // absolutely-centered logo: that centered the wordmark against the
      // full header width (mathematically correct), but Collection/
      // Orders/Account (3 words) on the left vs just Shop Now (1 word) on
      // the right are different widths, so the "exact center of the
      // page" point read as visually off-center against its own unequal
      // flanking content. Equal 1fr side columns keep the center column
      // optically balanced regardless of how much is in each side.
      className={`fixed top-0 left-0 z-20 grid h-24 w-full grid-cols-[1fr_auto_1fr] items-start px-8 pt-8 transition-[background-color,backdrop-filter,color] duration-300 sm:px-12 ${
        solid ? "bg-paper/85 backdrop-blur-[12px]" : "bg-transparent"
      }`}
    >
      <div className="flex items-start">
        {/* md, not sm — sm (640px) left too little room next to the
            centered wordmark and the two would visibly collide before the
            nav ever hid. */}
        <nav className="hidden items-center gap-8 lg:flex">
          {/* Not a real route — an anchor into the landing page's
              #collection section — active state comes from
              CollectionScroll's own scroll position (collectionActive),
              not NavLink's route matching. */}
          <NavItem to="/#collection" forceActive={collectionActive}>
            Collection
          </NavItem>
          <NavItem to="/orders">Orders</NavItem>
          <AccountMenu solid={solid} />
        </nav>

        <button
          type="button"
          onClick={() => setMenuOpen((v) => !v)}
          aria-label={menuOpen ? "Close menu" : "Open menu"}
          aria-expanded={menuOpen}
          className="lg:hidden"
        >
          <MenuIcon open={menuOpen} />
        </button>
      </div>

      <NavLink to="/" aria-label="Montclaire home" className="justify-self-center">
        <Logo />
      </NavLink>

      <div className="flex justify-end">
        {/* Hidden, not just visually — while the menu's open it's already
            listed as a button at the bottom of the dropdown; keeping it
            up here too just cluttered the corner next to the close icon. */}
        <NavItem to="/shop" className={menuOpen ? "invisible lg:visible" : ""}>
          Shop Now
        </NavItem>
      </div>

      {/* Solid either way (never translucent over hero photography), but
          which solid depends on the page underneath — dark panel on the
          dark hero, paper panel everywhere else — instead of a fixed
          white block that stayed jarringly bright over a moody photo. */}
      {menuOpen && (
        <div
          className={`absolute inset-x-0 top-24 flex flex-col gap-9 border-t px-8 py-10 shadow-lg lg:hidden ${
            solid ? "border-ink/10 bg-paper text-ink" : "border-white/10 bg-[#141210] text-[#f4f1ea]"
          }`}
        >
          <NavItem to="/#collection" forceActive={collectionActive} size="text-xl">
            Collection
          </NavItem>
          <NavItem to="/orders" size="text-xl">
            Orders
          </NavItem>
          <NavItem to={accountTo} size="text-xl">
            Account
          </NavItem>
          {status === "signed-in" && (
            <>
              {/* A full-width hairline, not a border on the button itself
                  (which is only as wide as its own text) — reads as "Sign
                  Out is its own group" the way the gap-9 above alone
                  didn't distinguish it from Collection/Orders/Account. */}
              <div className={`-my-4 border-t ${solid ? "border-ink/10" : "border-white/10"}`} />
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false)
                  signOut()
                }}
                className="w-fit self-start font-sans text-xl font-normal uppercase tracking-[0.14em] text-current opacity-70 transition-colors hover:text-[#9E2A2B] hover:opacity-100"
              >
                Sign Out
              </button>
            </>
          )}
          <NavLink
            to="/shop"
            className={`mt-16 w-full border py-4 text-center font-sans text-sm font-normal uppercase tracking-[0.16em] transition-colors ${
              solid
                ? "border-ink text-ink hover:bg-ink hover:text-paper"
                : "border-[#f4f1ea] text-[#f4f1ea] hover:bg-[#f4f1ea] hover:text-[#141210]"
            }`}
          >
            Shop Now
          </NavLink>
        </div>
      )}
    </header>
  )
}

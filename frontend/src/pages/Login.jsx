import { useState } from "react"
import { useNavigate } from "react-router-dom"
import { api } from "../lib/api.js"
import { useAuth } from "../lib/AuthContext.jsx"
import { useDocumentTitle } from "../lib/useDocumentTitle.js"

export function Login() {
  const [username, setUsername] = useState("customer")
  const [password, setPassword] = useState("COMP5348")
  const [status, setStatus] = useState(null)
  const navigate = useNavigate()
  const { refresh } = useAuth()
  useDocumentTitle("Sign In")

  const submit = async (e) => {
    e.preventDefault()
    setStatus("loading")
    try {
      await api.login(username, password)
      setStatus("success")
      await refresh()
      navigate("/account")
    } catch {
      setStatus("error")
    }
  }

  return (
    <section className="mx-auto flex max-w-md flex-col gap-10 px-6 py-24">
      <div className="text-center">
        <p className="font-sans text-sm uppercase tracking-[0.18em] text-ink-dim">
          Account
        </p>
        {/* Serif uppercase, matching OUR COLLECTION / COLLECTION 2026 —
            the old bold display-sans title read as tech/modern next to
            the serif wordmark and mono field labels. */}
        <h1 className="font-serif text-4xl font-normal uppercase tracking-[0.2em] sm:text-5xl">
          Sign in
        </h1>
      </div>

      <form onSubmit={submit} className="flex flex-col gap-7">
        <label className="flex flex-col gap-2">
          <span className="font-sans text-xs uppercase tracking-[0.12em] text-ink-dim">
            Username
          </span>
          {/* Bottom-border-only, not a boxed field — reads as a line
              waiting to be filled in rather than an administrative form. */}
          <input
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            className="border-b border-[#d1d1d1] bg-transparent py-2 font-sans text-base outline-none focus:border-b-2 focus:border-[#1a1a1a]"
          />
        </label>
        <label className="flex flex-col gap-2">
          <div className="flex items-baseline justify-between">
            <span className="font-sans text-xs uppercase tracking-[0.12em] text-ink-dim">
              Password
            </span>
            {/* Not wired to anything — no reset-password endpoint in the
                spec — purely here so the page doesn't feel unfinished. */}
            <span className="font-sans text-[10px] text-ink-dim/60">
              Forgot password?
            </span>
          </div>
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            className="border-b border-[#d1d1d1] bg-transparent py-2 font-sans text-base outline-none focus:border-b-2 focus:border-[#1a1a1a]"
          />
        </label>

        <button
          type="submit"
          disabled={status === "loading"}
          className="mt-2 bg-[#1a1a1a] px-8 py-4 font-sans text-sm font-normal uppercase tracking-[0.16em] text-[#f9f8f6] transition-opacity hover:opacity-85 disabled:opacity-50"
        >
          {status === "loading" ? "Signing in…" : "Sign in"}
        </button>

        <p className="text-center font-sans text-[11px] text-ink-dim/70">
          Don&rsquo;t have an account? Create one
        </p>

        {status === "success" && (
          <p className="font-sans text-sm text-brass">Signed in.</p>
        )}
        {status === "error" && (
          <p className="font-sans text-sm text-ink-dim">
            Couldn&rsquo;t reach store-app — is it running on :8080?
          </p>
        )}
      </form>
    </section>
  )
}

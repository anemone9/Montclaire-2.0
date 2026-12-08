import { createContext, useCallback, useContext, useEffect, useState } from "react"
import { api } from "./api.js"

// Single source of truth for "who's signed in", shared across Header (the
// nav greeting/account link) and any page that cares. GET /api/auth/me
// relies on the session cookie, so this is the only reliable way to know
// -- there's no token sitting in localStorage to just read synchronously.
const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  // "loading" (don't know yet) | "signed-in" | "signed-out"
  const [status, setStatus] = useState("loading")

  const refresh = useCallback(() => {
    return api
      .currentUser()
      .then((data) => {
        setUser(data)
        setStatus("signed-in")
      })
      .catch(() => {
        setUser(null)
        setStatus("signed-out")
      })
  }, [])

  useEffect(() => {
    refresh()
  }, [refresh])

  const signOut = useCallback(async () => {
    await api.logout()
    setUser(null)
    setStatus("signed-out")
  }, [])

  return (
    <AuthContext.Provider value={{ user, status, refresh, signOut }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}

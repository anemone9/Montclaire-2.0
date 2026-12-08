import { useEffect } from "react"
import { Route, Routes, useLocation } from "react-router-dom"
import { AuthProvider } from "./lib/AuthContext.jsx"
import { Header } from "./components/Header.jsx"
import { Footer } from "./components/Footer.jsx"
import { Landing } from "./pages/Landing.jsx"
import { Shop } from "./pages/Shop.jsx"
import { ProductDetail } from "./pages/ProductDetail.jsx"
import { Checkout } from "./pages/Checkout.jsx"
import { OrderConfirmation } from "./pages/OrderConfirmation.jsx"
import { Orders } from "./pages/Orders.jsx"
import { OrderDetail } from "./pages/OrderDetail.jsx"
import { Login } from "./pages/Login.jsx"
import { Account } from "./pages/Account.jsx"

// SPA route changes don't get the browser's native "scroll to #hash on
// load" behavior — this re-implements it for nav links like Header's
// "Collection", which points at the #collection section on the landing page.
function ScrollManager() {
  const { pathname, hash } = useLocation()

  useEffect(() => {
    if (!hash) {
      window.scrollTo({ top: 0 })
      return
    }
    const el = document.getElementById(hash.slice(1))
    el?.scrollIntoView({ behavior: "smooth" })
  }, [pathname, hash])

  return null
}

export default function App() {
  return (
    <AuthProvider>
      <div className="flex min-h-screen flex-col">
        <ScrollManager />
        <Header />
        <main className="flex-1 pt-24">
          <Routes>
            <Route path="/" element={<Landing />} />
            <Route path="/shop" element={<Shop />} />
            <Route path="/shop/:id" element={<ProductDetail />} />
            <Route path="/checkout" element={<Checkout />} />
            <Route path="/order-confirmation" element={<OrderConfirmation />} />
            <Route path="/orders" element={<Orders />} />
            <Route path="/orders/:id" element={<OrderDetail />} />
            <Route path="/account/signin" element={<Login />} />
            <Route path="/account" element={<Account />} />
          </Routes>
        </main>
        <Footer />
      </div>
    </AuthProvider>
  )
}

import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import './index.css'
import App from './App.jsx'
import { HeaderThemeProvider } from './lib/HeaderTheme.jsx'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <HeaderThemeProvider>
        <App />
      </HeaderThemeProvider>
    </BrowserRouter>
  </StrictMode>,
)

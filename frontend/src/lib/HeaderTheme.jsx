import { createContext, useContext, useEffect, useState } from "react"

const INK = "#1c1b19"

// `solid` = header has the normal frosted-glass backdrop every page gets by
// default. ScrollStory's hero is the one exception — full-bleed photo
// under a transparent header, color synced to whatever beat is on screen.
const HeaderThemeContext = createContext({
  color: INK,
  setColor: () => {},
  solid: true,
  setSolid: () => {},
  // "Collection" is an anchor into the landing page, not a real route, so
  // NavLink's own isActive can't tell it's the current section — this is
  // CollectionScroll's own scroll position reported back up to the header.
  collectionActive: false,
  setCollectionActive: () => {},
})

export function HeaderThemeProvider({ children }) {
  const [color, setColor] = useState(INK)
  const [solid, setSolid] = useState(true)
  const [collectionActive, setCollectionActive] = useState(false)
  return (
    <HeaderThemeContext.Provider
      value={{ color, setColor, solid, setSolid, collectionActive, setCollectionActive }}
    >
      {children}
    </HeaderThemeContext.Provider>
  )
}

export function useHeaderTheme() {
  return useContext(HeaderThemeContext)
}

// Lets a page/section claim the header's color while it's the thing on
// screen (e.g. ScrollStory syncing it to the active beat), reverting to
// the default ink when it unmounts.
export function useSetHeaderColor(color) {
  const { setColor } = useHeaderTheme()
  useEffect(() => {
    setColor(color)
    return () => setColor(INK)
  }, [color, setColor])
}

// Same pattern, for the transparent-vs-glass toggle — reverts to solid
// (the default every page wants) when the claimant unmounts.
export function useSetHeaderSolid(solid) {
  const { setSolid } = useHeaderTheme()
  useEffect(() => {
    setSolid(solid)
    return () => setSolid(true)
  }, [solid, setSolid])
}

// Same pattern again, for "Collection" 's active/brass state.
export function useSetCollectionActive(active) {
  const { setCollectionActive } = useHeaderTheme()
  useEffect(() => {
    setCollectionActive(active)
    return () => setCollectionActive(false)
  }, [active, setCollectionActive])
}

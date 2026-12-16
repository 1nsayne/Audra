"use client";

import React, { createContext, useContext, useEffect, useState } from "react";

export type AudraThemeMode = "dark" | "amoled" | "light";
export type AudraFontMode = "jakarta" | "inter" | "dmsans";

interface ThemeContextValue {
  theme: AudraThemeMode;
  setTheme: (theme: AudraThemeMode) => void;
  font: AudraFontMode;
  setFont: (font: AudraFontMode) => void;
}

const ThemeContext = createContext<ThemeContextValue>({
  theme: "dark",
  setTheme: () => {},
  font: "jakarta",
  setFont: () => {},
});

const THEME_STORAGE_KEY = "audra-web-theme";
const FONT_STORAGE_KEY = "audra-web-font";

export function ThemeProvider({ children }: { children: React.ReactNode }) {
  const [theme, setThemeState] = useState<AudraThemeMode>("dark");
  const [font, setFontState] = useState<AudraFontMode>("jakarta");

  useEffect(() => {
    try {
      const savedTheme = localStorage.getItem(THEME_STORAGE_KEY) as AudraThemeMode | null;
      if (savedTheme === "dark" || savedTheme === "amoled" || savedTheme === "light") {
        setThemeState(savedTheme);
        document.documentElement.dataset.theme = savedTheme;
      }
      const savedFont = localStorage.getItem(FONT_STORAGE_KEY) as AudraFontMode | null;
      if (savedFont === "jakarta" || savedFont === "inter" || savedFont === "dmsans") {
        setFontState(savedFont);
        document.documentElement.dataset.font = savedFont;
      }
    } catch {
      // Ignore storage errors in restricted contexts
    }
  }, []);

  const setTheme = (nextTheme: AudraThemeMode) => {
    setThemeState(nextTheme);
    document.documentElement.dataset.theme = nextTheme;
    try {
      localStorage.setItem(THEME_STORAGE_KEY, nextTheme);
    } catch {
      // Ignore
    }
  };

  const setFont = (nextFont: AudraFontMode) => {
    setFontState(nextFont);
    document.documentElement.dataset.font = nextFont;
    try {
      localStorage.setItem(FONT_STORAGE_KEY, nextFont);
    } catch {
      // Ignore
    }
  };

  return (
    <ThemeContext.Provider value={{ theme, setTheme, font, setFont }}>
      {children}
    </ThemeContext.Provider>
  );
}

export function useAudraTheme() {
  return useContext(ThemeContext);
}

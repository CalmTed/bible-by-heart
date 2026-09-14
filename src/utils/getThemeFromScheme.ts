import type { ColorSchemeName } from "react-native";
import {
  COLOR_DARK,
  COLOR_LIGHT,
  THEME_DARK,
  THEME_LIGHT,
  THEMETYPE
} from "../constants";

export interface ThemeAndColorsModel {
  theme: typeof THEME_DARK;
  colors: typeof COLOR_DARK;
}

// The scheme is whatever `useColorScheme()` hands back, "unspecified" included:
// only "dark" turns the auto theme dark, so every other answer reads as light.
export const getThemeFromScheme = (
  theme: THEMETYPE,
  colorScheme?: ColorSchemeName
): ThemeAndColorsModel => {
  if (
    (theme === THEMETYPE.auto && colorScheme === "dark") ||
    theme === THEMETYPE.dark
  ) {
    return {
      theme: THEME_DARK,
      colors: COLOR_DARK
    };
  } else {
    return {
      theme: THEME_LIGHT,
      colors: COLOR_LIGHT
    };
  }
};

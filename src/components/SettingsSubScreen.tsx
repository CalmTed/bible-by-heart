import React, { FC } from "react";
import { View } from "react-native";
import { StatusBar } from "expo-status-bar";
import { THEMETYPE } from "../constants";
import { useAppContext } from "../context/AppContext";
import { Header } from "./Header";

interface SettingsSubScreenModel {
  themeType: THEMETYPE;
  title: string;
  onBack: () => void;
  // Optional element rendered at the right edge of the header (e.g. an add button).
  headerRight?: React.ReactNode;
  children?: React.ReactNode;
}

// Shared shell for every settings sub-menu screen: the View, the Header with a
// back button, and the StatusBar. Drilling into a sub-menu is a normal stack
// push, so it wears this rather than a modal wrapper.
export const SettingsSubScreen: FC<SettingsSubScreenModel> = ({
  themeType,
  title,
  onBack,
  headerRight,
  children
}) => {
  const { theme } = useAppContext();
  return (
    <View style={{ ...theme.theme.screen, ...theme.theme.view }}>
      <Header title={title} onBack={onBack} right={headerRight} />
      {children}
      <StatusBar style={themeType === THEMETYPE.light ? "dark" : "light"} />
    </View>
  );
};

import { LinearGradient } from "expo-linear-gradient";
import React, { FC } from "react";
import { View, StyleSheet, Pressable } from "react-native";
import { useAppContext } from "../context/AppContext";
import { GradientColors } from "../models";

interface TestNavDotModel {
  isCurrent: boolean;
  color: "red" | "green" | "gray" | "text";
  onPress?: () => void;
}

export const TestNavDot: FC<TestNavDotModel> = ({
  isCurrent,
  color,
  onPress
}) => {
  const { theme } = useAppContext();
  const colors: GradientColors =
    color === "gray"
      ? [theme.colors.textSecond, theme.colors.textSecond]
      : color === "red"
        ? [theme.colors.redGradient1, theme.colors.redGradient2]
        : color === "text"
          ? [theme.colors.text, theme.colors.textSecond]
          : [theme.colors.gradient1, theme.colors.gradient2];
  const testNavDottStyles = StyleSheet.create({
    // The Pressable IS the dot, carrying this size itself. Nothing unsized may
    // stand between it and the gradient: the gradient's height: "100%" resolves
    // against its parent, so a middle view sized by its 13px child parks the dot
    // off-centre in the wrapper, and a CURRENT dot, which has no child at all,
    // comes out sized to nothing.
    wrapper: {
      width: 18,
      aspectRatio: 1,
      borderRadius: 100,
      overflow: "hidden",
      marginHorizontal: 5,
      alignItems: "center",
      justifyContent: "center"
    },
    gradientView: {
      height: "100%",
      width: "100%",
      flexDirection: "row",
      alignItems: "center",
      justifyContent: "center"
    },
    inner: {
      backgroundColor: theme.colors.bg,
      width: 13,
      borderRadius: 100,
      aspectRatio: 1
    }
  });
  return (
    <Pressable
      style={testNavDottStyles.wrapper}
      onPress={() => (onPress ? onPress() : null)}
    >
      <LinearGradient
        colors={colors}
        start={{ x: 0.0, y: 0 }}
        end={{ x: 0.0, y: 1.0 }}
        locations={[0, 1]}
        style={testNavDottStyles.gradientView}
      >
        {!isCurrent && <View style={testNavDottStyles.inner} />}
      </LinearGradient>
    </Pressable>
  );
};

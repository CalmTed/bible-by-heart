import React, { FC } from "react";
import { View, ScrollView, StyleSheet } from "react-native";
import { ANIMATION, LAYOUT, SCREEN } from "../constants";
import { Text } from "../components/Text";
import { Button } from "../components/Button";
import { Header } from "../components/Header";
import { Entrance } from "../components/Entrance";
import { FinishCupSVG } from "../svg/finishCup";
import { ScreenPropsModel } from "../models";
import { useAppContext } from "../context/AppContext";

/**
 * The end of a training session (the shell).
 *
 * What it says today is only "well done", but the shape is the one a session
 * summary needs: a scrolling body between the device's top margin and a Continue
 * button that stays put. The body grows rather than taking a fixed share, so a
 * list of what was trained can arrive without fighting the cup for the same
 * room — and with nothing in it yet, `flexGrow` plus centring leaves the cup
 * where it belongs.
 *
 * What goes in the body is what the session actually did: which passages, how
 * long, what levelled up, what to repeat next — and NEVER an error count, which
 * is a product rule, not an oversight.
 */
export const FinishScreen: FC<ScreenPropsModel<SCREEN.testResults>> = ({
  navigation
}) => {
  const { t, theme } = useAppContext();

  return (
    <View
      style={{
        ...theme.theme.screen,
        ...theme.theme.view
      }}
    >
      {/* No bar of its own - but the top margin still comes from the device */}
      <Header />
      <ScrollView
        style={finishStyle.body}
        contentContainerStyle={finishStyle.bodyContent}
        showsVerticalScrollIndicator={false}
      >
        <Entrance style={finishStyle.hero}>
          <FinishCupSVG />
          <Text style={finishStyle.titleText}>{t("titleWelldone")}</Text>
        </Entrance>
      </ScrollView>
      {/* Staggered behind the hero for the same reason the Header staggers
          behind its screen transition: the reward lands, then the way out */}
      <Entrance delayMs={ANIMATION.staggerMs} style={finishStyle.footer}>
        <Button
          type="main"
          title={t("Continue")}
          onPress={() => navigation.navigate(SCREEN.home)}
        />
      </Entrance>
    </View>
  );
};

const finishStyle = StyleSheet.create({
  body: {
    flex: 1,
    width: "100%"
  },
  bodyContent: {
    flexGrow: 1,
    alignItems: "center",
    justifyContent: "center",
    paddingHorizontal: 20,
    gap: 20
  },
  hero: {
    width: "100%",
    maxWidth: LAYOUT.maxContentWidth,
    alignItems: "center",
    justifyContent: "center"
  },
  titleText: {
    fontSize: 35,
    fontWeight: "700",
    textTransform: "uppercase",
    textAlign: "center"
  },
  footer: {
    width: "100%",
    maxWidth: LAYOUT.maxContentWidth,
    alignSelf: "center",
    alignItems: "center",
    paddingVertical: 20
  }
});

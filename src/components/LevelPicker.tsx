import React, { FC, useMemo, useState } from "react";
import { View, StyleSheet, Text } from "react-native";
import {
  PERFECT_TESTS_TO_PROCEED,
  PASSAGELEVEL,
  TESTLEVEL
} from "../constants";
import { AppStateModel, PassageModel } from "../models";
import { MiniModal } from "./MiniModal";
import { Button } from "./Button";
import { getPerfectTestsNumber } from "../utils/getPerfectTests";
import { DotIndicator } from "./DotIndicator";
import { ConfirmModal } from "./ConfirmModal";
import { useAppContext } from "../context/AppContext";

interface LevelPickerModel {
  targetPassage: PassageModel;
  handleChange: (level: PASSAGELEVEL, passageId: number) => void;
  handleOpen: (passageId: number) => void;
  state: AppStateModel;
  testLevel?: TESTLEVEL;
  /**
   * What picking a level means while a test is on screen: that one test is
   * thrown away and asked again at the chosen level. Passed only by the
   * training session — everywhere else a level is simply selected.
   */
  handleRestartTest?: (level: PASSAGELEVEL) => void;
}

export const LevelPicker: FC<LevelPickerModel> = ({
  targetPassage,
  handleChange,
  handleOpen,
  state,
  testLevel,
  handleRestartTest
}) => {
  const { theme, t } = useAppContext();
  const [levelPickerShown, setLevelPickerShown] = useState(false);
  // The level waiting on a yes/no. Mid-session a level change costs the user
  // the test in front of them, so it is asked about rather than just done.
  const [levelToRestartAt, setLevelToRestartAt] = useState(
    null as null | PASSAGELEVEL
  );
  // One call per render, not one per branch that might render: it walks the
  // whole history for this passage.
  const perfectTestsNumber = useMemo(
    () => getPerfectTestsNumber(state.testsHistory, targetPassage),
    [state.testsHistory, targetPassage]
  );
  const closeLevelPicker = () => {
    setLevelPickerShown(false);
  };
  const passageLevelFromTestLevel =
    (parseInt(
      testLevel?.toString().substring(0, 1) as string,
      10
    ) as PASSAGELEVEL) || NaN;
  const handleLabelPress = () => {
    setLevelPickerShown(true);
    handleOpen(targetPassage.id);
  };
  // Inside a session the running test IS the level, so changing one means
  // regenerating the other. Outside one there is nothing to throw away and the
  // level is simply set.
  const handleLevelPress = (level: PASSAGELEVEL) => {
    if (handleRestartTest && level !== targetPassage.selectedLevel) {
      setLevelToRestartAt(level);
      return;
    }
    handleChange(level, targetPassage.id);
  };
  const confirmRestart = () => {
    if (levelToRestartAt === null || !handleRestartTest) {
      return;
    }
    handleRestartTest(levelToRestartAt);
    setLevelToRestartAt(null);
    closeLevelPicker();
  };
  const levelPickerStyles = StyleSheet.create({
    levelPickerView: {
      justifyContent: "flex-start"
    },
    headerText: {
      color: theme.colors.text,
      textTransform: "uppercase",
      fontWeight: "500",
      fontSize: 22
    },
    subText: {
      textAlign: "center",
      color: theme.colors.textSecond,
      fontSize: 16
    },
    buttonsView: {
      marginTop: 50,
      marginBottom: 20,
      flexDirection: "row",
      gap: 5
    },
    buttonStyle: {
      margin: 0
    },
    levelPickerWrapper: {
      flexDirection: "row",
      justifyContent: "center"
    }
  });
  return (
    <View style={{ ...levelPickerStyles.levelPickerView }}>
      <View style={{ ...levelPickerStyles.levelPickerWrapper }}>
        <Button
          title={`${t("Level")} ${
            isNaN(passageLevelFromTestLevel)
              ? targetPassage.selectedLevel
              : passageLevelFromTestLevel === targetPassage.selectedLevel
                ? passageLevelFromTestLevel
                : passageLevelFromTestLevel
          }`}
          onPress={handleLabelPress}
        />
        {targetPassage.isNewLevelAwalible && <DotIndicator />}
      </View>
      <MiniModal
        shown={levelPickerShown}
        handleClose={() => setLevelPickerShown(false)}
      >
        <Text style={levelPickerStyles.headerText}>
          {t("LevelPickerHeading")}
        </Text>
        <View style={levelPickerStyles.buttonsView}>
          {[
            PASSAGELEVEL.l1,
            PASSAGELEVEL.l2,
            PASSAGELEVEL.l3,
            PASSAGELEVEL.l4,
            PASSAGELEVEL.l5
          ].map((n) => {
            const color = targetPassage.selectedLevel === n ? "green" : "gray";
            const disabled = n > targetPassage.maxLevel;
            return (
              <Button
                type={disabled ? "secondary" : "outline"}
                color={color}
                style={levelPickerStyles.buttonStyle}
                textStyle={{ ...(disabled ? { opacity: 0.5 } : {}) }}
                key={n}
                title={n.toString()}
                onPress={() => handleLevelPress(n)}
                disabled={disabled}
              />
            );
          })}
        </View>
        {/* The level label is a per-test control, not a session one, so nothing
            here is gated on `testLevel && isNaN(...)`: with a test level set
            that number always parses and such a branch can never render. */}
        {!!handleRestartTest && (
          <Text style={levelPickerStyles.subText}>
            {t("LevelPickerSubtextInSession")}
          </Text>
        )}
        {!testLevel && targetPassage.maxLevel !== PASSAGELEVEL.l5 && (
          <Text style={levelPickerStyles.subText}>
            {t("LevelPickerSubtext")} ({perfectTestsNumber}/
            {PERFECT_TESTS_TO_PROCEED})
          </Text>
        )}
        {!testLevel && targetPassage.maxLevel === PASSAGELEVEL.l5 && (
          <Text style={levelPickerStyles.subText}>
            {t("LevelPickerSubtextL5")} ({perfectTestsNumber})
          </Text>
        )}
        {testLevel &&
          targetPassage.selectedLevel.toString() ===
            testLevel.toString().slice(0, 1) &&
          targetPassage.selectedLevel === targetPassage.maxLevel &&
          targetPassage.selectedLevel !== PASSAGELEVEL.l5 && (
            <Text style={levelPickerStyles.subText}>
              {t("LevelPickerSubtext")} ({perfectTestsNumber}/
              {PERFECT_TESTS_TO_PROCEED})
            </Text>
          )}
        <Button
          color="green"
          type="outline"
          title={t("Close")}
          onPress={() => closeLevelPicker()}
        />
      </MiniModal>
      <ConfirmModal
        shown={levelToRestartAt !== null}
        text={t("LevelPickerRestartTestConfirm")}
        confirmTitle={t("RestartTestConfirm")}
        cancelTitle={t("Cancel")}
        confirmColor="green"
        onConfirm={confirmRestart}
        onCancel={() => setLevelToRestartAt(null)}
      />
    </View>
  );
};

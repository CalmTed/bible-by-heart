import React, { FC } from "react";
import { StyleSheet, View } from "react-native";
import { IconButton } from "./Button";
import { IconName } from "./Icon";
import { Text } from "./Text";
import { useAppContext } from "../context/AppContext";

/**
 * One tag chip. Two shapes out of one component: with `onRemove` it shows the
 * tag and a cross, with `onPress` alone it is the bare "+" that opens a picker.
 */
export const TagItem: FC<
  | {
      title: string;
      onRemove: () => void;
      onPress?: () => void;
      disabled?: boolean;
    }
  | {
      title: string;
      onPress: () => void;
      onRemove?: () => void;
      disabled?: boolean;
    }
> = ({ onPress, onRemove, title, disabled }) => {
  const { theme } = useAppContext();
  const tagItemStyles = StyleSheet.create({
    tagItemView: {
      borderRadius: 50,
      paddingLeft: 10,
      margin: 3,
      flexDirection: "row",
      height: 40,
      alignItems: "center",
      borderColor: !onRemove ? theme.colors.mainColor : theme.colors.textSecond,
      borderWidth: 2
    },
    tagItemText: {
      fontSize: 16
    }
  });
  return (
    <View style={tagItemStyles.tagItemView}>
      {!!onRemove && <Text style={tagItemStyles.tagItemText}> {title}</Text>}
      {!!onRemove && (
        <IconButton
          icon={IconName.cross}
          onPress={onRemove}
          disabled={disabled}
        />
      )}
      {!onRemove && !!onPress && (
        <IconButton icon={IconName.add} onPress={onPress} disabled={disabled} />
      )}
    </View>
  );
};

import React, { FC, useState } from "react";
import {
  Modal,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View
} from "react-native";
import { LinearGradient } from "expo-linear-gradient";
import { AddressType } from "../models";
import { Button, IconButton } from "./Button";
import { Header } from "./Header";
import { IconName } from "./Icon";
import { WORD } from "../l10n";
import { createAddressT } from "../addressLanguage";
import { bibleReference } from "../bibleReference";
import { createAddress } from "../initials";
import {
  getChapterNumbers,
  getChapterVerses,
  getTranslationNumbering
} from "../translationNumbering";
import { Address } from "../utils/address";
import { useAppContext } from "../context/AppContext";
import { feedback } from "../utils/feedback";

interface AddressPickerModel {
  visible: boolean;
  onCancel: () => void;
  onConfirm: (address: AddressType) => void;
  address?: AddressType;
  // The translation the address is being picked in - the app's own id, the one
  // a passage stores in `verseTranslation`. It decides how many chapters a book
  // has and how many verses a chapter has, because the translations disagree
  // (Joel runs to three chapters or four), and it decides what the books are
  // CALLED, because an address is written in its own language. Left out
  // (nothing chosen yet, a translation the user typed themselves) the KJV table
  // and the interface language answer instead.
  translationId?: number | null;
  // What the primary footer button says. It defaults to "Add", which is true
  // when the picker is adding a passage - but a level screen opens the same
  // picker to ANSWER a test, and "Add" is a lie there.
  confirmTitle?: WORD;
}

const bookList = bibleReference.map((book) => book.titleShort);

//the title describes what has been PICKED, not which part is being edited — the
//picker stops on the start verse, so a part-index-driven title could never show
//it. NaN = not picked yet; a complete address goes to Address.format.
//
//Two dictionaries, because the title is two different things: `t` is the
//interface, and `addressT` is the language the address itself is written in.
//A passage picked in the Синодальний is named "Иоанна 3:16" everywhere else in
//the app, so naming it "John" here made the picker the one place that disagreed.
const getPickerTitle: (
  address: AddressType,
  t: (word: WORD) => string,
  addressT: (word: WORD) => string
) => string = (address, t, addressT) => {
  const book = bibleReference[address.bookIndex];
  if (isNaN(address.bookIndex) || !book) {
    return t("APSelectBook");
  }
  const bookTitle = addressT(book.longTitle);
  if (isNaN(address.startChapterNum)) {
    return bookTitle;
  }
  if (isNaN(address.startVerseNum)) {
    return `${bookTitle} ${address.startChapterNum + 1}`;
  }
  const start = `${bookTitle} ${address.startChapterNum + 1}:${
    address.startVerseNum + 1
  }`;
  //endChapterNum / endVerseNum are nullable in the model, and unpicked is NaN
  const endChapter = address.endChapterNum;
  if (endChapter === null || isNaN(endChapter)) {
    return start;
  }
  if (address.endVerseNum === null || isNaN(address.endVerseNum)) {
    return `${start}-${endChapter + 1}`;
  }
  return Address.format(address, addressT);
};

// What the picker IS, mounted only while it is open - which is what makes the
// draft address start from the one it was handed every time, with no effect to
// put it back.
const AddressPickerBody: FC<Omit<AddressPickerModel, "visible">> = ({
  confirmTitle = "APAddVerse",
  address,
  translationId,
  onCancel,
  onConfirm
}) => {
  const { state, theme, t } = useAppContext();
  const isNoAddress = !address;
  const isAddressNull =
    address?.bookIndex === null ||
    address?.startChapterNum === null ||
    address?.startVerseNum === null;
  const isAddressNaN =
    !isNoAddress &&
    (isNaN(address.bookIndex) ||
      isNaN(address.startChapterNum) ||
      isNaN(address.startVerseNum));
  const isAddressProvided = !isNoAddress && !isAddressNull && !isAddressNaN;
  const [tempAddress, setAddress] = useState(
    isAddressProvided ? address : createAddress()
  );
  //address part curently being edited
  const [addressPart, setAddressPart] = useState(
    isAddressProvided
      ? Object.keys(tempAddress)[Object.keys(tempAddress).length - 1]
      : Object.keys(tempAddress)[0]
  );
  const translation = state.settings.translations.find(
    (tr) => tr.id === translationId
  );
  const sourceId = translation?.sourceId;
  // the books are named in the language the ADDRESS is written in, not the one
  // the interface is in - the same table the display, the export and the parser
  // share. A translation the user typed themselves has no language of its own,
  // so the interface answers for it.
  const addressT = createAddressT(
    translation?.addressLanguage || state.settings.langCode
  );
  const numbering = getTranslationNumbering(sourceId);
  // Chapter numbers, not a count: a translation with one chapter more than
  // another may not renumber the ones after it.
  const chapterNumbers = getChapterNumbers(numbering, tempAddress.bookIndex);
  const versesNumber = getChapterVerses(
    numbering,
    tempAddress.bookIndex,
    tempAddress[
      addressPart === "startVerseNum" ? "startChapterNum" : "endChapterNum"
    ] || tempAddress.startChapterNum
  );
  const handleBack = () => {
    const curPartIndex = Object.keys(tempAddress).indexOf(addressPart);
    switch (curPartIndex) {
      case -1:
      case 0:
        onCancel();
        setAddressPart(Object.keys(tempAddress)[0]);
        break;
      default:
        setAddress((prv) => {
          return {
            ...prv,
            [Object.keys(tempAddress)[curPartIndex - 1]]: NaN,
            [Object.keys(tempAddress)[curPartIndex]]: NaN
          };
        });
        setAddressPart(Object.keys(tempAddress)[curPartIndex - 1]);
    }
  };
  const handleListButtonPress: (index: number) => void = (index) => {
    setAddress((prv) => {
      return { ...prv, [addressPart]: index };
    });
    //after the start verse is picked, stop and let the footer offer a primary
    //"add one verse" action with a secondary "extend range" affordance.
    if (addressPart === "startVerseNum") {
      return;
    }
    const curPartIndex = Object.keys(tempAddress).indexOf(addressPart);
    switch (curPartIndex) {
      case -1:
        setAddressPart(Object.keys(tempAddress)[0]);
        break;
      case Object.keys(tempAddress).length - 1: // why not to use exact name? b.c. its index.
        //auto confirming address
        if (!isDoneDisabled) {
          handleConfirm({ ...tempAddress, [addressPart]: index });
        }
        break;
      default:
        setAddressPart(Object.keys(tempAddress)[curPartIndex + 1]);
    }
  };

  const handleListButtonLongPress: (index: number) => void = (index) => {
    //if editing start verse - select just one verse (fill end values with start values)

    if (addressPart === "startVerseNum") {
      handleConfirm({ ...tempAddress, [addressPart]: index });
    } else {
      handleListButtonPress(index);
    }
    feedback(state.settings, "APSelectVerse");
  };

  const handleConfirm: (a: AddressType) => void = (address) => {
    if (!address?.endChapterNum) {
      address.endChapterNum = address.startChapterNum;
    }
    if (!address?.endVerseNum) {
      address.endVerseNum = address.startVerseNum;
    }
    onConfirm(address);
  };
  // Both sides of the "more than half the book" guard below are counted in the
  // numbering the picker is offering, so the span and the book it is held
  // against are measured by the same table.
  const bookChapters = numbering.chapters[tempAddress.bookIndex] ?? [];
  const allBookAddress: AddressType = {
    bookIndex: tempAddress.bookIndex,
    startChapterNum: 0,
    startVerseNum: 0,
    endChapterNum: bookChapters.length,
    endVerseNum: bookChapters[bookChapters.length - 1]
  };
  const isDoneDisabled =
    isNaN(tempAddress.bookIndex) ||
    isNaN(tempAddress.startChapterNum) ||
    isNaN(tempAddress.startVerseNum) ||
    Address.versesCount(tempAddress, sourceId) > 500 ||
    //if more then one chapter and more then half of the book
    (tempAddress.endChapterNum !== tempAddress.startChapterNum &&
      Address.versesCount(tempAddress, sourceId) >
        Address.versesCount(allBookAddress, sourceId) / 2);
  //once a start verse is chosen, a single verse is already a valid passage —
  //show the primary "add" / secondary "extend range" footer.
  const isStartVerseSelected =
    addressPart === "startVerseNum" && !isNaN(tempAddress.startVerseNum);

  return (
    <View style={{ ...APstyle.root, backgroundColor: theme.colors.bg }}>
      <Header
        title={getPickerTitle(tempAddress, t, addressT)}
        onBack={handleBack}
        right={
          <IconButton
            icon={IconName.done}
            onPress={() => {
              handleConfirm(tempAddress);
            }}
            disabled={isDoneDisabled}
          />
        }
      />
      {/* LIST */}
      <View
        style={{
          ...APstyle.listView,
          backgroundColor: theme.colors.bgSecond
        }}
      >
        <ScrollView contentContainerStyle={APstyle.listContent}>
          {addressPart === "bookIndex" &&
            bookList.map((bookItem, i) => {
              const title = bookItem as WORD;
              return (
                <ListButton
                  key={title}
                  title={addressT(title)}
                  onPress={() => handleListButtonPress(i)}
                />
              );
            })}
          {["startChapterNum"].includes(addressPart) &&
            chapterNumbers.map((chapterNum) => {
              const title = (chapterNum + 1).toString();
              return (
                <ListButton
                  key={title}
                  title={title}
                  onPress={() => handleListButtonPress(chapterNum)}
                />
              );
            })}
          {["endChapterNum"].includes(addressPart) &&
            chapterNumbers.map((chapterNum) => {
              const title = (chapterNum + 1).toString();
              if (chapterNum < tempAddress.startChapterNum) {
                return;
              }
              return (
                <ListButton
                  key={title}
                  title={title}
                  onPress={() => handleListButtonPress(chapterNum)}
                />
              );
            })}
          {["startVerseNum"].includes(addressPart) &&
            Array.from({ length: versesNumber }, (v, i) => i).map(
              (verse, i) => {
                const title = (verse + 1).toString();
                return (
                  <ListButton
                    key={title}
                    title={title}
                    onPress={() => handleListButtonPress(i)}
                    onLongPress={() => handleListButtonLongPress(i)}
                    selected={
                      isStartVerseSelected && i === tempAddress.startVerseNum
                    }
                  />
                );
              }
            )}
          {["endVerseNum"].includes(addressPart) &&
            Array.from({ length: versesNumber }, (v, i) => i).map(
              (verse, i) => {
                const title = (verse + 1).toString();
                if (
                  tempAddress.startChapterNum === tempAddress.endChapterNum &&
                  i < tempAddress.startVerseNum
                ) {
                  return;
                }
                return (
                  <ListButton
                    key={title}
                    title={title}
                    onPress={() => handleListButtonPress(i)}
                  />
                );
              }
            )}
        </ScrollView>
      </View>
      {/* SINGLE-VERSE FOOTER — one verse is enough by default. A real row in
            the layout flow rather than an absolute overlay, so it takes room
            from the verse list instead of covering its last row.
            The two actions are stacked, not side by side: the primary spans the
            footer and the secondary sits under it, so the wider label of the
            two cannot squeeze the other into two lines. */}
      {isStartVerseSelected && (
        <View
          style={{
            ...APstyle.footerView,
            backgroundColor: theme.colors.bgSecond
          }}
        >
          <Button
            type="main"
            color="green"
            title={t(confirmTitle)}
            style={APstyle.footerPrimary}
            onPress={() => handleConfirm(tempAddress)}
          />
          <View style={APstyle.footerSecondary}>
            <Button
              type="transparent"
              title={t("APExtendRange")}
              onPress={() =>
                setAddressPart(
                  Object.keys(tempAddress)[
                    Object.keys(tempAddress).indexOf("startVerseNum") + 1
                  ]
                )
              }
            />
          </View>
        </View>
      )}
    </View>
  );
};

export const AddressPicker: FC<AddressPickerModel> = ({
  visible,
  ...props
}) => (
  // `statusBarTranslucent` for the same reason a full-screen dialog needs it:
  // without it Android lays the modal out *below* the status bar, and the
  // Header's inset would then be counted a second time.
  <Modal visible={visible} statusBarTranslucent>
    {visible && <AddressPickerBody {...props} />}
  </Modal>
);

const ListButton: FC<{
  title: string;
  onPress: () => void;
  onLongPress?: () => void;
  selected?: boolean;
}> = ({ title, onPress, onLongPress = () => {}, selected = false }) => {
  const { theme } = useAppContext();
  const label = (
    <Text style={{ ...APstyle.listButtonLabel, color: theme.colors.text }}>
      {title}
    </Text>
  );
  return (
    <TouchableOpacity onPress={onPress} onLongPress={onLongPress}>
      {selected ? (
        //the app's selected idiom is a gradient ring over bgSecond, the same
        //one `Button type="outline"` draws — not a flat mainColor fill.
        <LinearGradient
          colors={[theme.colors.gradient1, theme.colors.gradient2] as const}
          start={{ x: 0.0, y: 0 }}
          end={{ x: 0.0, y: 1.0 }}
          locations={[0, 1]}
          style={APstyle.listButtonSelected}
        >
          <View
            style={{
              ...APstyle.listButtonSelectedInner,
              backgroundColor: theme.colors.bgSecond
            }}
          >
            {label}
          </View>
        </LinearGradient>
      ) : (
        <View style={APstyle.listButton}>{label}</View>
      )}
    </TouchableOpacity>
  );
};
const APstyle = StyleSheet.create({
  root: {
    flex: 1,
    width: "100%"
  },
  listView: {
    flex: 1,
    width: "100%"
  },
  listContent: {
    flexDirection: "row",
    flexWrap: "wrap",
    alignContent: "flex-start",
    justifyContent: "space-evenly",
    paddingVertical: 8
  },
  listButton: {
    width: 66,
    justifyContent: "center",
    alignItems: "center",
    aspectRatio: 1
  },
  listButtonSelected: {
    width: 66,
    aspectRatio: 1,
    borderRadius: 33,
    padding: 2
  },
  listButtonSelectedInner: {
    flex: 1,
    borderRadius: 31,
    justifyContent: "center",
    alignItems: "center"
  },
  listButtonLabel: {
    textTransform: "capitalize",
    fontSize: 15
  },
  footerView: {
    flexDirection: "column",
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 24,
    gap: 4
  },
  // The primary takes the whole footer width. `flexGrow` and not a percentage,
  // because the style lands on the button's gradient and the row around it is
  // sized by its content: a percentage there has nothing to resolve against.
  footerPrimary: {
    flexGrow: 1
  },
  // the secondary keeps its own width, centred under the primary
  footerSecondary: {
    alignItems: "center"
  }
});

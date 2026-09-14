import {
  ADDRESSLANG,
  LANGCODE,
  PASSAGELEVEL,
  SCREEN,
  SETTINGS,
  SORTINGOPTION,
  STATSMETRICS,
  TESTLEVEL,
  THEMETYPE
} from "./constants";
import { WORD } from "./l10n";
import type {
  StackNavigationProp,
  StackScreenProps
} from "@react-navigation/stack";

export type AppStateModel = AppStateModel010;

export interface AppStateModel010 {
  version: string; //copy
  apiVersion: string; //copy
  lastChange: number; //copy
  lastBackup: number; //copy
  dateSyncTry: number; //default -1
  dateSyncSuccess: number; //default -1
  passages: PassageModel009[]; //should refactor it
  testsActive: TestModel009[];
  testsHistory: TestModel009[];
  userData: {
    uuid: string | null; //set to null on logout
    email: string | null;
    registrationDate: number | null;
    isEmailConfirmed: boolean | null;
    lastUserDataSync: number | null;
    userName: string | null;
    userTitle: string | null;
    userPicture: string | null;
    birthDate: number | null;
    userRights: "developer" | "admin" | "full" | "trial" | "free" | null; //default free //should rename to role
    isProfilePublic: "private" | "reference_link_olny" | "public" | null;
    isDataPublic: "private" | "public" | null; //(anonimized for stats)
    friendRequests: string[]; //uuid's
    friends: string[];
    blockedUsers: string[];
    sessions: string[]; //readible form only for check other devices
    loginTypes: {
      email: boolean;
      google: boolean;
    };
  };
  broadcastMessages: BroadcastMessageModel010[]; //for important announcement
  updateMessages: UpdateMessageModel010[]; //for updates news and friends updates, like requests and confirmations
  feedBackMessages: FeedbackMessageModel010[];
  filters: {
    tags: string[];
    selectedLevels: PASSAGELEVEL[];
    maxLevels: PASSAGELEVEL[];
    translations: number[];
  };
  sort: SORTINGOPTION;
  statsDateRange: {
    from: number;
    to: number;
  };
  settings: {
    [SETTINGS.langCode]: LANGCODE;
    [SETTINGS.theme]: THEMETYPE;
    [SETTINGS.devModeEnabled]: boolean;
    [SETTINGS.devModeActivationTime]: number | null;
    [SETTINGS.chapterNumbering]: "eastern" | "vestern"; //not implemented yet
    [SETTINGS.hapticsEnabled]: boolean;
    [SETTINGS.soundsEnabled]: boolean; //not implemented yet
    [SETTINGS.compressOldTestsData]: boolean; //not implemented yet
    [SETTINGS.autoIncreaseLevel]: boolean;
    [SETTINGS.leftSwipeTag]: string;

    [SETTINGS.remindersEnabled]: boolean;
    [SETTINGS.remindersSmartTime]: boolean;
    [SETTINGS.remindersList]: ReminderModel[];

    [SETTINGS.translations]: TranslationModel[];
    [SETTINGS.homeScreenStatsType]:
      "auto" | "dayStreak" | "absoluteProgress" | "monthProgress"; //not implemented yet
    [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS;

    [SETTINGS.trainModesList]: TrainModeModel[]; //new in 0.0.8
    [SETTINGS.activeTrainModeId]: number; //new in 0.0.8
  };
}

export type PassageModel = PassageModel009;

export interface PassageModel009 {
  id: number;
  ownerId: string | null; //uuid
  address: AddressType;
  versesNumber: number;
  verseText: string;
  verseTranslation: number | null; //item id from settings.translation, null for "other"
  dateCreated: number;
  dateEdited: number;
  dateTested: number;
  selectedLevel: PASSAGELEVEL;
  maxLevel: PASSAGELEVEL; //set on the end of testing according to history of tests
  upgradeDates: Record<PASSAGELEVEL, number>; //number of upgrades to derive relative score
  minIntervalDaysNum: number | null; //aka reminder number of days
  isNewLevelAwalible: boolean;
  tags: string[]; //archive and custom
  isReminderOn: boolean;
  isCollapsed: boolean;
}

export interface ExportingModel {
  version: string;
  passages: PassageModel[];
}

export type TestModel = TestModel009;

export interface TestModel009 {
  //id
  i: number;
  //session id
  si: number; //tests are created before every session and deleted if not finished
  //passage id
  pi: number;
  //user id
  ui: number | null;
  //tries duration
  td: number[][]; // start and finish
  //is finished
  f: boolean;
  //level
  l: TESTLEVEL;
  //test data
  d: {
    addressOptions?: AddressType[];
    passagesOptions?: PassageModel[];
    missingWords?: number[]; //word index
    showAddressOrFirstWords?: boolean;
    sentenceRange?: number[]; //from..to. Default undefinded or [] is [0,-1]
  };
  //error number
  en: number | null; // 0 if passed without error
  //error types list
  et: (
    | "wrongAddressToVerse"
    | "wrongVerseToAddress"
    | "wrongWord"
    | "wrongFirstWord"
    | "moreThenOneCharacter"
    | "downgrading"
    | "other"
  )[];
  //wrong addresses
  wa: AddressType[];
  //wrong passage ids
  wp: number[];
  //wrong words
  ww: [number, string][]; //word index, wrong word string
}

export interface ReminderModel {
  //>=0.0.7
  id: number;
  enabled: boolean;
  timeInSec: number; //in seconds from midnight
  days: {
    dayMO: boolean;
    dayTU: boolean;
    dayWE: boolean;
    dayTH: boolean;
    dayFR: boolean;
    daySA: boolean;
    daySU: boolean;
  };
}
export interface TranslationModel {
  //>=0.0.7
  id: number;
  editable: boolean;
  isDefault: boolean;
  name: string;
  // The language this translation's ADDRESSES are written in, which the
  // interface need not speak - the Синодальний names its books in Russian
  // whatever language the app is in.
  addressLanguage: ADDRESSLANG;
  // Which text source the API knows this translation as (>=0.1.1). `null` is a
  // translation the user made up: its text is typed, never fetched. `id` stays
  // the app's own numbering because every passage stores it.
  sourceId: string | null;
}
export interface TrainModeModel {
  //>=0.0.7
  id: number;
  editable: boolean; //aka removable
  name: string;
  enabled: boolean;
  length: number; //5-20,all
  translation: number | null;
  includeTags: string[];
  excludeTags: string[];
  testAsLevel: PASSAGELEVEL | null; //null is passage level
  sort: SORTINGOPTION;
}

export interface OptionModel {
  value: string; // no numbers for now
  label: string; // not WORD because it could be user provided value
}

/**
 * The two stops of one of the app's gradients.
 *
 * expo-linear-gradient types its `colors` prop as a tuple of at least two
 * entries, and a ternary over theme colors infers plain `string[]` - which does
 * not satisfy it. Annotating the constant with this is what makes the prop
 * typecheck; the alternative is a suppression comment over every gradient prop
 * in the app, which also hides any real mistake in one.
 */
export type GradientColors = readonly [string, string];

export interface AddressType {
  bookIndex: number;
  startChapterNum: number;
  startVerseNum: number;
  endChapterNum: number | null; //COULD BE NULL
  endVerseNum: number | null; //COULD BE NULL
}

// --- Navigation ---------------------------------------------------
// App state does NOT travel through route params - it lives in AppContext.
// Params carry only small identifying args, so every entry below is either
// `undefined` or a tiny object.

/** Params of the passage add/edit screen. */
export interface PassageScreenParamsModel {
  /** Edit an existing passage. A deep link (`bbh://passage/12`) delivers a string. */
  passageId?: number | string;
  /** Add a new passage seeded with this address. */
  address?: AddressType;
  /** Add with pre-filled text (shared intent / parsed reference). */
  passageText?: string;
  /** Translation for the new passage. */
  translationId?: number;
}

/** Params of the passage list screen. */
export interface ListScreenParamsModel {
  /** Text shared into the app - the list forwards it into the add flow. */
  passageText?: string;
}

/**
 * The one map of screen name -> its params. Everything navigation-typed keys
 * off this: the stack, the linking config, `navigationRef` and each screen's
 * props. Adding a screen to `SCREEN` without a line here is a type error, which
 * is the point - it replaced `route: any`.
 */
export type RootStackParamList = {
  [SCREEN.home]: undefined;
  [SCREEN.listPassage]: ListScreenParamsModel | undefined;
  [SCREEN.passage]: PassageScreenParamsModel | undefined;
  [SCREEN.stats]: undefined;
  [SCREEN.test]: undefined;
  [SCREEN.testResults]: undefined;
  [SCREEN.settings]: undefined;
  [SCREEN.calendar]: undefined;
  [SCREEN.login]: undefined;
  [SCREEN.register]: undefined;
  [SCREEN.listFilters]: undefined;
  [SCREEN.settingsList]: undefined;
  [SCREEN.settingsTests]: undefined;
  [SCREEN.settingsNotifications]: undefined;
  [SCREEN.settingsStats]: undefined;
  [SCREEN.settingsAbout]: undefined;
  [SCREEN.settingsUser]: undefined;
  [SCREEN.settingsTranslations]: undefined;
  [SCREEN.settingsReminders]: undefined;
  [SCREEN.settingsTrainModes]: undefined;
  [SCREEN.settingsLog]: undefined;
};

/**
 * Props of a screen registered in the root stack: `{ route, navigation }` with
 * `route.params` typed to THAT screen's entry above. Replaces the old
 * `ScreenModel` (which had `route: any` and a navigation type imported through
 * a raw `node_modules/...` path).
 */
export type ScreenPropsModel<T extends keyof RootStackParamList> =
  StackScreenProps<RootStackParamList, T>;

/**
 * The navigation object alone, for code that navigates but is not a screen
 * (`services/fetch.ts`'s forced logout).
 */
export type RootStackNavigationModel = StackNavigationProp<RootStackParamList>;

/**
 * Props of a level component (`src/components/levels/L10..L50.tsx`) — the same
 * four for every level, which is what lets `TestsScreen` dispatch to them
 * through one `Record<TESTLEVEL, FC<LevelComponentModel>>`. It lived inside
 * `Level1.tsx`, so every other level imported its own props type from the file
 * of an unrelated level.
 */
export interface LevelComponentModel {
  test: TestModel;
  state: AppStateModel;
  submitTest: (data: { isRight: boolean; modifiedTest: TestModel }) => void;
  dispatch: (action: ActionModel) => void;
}

export enum ActionName {
  setLang = "setLang",
  setTheme = "setTheme",
  setPassage = "setPassage",
  setLeftSwipeTag = "setLeftSwipeTag",
  setPassagesList = "setPassagesList",
  removePassage = "removePassage",
  clearActiveTests = "clearActiveTests",
  generateTests = "generateTests",
  generateStudyOneTests = "generateStudyOneTests",
  updateTest = "updateTest",
  startTestTry = "startTestTry",
  downgradePassage = "downgradePassage",
  restartTestAtLevel = "restartTestAtLevel",
  finishTesting = "finishTesting",
  setPassageLevel = "setPassageLevel",
  disableNewLevelFlag = "disableNewLevelFlag",
  setDevMode = "setDevMode",
  setSorting = "setSorting",
  toggleFilter = "toggleFilter",
  setSettingsParam = "setSettingsParam",
  setTranslationsList = "setTranslationsList",
  setRemindersList = "setRemindersList",
  setTrainModesList = "setTrainModesList",
  importPassages = "importPassages",
  setUserData = "setUserData",
  resetUserData = "resetUserData"
}
export type ActionModel =
  | {
      name: ActionName.setLang;
      payload: LANGCODE;
    }
  | {
      name: ActionName.setTheme;
      payload: THEMETYPE;
    }
  | {
      name: ActionName.setPassage;
      payload: PassageModel;
    }
  | {
      name: ActionName.setLeftSwipeTag;
      payload: string;
    }
  | {
      name: ActionName.setSettingsParam;
      payload: {
        param: SETTINGS;
        value: boolean | string | number;
      };
    }
  | {
      name: ActionName.setPassagesList;
      payload: PassageModel[];
    }
  | {
      name: ActionName.removePassage;
      payload: number; //passageId
    }
  | {
      name: ActionName.clearActiveTests;
    }
  | {
      name: ActionName.generateTests;
      trainModeId?: number;
    }
  | {
      /**
       * "Study this one": a transient session drilling a single passage.
       * Carries no train mode — it deliberately leaves the user's practice
       * setup alone.
       */
      name: ActionName.generateStudyOneTests;
      payload: {
        passageId: number;
      };
    }
  | {
      name: ActionName.updateTest;
      payload: {
        test: TestModel;
        isRight: boolean;
      };
    }
  | {
      /**
       * The test with this id is the one being asked now, so start its clock -
       * unless an attempt at it is already running, or it is already answered.
       * The session's timing lives in the reducer rather than in the screen,
       * because a duration measured in a render body is the gap between two
       * renders and nothing else.
       */
      name: ActionName.startTestTry;
      payload: {
        testId: number;
      };
    }
  | {
      name: ActionName.downgradePassage;
      payload: {
        test: TestModel;
      };
    }
  | {
      /**
       * Swap the level of the one test on screen, up or down, and regenerate it
       * there and then. Unlike `downgradePassage` this is a choice rather than a
       * failure: it records no error, writes nothing to history and leaves
       * `maxLevel` where it was.
       */
      name: ActionName.restartTestAtLevel;
      payload: {
        test: TestModel;
        level: PASSAGELEVEL;
      };
    }
  | {
      name: ActionName.finishTesting;
      payload: {
        tests: TestModel[];
      };
    }
  | {
      name: ActionName.setPassageLevel;
      payload: {
        passageId: number;
        level: PASSAGELEVEL;
      };
    }
  | {
      name: ActionName.disableNewLevelFlag;
      payload: number;
    }
  | {
      name: ActionName.setDevMode;
      payload: boolean;
    }
  | {
      name: ActionName.setSorting;
      payload: SORTINGOPTION;
    }
  | {
      name: ActionName.toggleFilter;
      payload: {
        tag?: string;
        selectedLevel?: PASSAGELEVEL;
        maxLevel?: PASSAGELEVEL;
        translationId?: number;
      };
    }
  | {
      name: ActionName.setTranslationsList;
      payload: TranslationModel[];
    }
  | {
      name: ActionName.setRemindersList;
      payload: ReminderModel[];
    }
  | {
      name: ActionName.setTrainModesList;
      payload: TrainModeModel[];
    }
  | {
      name: ActionName.importPassages;
      payload: {
        passages: PassageModel[];
      };
    }
  | {
      name: ActionName.setUserData;
      payload: {
        uuid?: string;
        email?: string;
        registrationDate?: number;
        isEmailConfirmed?: boolean;
        lastUserDataSync?: number;
        userName?: string;
        userTitle?: string;
        userPicture?: string;
        birthDate?: number;
        userRights?: "developer" | "admin" | "full" | "trial" | "free";
        isProfilePublic?: "private" | "reference_link_olny" | "public";
        isDataPublic?: "private" | "public";
        friendRequests?: string[];
        friends?: string[];
        blockedUsers?: string[];
        sessions?: string[];
        applang?: LANGCODE;
      };
    }
  | {
      name: ActionName.resetUserData;
    };
interface UpdateMessageModel010 {
  id: number;
  header: string;
  text: string;
  reactions: Reaction[];
  image: string; //small base64 file or external link
  link: string;
  isRead: boolean;
}

interface Reaction {
  emoji: string;
  giverUUID: number;
  givingDate: number;
}

interface FeedbackMessageModel010 {
  id: number;
  creatorUserId: number;
  timeCreated: number;
  timeRead: number | null;
  text: string;
  //for future
  attachmentLink: string | null;
  attechmentType: "photo" | "video" | "file" | "other";
}

interface BroadcastMessageModel010 {
  id: number;
  header: WORD; //because it should be translated
  text: WORD;
  linkLabel?: WORD;
  linkAddress?: string;
}

/* state archive */

export interface AppStateModel009 {
  version: string;
  apiVersion: string; //not implemented yet
  lastChange: number;
  lastBackup: number;
  dateSyncTry: number; //not implemented yet
  dateSyncSuccess: number; //not implemented yet
  passages: PassageModel009[];
  testsActive: TestModel009[];
  testsHistory: TestModel009[];
  userData: {
    userId: number | null;
    userName: string | null;
    //user title
    userPicture: string | null;
    birthDate: number | null;
    //user rights
    //is profile public
    //is data public
    //friend requests
    //friends
    //blocked users
    //sessions
    loginType: null | "email" | "google" | "apple" | "facebook"; //replace with array
    updateMessages: UpdateMessageModel010[]; //move to root
    feedBackMessages: FeedbackMessageModel010[]; //move to root
    authToken: string | null; //shoud be removed - saved in the expo-save-storage
  };
  filters: {
    tags: string[];
    selectedLevels: PASSAGELEVEL[];
    maxLevels: PASSAGELEVEL[];
    translations: number[];
  };
  sort: SORTINGOPTION;
  statsDateRange: {
    //negative number for relative value(from now), positive number for timestamp
    from: number;
    to: number;
  };
  settings: {
    [SETTINGS.langCode]: LANGCODE;
    [SETTINGS.theme]: THEMETYPE;
    [SETTINGS.devModeEnabled]: boolean;
    [SETTINGS.devModeActivationTime]: number | null;
    [SETTINGS.chapterNumbering]: "eastern" | "vestern"; //not implemented yet
    [SETTINGS.hapticsEnabled]: boolean;
    [SETTINGS.soundsEnabled]: boolean; //not implemented yet
    [SETTINGS.compressOldTestsData]: boolean; //not implemented yet
    [SETTINGS.autoIncreaseLevel]: boolean;
    [SETTINGS.leftSwipeTag]: string;

    [SETTINGS.remindersEnabled]: boolean;
    [SETTINGS.remindersSmartTime]: boolean;
    [SETTINGS.remindersList]: ReminderModel[];

    [SETTINGS.translations]: TranslationModel[];
    [SETTINGS.homeScreenStatsType]:
      "auto" | "dayStreak" | "absoluteProgress" | "monthProgress"; //not implemented yet
    [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS;

    [SETTINGS.trainModesList]: TrainModeModel[]; //new in 0.0.8
    [SETTINGS.activeTrainModeId]: number; //new in 0.0.8
  };
}

export interface PassageModel008 {
  id: number;
  ownerId: number | null; //userId
  address: AddressType;
  versesNumber: number;
  verseText: string;
  verseTranslation: number | null; //item id from settings.translation
  dateCreated: number;
  dateEdited: number;
  dateTested: number;
  minIntervalDaysNum: number | null; //aka reminder number of days
  selectedLevel: PASSAGELEVEL;
  maxLevel: PASSAGELEVEL; //set on end by a history of tests
  isNewLevelAwalible: boolean;
  tags: string[]; //archive and custom
  isReminderOn: boolean;
  isCollapsed: boolean;
}

export interface AppStateModel008 {
  version: string;
  apiVersion: string; //not implemented yet
  lastChange: number;
  lastBackup: number;
  dateSyncTry: number; //not implemented yet
  dateSyncSuccess: number; //not implemented yet
  passages: PassageModel008[];
  testsActive: TestModel007[];
  testsHistory: TestModel007[];
  userId: number | null; //not implemented yet
  filters: {
    tags: string[];
    selectedLevels: PASSAGELEVEL[];
    maxLevels: PASSAGELEVEL[];
    translations: number[];
  };
  sort: SORTINGOPTION;
  settings: {
    [SETTINGS.langCode]: LANGCODE;
    [SETTINGS.theme]: THEMETYPE;
    devMode: boolean; //a plain key: SETTINGS has no member of this name
    [SETTINGS.chapterNumbering]: "eastern" | "vestern"; //not implemented yet
    [SETTINGS.hapticsEnabled]: boolean;
    [SETTINGS.soundsEnabled]: boolean; //not implemented yet
    [SETTINGS.compressOldTestsData]: boolean; //not implemented yet
    // Spelled the way a device of this version has it on disk. No SETTINGS member
    // spells it that way - the current spelling is autoIncreaseLevel - so this is
    // a plain key, not a computed one. A suppression comment here degrades the
    // whole settings object to a numeric index signature, which is worse than the
    // misspelling it hides.
    autoIncreeseLevel: boolean;
    [SETTINGS.leftSwipeTag]: string;

    [SETTINGS.remindersEnabled]: boolean;
    [SETTINGS.remindersSmartTime]: boolean;
    [SETTINGS.remindersList]: ReminderModel[];

    [SETTINGS.translations]: TranslationModel[];
    [SETTINGS.homeScreenStatsType]:
      "auto" | "dayStreak" | "absoluteProgress" | "monthProgress"; //not implemented yet
    [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS;

    [SETTINGS.trainModesList]: TrainModeModel[]; //new in 0.0.8
    [SETTINGS.activeTrainModeId]: number; //new in 0.0.8
  };
}

export interface TestModel007 {
  //for every passage every practice session
  id: number;
  sessionId: number; //tests are created before every session and deleted if not finished
  passageId: number;
  userId: number | null;
  triesDuration: number[][]; // start and finish
  isFinished: boolean;
  level: TESTLEVEL;
  testData: {
    addressOptions?: AddressType[];
    passagesOptions?: PassageModel008[];
    missingWords?: number[]; //word index
    showAddressOrFirstWords?: boolean;
    sentenceRange?: number[]; //from..to. Default undefinded or [] is [0,-1]
  };
  errorNumber: number | null; // 0 if passed without error
  errorType:
    | (
        | "wrongAddressToVerse"
        | "wrongVerseToAddress"
        | "wrongWord"
        | "wrongFirstWord"
        | "moreThenOneCharacter"
        | "other"
      )
    | null;
  wrongAddress: AddressType[];
  wrongPassagesId: number[];
  wrongWords: [number, string][]; //word index, wrong word string
}

export interface AppStateModel007 {
  version: string;
  apiVersion: string;
  lastChange: number;
  dateSyncTry: number;
  dateSyncSuccess: number;
  passages: PassageModel008[];
  testsActive: TestModel007[];
  testsHistory: TestModel007[];
  userId: number | null;
  filters: {
    tags: string[];
    selectedLevels: PASSAGELEVEL[];
    maxLevels: PASSAGELEVEL[];
    translations: number[];
  };
  sort: SORTINGOPTION;
  settings: {
    [SETTINGS.langCode]: LANGCODE;
    [SETTINGS.theme]: THEMETYPE;
    devMode: boolean;
    [SETTINGS.chapterNumbering]: "eastern" | "vestern";
    [SETTINGS.hapticsEnabled]: boolean;
    [SETTINGS.soundsEnabled]: boolean;
    [SETTINGS.compressOldTestsData]: boolean;
    // Spelled the way a device of this version has it on disk. No SETTINGS member
    // spells it that way - the current spelling is autoIncreaseLevel - so this is
    // a plain key, not a computed one. A suppression comment here degrades the
    // whole settings object to a numeric index signature, which is worse than the
    // misspelling it hides.
    autoIncreeseLevel: boolean;
    [SETTINGS.leftSwipeTag]: string; // options from existing tags; archived by default. Dangling tag is healed in reduce.ts

    [SETTINGS.remindersEnabled]: boolean;
    [SETTINGS.remindersSmartTime]: boolean; // based on last month of tests history
    [SETTINGS.remindersList]: ReminderModel[];

    [SETTINGS.translations]: TranslationModel[]; //dont need id for now, just user provided name
    [SETTINGS.homeScreenStatsType]:
      "auto" | "dayStreak" | "absoluteProgress" | "monthProgress";
    [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS;

    [SETTINGS.trainModesList]: TrainModeModel[]; //new in 0.0.8
  };
}

export interface AppStateModel006 {
  version: string;
  apiVersion: string;
  lastChange: number;
  dateSyncTry: number;
  dateSyncSuccess: number;
  passages: PassageModel008[];
  testsActive: TestModel006[];
  testsHistory: TestModel006[];
  langCode: LANGCODE;
  theme: "dark" | "light" | "auto";
  chapterNumbering: "eastern" | "vestern";
  devMode: boolean;
  reminderTimes: number[];
  userId: number | null;
  filters: {
    tags: string[];
    selectedLevels: PASSAGELEVEL[];
    maxLevels: PASSAGELEVEL[];
  };
  sort: SORTINGOPTION;
}

export interface TestModel006 {
  //for every passage every practice session
  id: number;
  sessionId: number; //tests are created before every session and deleted if not finished
  passageId: number;
  userId: number | null;
  dateStarted: number; //one number here; 0.0.7 and later store an array
  dateFinished: number; //one number here; 0.0.7 and later store an array
  level: TESTLEVEL;
  testData: {
    addressOptions?: AddressType[];
    passagesOptions?: PassageModel008[];
    missingWords?: number[]; //word index
    showAddressOrFirstWords?: boolean;
  };
  errorNumber: number | null; // 0 if passed without error
  errorType:
    | (
        | "wrongAddressToVerse"
        | "wrongVerseToAddress"
        | "wrongWord"
        | "wrongFirstWord"
        | "moreThenOneCharacter"
        | "other"
      )
    | null;
  wrongAddress: AddressType[];
  wrongPassagesId: number[];
  wrongWords: [number, string][]; //word index, wrong word string
}

import { getLocales } from "expo-localization";
import {
  API_VERSION,
  LANGCODE,
  PASSAGELEVEL,
  SETTINGS,
  SORTINGOPTION,
  STATSMETRICS,
  TESTLEVEL,
  TEST_LIST_NUMBER,
  THEMETYPE,
  VERSION,
  ARCHIVED_NAME,
  DEFAULT_TRAINMODE_ID,
  BUNDLED_TRANSLATION_SOURCES
} from "./constants";
import {
  AddressType,
  AppStateModel,
  AppStateModel006,
  AppStateModel007,
  AppStateModel008,
  AppStateModel009,
  AppStateModel010,
  PassageModel,
  PassageModel008,
  ReminderModel,
  TestModel,
  TrainModeModel,
  TranslationModel
} from "./models";
import { createT } from "./l10n";
import { Address } from "./utils/address";

export const genId: () => number = () => {
  return Math.round(Math.random() * 1000000000);
};

// The interface language a fresh install opens in. Russian is not one of them -
// the app has no Russian dictionary and deliberately never will, because
// `LANGCODE` is what builds the interface picker - but a Russian-speaking phone
// is far better served by Ukrainian than by English, and the Синодальний is
// there to read in either case. Everything else opens in English.
const getInitialLangCode: () => LANGCODE = () => {
  const phoneLangCode = getLocales()[0]?.languageCode;
  return phoneLangCode === "uk" || phoneLangCode === "ru"
    ? LANGCODE.ua
    : LANGCODE.en;
};

export const createAppState010: () => AppStateModel010 = () => {
  const langCode = getInitialLangCode();
  return {
    version: VERSION,
    apiVersion: API_VERSION,
    lastChange: 0,
    lastBackup: 0,
    dateSyncTry: -1,
    dateSyncSuccess: -1,
    passages: [],
    testsActive: [],
    testsHistory: [],
    userData: {
      uuid: null,
      email: null,
      registrationDate: null,
      isEmailConfirmed: null,
      lastUserDataSync: -1,
      userName: null,
      userTitle: null,
      userPicture: null,
      birthDate: null,
      userRights: null,
      isProfilePublic: null,
      isDataPublic: "private", //(anonimized for stats)
      friendRequests: [], //uuid's
      friends: [],
      blockedUsers: [],
      sessions: [], //readible form only for check other devices
      loginTypes: {
        email: false,
        google: false
      }
    },
    broadcastMessages: [], //for important announcement
    updateMessages: [], //for updates news and friends updates, like requests and confirmations
    feedBackMessages: [],
    filters: {
      tags: [ARCHIVED_NAME],
      selectedLevels: [],
      maxLevels: [],
      translations: []
    },
    sort: SORTINGOPTION.address,
    statsDateRange: {
      from: 0,
      to: -1
    },
    settings: {
      [SETTINGS.langCode]: langCode,
      [SETTINGS.theme]: THEMETYPE.auto,
      [SETTINGS.devModeEnabled]: false,
      [SETTINGS.devModeActivationTime]: null,
      [SETTINGS.chapterNumbering]: "vestern",
      [SETTINGS.hapticsEnabled]: true,
      [SETTINGS.soundsEnabled]: true,
      [SETTINGS.compressOldTestsData]: true,
      // On for new installs only (Fedir): a converted state keeps whatever the
      // user had - stateVersionConvert carries this field across untouched.
      [SETTINGS.autoIncreaseLevel]: true,
      [SETTINGS.leftSwipeTag]: ARCHIVED_NAME, // options from existing tags; archived by default. Dangling tag is healed in reduce.ts

      [SETTINGS.remindersEnabled]: true,
      [SETTINGS.remindersSmartTime]: true, // based on last month of tests history
      [SETTINGS.remindersList]: [],

      [SETTINGS.translations]: getDefaultTranslations(langCode), //dont need id for now, just user provided name
      [SETTINGS.homeScreenStatsType]: "auto", //dont need id for now, just user provided name
      [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS.verses,
      [SETTINGS.trainModesList]: getDefaultTrainModes(langCode),
      [SETTINGS.activeTrainModeId]: getDefaultTrainModes(langCode)[0].id
    }
  };
};

export const createAppState009: () => AppStateModel009 = () => {
  const phoneLangCode = getLocales()[0].languageCode;
  const langCode = phoneLangCode === "uk" ? LANGCODE.ua : LANGCODE.en;
  return {
    version: VERSION,
    lastChange: 0,
    lastBackup: 0,
    dateSyncTry: 0,
    dateSyncSuccess: 0,
    apiVersion: API_VERSION,
    userData: {
      userId: null,
      userName: null,
      userPicture: null,
      birthDate: null,
      authToken: null,
      loginType: null,
      updateMessages: [
        //TODO add defaults ones here
      ],
      feedBackMessages: []
    },
    passages: [],
    testsActive: [],
    testsHistory: [],
    filters: {
      tags: [ARCHIVED_NAME],
      selectedLevels: [],
      maxLevels: [],
      translations: []
    },
    sort: SORTINGOPTION.address,
    statsDateRange: {
      from: 0,
      to: -1
    },
    settings: {
      [SETTINGS.langCode]: langCode,
      [SETTINGS.theme]: THEMETYPE.auto,
      [SETTINGS.devModeEnabled]: false,
      [SETTINGS.devModeActivationTime]: null,
      [SETTINGS.chapterNumbering]: "vestern",
      [SETTINGS.hapticsEnabled]: true,
      [SETTINGS.soundsEnabled]: true,
      [SETTINGS.compressOldTestsData]: true,
      [SETTINGS.autoIncreaseLevel]: false,
      [SETTINGS.leftSwipeTag]: ARCHIVED_NAME, // options from existing tags; archived by default. Dangling tag is healed in reduce.ts

      [SETTINGS.remindersEnabled]: true,
      [SETTINGS.remindersSmartTime]: true, // based on last month of tests history
      [SETTINGS.remindersList]: [],

      [SETTINGS.translations]: getDefaultTranslations(langCode), //dont need id for now, just user provided name
      [SETTINGS.homeScreenStatsType]: "auto", //dont need id for now, just user provided name
      [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS.verses,
      [SETTINGS.trainModesList]: getDefaultTrainModes(langCode),
      [SETTINGS.activeTrainModeId]: getDefaultTrainModes(langCode)[0].id
    }
  };
};

export const createAppState: () => AppStateModel = () => {
  try {
    return createAppState010();
  } catch (err) {
    throw new Error(`Error: ${err}`);
  }
};

// A shipped translation's local id is stored on every passage that uses it
// (`verseTranslation`), so these numbers are a promise: 1 and 2 are what every
// install made before 0.1.1 already carries and can never be renumbered, and a
// new source takes the next free number. Ids the user's own translations get
// come from `genId`, which cannot reach down here.
export const SHIPPED_TRANSLATION_IDS: Record<string, number> = {
  esv: 1,
  "ukr-hom": 3,
  "ukr-kul": 4,
  "ukr-ogi": 5,
  "ukr-turk": 6,
  "rus-syn": 7
};

// The translation list a fresh install starts with: every bundled source, in
// the catalogue's own order, which is the order every list of them is offered
// in. Only an English install marks a default (ESV); a Ukrainian one leaves the
// choice open, because the add-passage flow asks which translation to use
// anyway - and the first entry is what it preselects, which is why the order is
// the catalogue's rather than each screen's.
export const getDefaultTranslations: (lang: LANGCODE) => TranslationModel[] = (
  lang
) =>
  BUNDLED_TRANSLATION_SOURCES.map((source) => ({
    id: SHIPPED_TRANSLATION_IDS[source.sourceId],
    editable: false,
    name: source.title,
    sourceId: source.sourceId,
    addressLanguage: source.language,
    isDefault: source.sourceId === "esv" && lang === LANGCODE.en
  }));

export const getDefaultTrainModes: (lang: LANGCODE) => TrainModeModel[] = (
  lang
) => {
  return [
    {
      id: DEFAULT_TRAINMODE_ID,
      editable: false,
      name: createT(lang)("DefaultTrainModeName"),
      enabled: true,
      length: TEST_LIST_NUMBER,
      translation: 0, //its "other" language in case if there are passages in several translations
      includeTags: [],
      excludeTags: [ARCHIVED_NAME],
      testAsLevel: null,
      sort: SORTINGOPTION.oldestToTrain
    }
  ];
};

export const createPassage009: (
  address: AddressType,
  text?: string,
  translation?: number,
  ownnerId?: string
) => PassageModel = (address, text, translation, ownerId) => {
  const birthTime = new Date().getTime();
  return {
    id: genId(),
    ownerId: ownerId || null,
    address: address,
    // `translation` is one of the user's translation ids, and the source it
    // names is only resolvable against their settings, which a factory does not
    // have. So this is the KJV count, and `PassageEditor` - the one place a
    // passage's address is actually picked - writes the real one.
    versesNumber: Address.versesCount(address, null),
    verseText: text || "",
    verseTranslation: translation || null,
    dateCreated: birthTime,
    dateEdited: birthTime,
    dateTested: 0,
    minIntervalDaysNum: null,
    selectedLevel: PASSAGELEVEL.l1,
    maxLevel: PASSAGELEVEL.l1,
    upgradeDates: {
      [PASSAGELEVEL.l1]: birthTime,
      [PASSAGELEVEL.l2]: 0,
      [PASSAGELEVEL.l3]: 0,
      [PASSAGELEVEL.l4]: 0,
      [PASSAGELEVEL.l5]: 0
    },
    isNewLevelAwalible: false,
    tags: [],
    isReminderOn: false,
    isCollapsed: false
  };
};

export const createPassage = createPassage009;

export const createTest: (
  sessionId: number,
  passageId: number,
  level: PASSAGELEVEL,
  userId?: number
) => TestModel = (sessionId, passageId, level, userId) => {
  const selectedLevelMatrix = (pLevel: PASSAGELEVEL) => {
    switch (pLevel) {
      case PASSAGELEVEL.l1:
        return Math.random() > 0.5 ? TESTLEVEL.l10 : TESTLEVEL.l11;
      case PASSAGELEVEL.l2:
        return Math.random() > 0.5 ? TESTLEVEL.l20 : TESTLEVEL.l21;
      case PASSAGELEVEL.l3:
        return TESTLEVEL.l30;
      case PASSAGELEVEL.l4:
        return TESTLEVEL.l40;
      case PASSAGELEVEL.l5:
        return TESTLEVEL.l50;
    }
  };
  return {
    i: genId(),
    si: sessionId,
    pi: passageId,
    ui: userId || null,
    td: [],
    f: false,
    l: selectedLevelMatrix(level),
    d: {},
    en: null,
    et: [],
    wa: [],
    wp: [],
    ww: []
  };
};

export const createAddress: () => AddressType = () => {
  return {
    bookIndex: NaN,
    startChapterNum: NaN,
    startVerseNum: NaN,
    endChapterNum: NaN,
    endVerseNum: NaN
  };
};

export const createTranslation: (lang?: LANGCODE) => TranslationModel = (
  lang = LANGCODE.en
) => {
  return {
    id: genId(),
    addressLanguage: lang,
    name: createT(lang)("NewTranslationName"),
    editable: true,
    isDefault: false,
    //a translation the user names has no text source: its verses are typed
    sourceId: null
  };
};

export const createReminder: () => ReminderModel = () => {
  return {
    id: genId(),
    days: {
      dayMO: true,
      dayTU: true,
      dayWE: true,
      dayTH: true,
      dayFR: true,
      daySA: true,
      daySU: true
    },
    timeInSec: 28800,
    enabled: true
  };
};

export const createTrainMode: (
  lang: LANGCODE,
  translationId?: number
) => TrainModeModel = (lang, translationId) => {
  return {
    id: genId(),
    editable: true,
    name: createT(lang)("NewTrainModeName"),
    enabled: true,
    length: 10,
    translation: translationId || null,
    includeTags: [],
    excludeTags: [],
    testAsLevel: null,
    sort: SORTINGOPTION.oldestToTrain
  };
};

/* initials archive */

export const createPassage008: (
  address: AddressType,
  text?: string,
  translation?: number,
  ownnerId?: number
) => PassageModel008 = (address, text, translation, ownerId) => {
  const birthTime = new Date().getTime();
  return {
    id: genId(),
    ownerId: ownerId || null,
    address: address,
    // an archived factory: it reproduces what a version-008 passage was, so it
    // counts the way that version counted and is not brought up to date
    versesNumber: Address.versesCount(address, null),
    verseText: text || "",
    verseTranslation: translation || null,
    dateCreated: birthTime,
    dateEdited: birthTime,
    dateTested: 0,
    minIntervalDaysNum: null,
    selectedLevel: PASSAGELEVEL.l1,
    maxLevel: PASSAGELEVEL.l1,
    isNewLevelAwalible: false,
    tags: [],
    isReminderOn: false,
    isCollapsed: false
  };
};

export const createAppState008: () => AppStateModel008 = () => {
  const phoneLangCode = getLocales()[0].languageCode;
  const langCode = phoneLangCode === "uk" ? LANGCODE.ua : LANGCODE.en;
  return {
    version: VERSION,
    lastChange: 0,
    lastBackup: 0,
    dateSyncTry: 0,
    dateSyncSuccess: 0,
    apiVersion: API_VERSION,
    passages: [],
    testsActive: [],
    testsHistory: [],
    userId: null,
    filters: {
      tags: [ARCHIVED_NAME],
      selectedLevels: [],
      maxLevels: [],
      translations: []
    },
    sort: SORTINGOPTION.address,
    settings: {
      [SETTINGS.langCode]: langCode,
      [SETTINGS.theme]: THEMETYPE.auto,
      devMode: false,
      [SETTINGS.chapterNumbering]: "vestern",
      [SETTINGS.hapticsEnabled]: true,
      [SETTINGS.soundsEnabled]: true,
      [SETTINGS.compressOldTestsData]: true,
      // The pre-rename spelling this version stored; not an enum member any more.
      autoIncreeseLevel: false,
      [SETTINGS.leftSwipeTag]: ARCHIVED_NAME, // options from existing tags; archived by default. Dangling tag is healed in reduce.ts

      [SETTINGS.remindersEnabled]: true,
      [SETTINGS.remindersSmartTime]: true, // based on last month of tests history
      [SETTINGS.remindersList]: [],

      [SETTINGS.translations]: getDefaultTranslations(langCode), //dont need id for now, just user provided name
      [SETTINGS.homeScreenStatsType]: "auto", //dont need id for now, just user provided name
      [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS.verses,
      [SETTINGS.trainModesList]: getDefaultTrainModes(langCode),
      [SETTINGS.activeTrainModeId]: getDefaultTrainModes(langCode)[0].id
    }
  };
};

export const createAppState007: () => AppStateModel007 = () => {
  const phoneLangCode = getLocales()[0].languageCode;
  const langCode = phoneLangCode === "uk" ? LANGCODE.ua : LANGCODE.en;
  return {
    version: VERSION,
    lastChange: 0,
    dateSyncTry: 0,
    dateSyncSuccess: 0,
    apiVersion: API_VERSION,
    passages: [],
    testsActive: [],
    testsHistory: [],
    userId: null,
    filters: {
      tags: [ARCHIVED_NAME],
      selectedLevels: [],
      maxLevels: [],
      translations: []
    },
    sort: SORTINGOPTION.address,
    settings: {
      [SETTINGS.langCode]: langCode,
      [SETTINGS.theme]: THEMETYPE.auto,
      devMode: false,
      [SETTINGS.chapterNumbering]: "vestern",
      [SETTINGS.hapticsEnabled]: true,
      [SETTINGS.soundsEnabled]: true,
      [SETTINGS.compressOldTestsData]: true,
      // The pre-rename spelling this version stored; not an enum member any more.
      autoIncreeseLevel: false,
      [SETTINGS.leftSwipeTag]: ARCHIVED_NAME, // options from existing tags; archived by default. Dangling tag is healed in reduce.ts

      [SETTINGS.remindersEnabled]: true,
      [SETTINGS.remindersSmartTime]: true, // based on last month of tests history
      [SETTINGS.remindersList]: [],

      [SETTINGS.trainModesList]: [],

      [SETTINGS.translations]: getDefaultTranslations(langCode), //dont need id for now, just user provided name
      [SETTINGS.homeScreenStatsType]: "auto", //dont need id for now, just user provided name
      [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS.verses
    }
  };
};

export const createAppState006: () => AppStateModel006 = () => {
  const phoneLangCode = getLocales()[0].languageCode;
  const langCode = phoneLangCode === "uk" ? LANGCODE.ua : LANGCODE.en;
  return {
    version: VERSION,
    lastChange: 0,
    langCode: langCode,
    dateSyncTry: 0,
    dateSyncSuccess: 0,
    theme: "auto",
    apiVersion: API_VERSION,
    chapterNumbering: "vestern",
    passages: [],
    testsActive: [],
    testsHistory: [],
    reminderTimes: [],
    userId: null,
    devMode: false,
    filters: {
      tags: [ARCHIVED_NAME],
      selectedLevels: [],
      maxLevels: []
    },
    sort: SORTINGOPTION.address
  };
};

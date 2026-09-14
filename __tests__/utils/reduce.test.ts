import {
  ARCHIVED_NAME,
  LANGCODE,
  PASSAGELEVEL,
  SORTINGOPTION,
  STUDY_ONE_REPEATS,
  SETTINGS,
  THEMETYPE
} from "../../src/constants";
import {
  createAddress,
  createAppState,
  createPassage,
  createTest
} from "../../src/initials";
import { ActionName, PassageModel } from "../../src/models";
import { reduce } from "../../src/utils/reduce";

describe("reducer must return valid state for every call", () => {
  const testState = createAppState();
  const newPassage = createPassage(createAddress(), "test passage test");
  const verseList = [
    {
      ...createPassage(
        {
          ...createAddress(),
          bookIndex: 0,
          startChapterNum: 0,
          startVerseNum: 0
        },
        "test passage test 1"
      ),
      selectedLevel: PASSAGELEVEL.l1
    },
    {
      ...createPassage(
        {
          ...createAddress(),
          bookIndex: 0,
          startChapterNum: 0,
          startVerseNum: 1
        },
        "test passage test 2"
      ),
      selectedLevel: PASSAGELEVEL.l2
    },
    {
      ...createPassage(
        {
          ...createAddress(),
          bookIndex: 0,
          startChapterNum: 0,
          startVerseNum: 2
        },
        "test passage test 3"
      ),
      selectedLevel: PASSAGELEVEL.l3
    },
    {
      ...createPassage(
        {
          ...createAddress(),
          bookIndex: 0,
          startChapterNum: 0,
          startVerseNum: 3
        },
        "test passage test 4"
      ),
      selectedLevel: PASSAGELEVEL.l4
    },
    {
      ...createPassage(
        {
          ...createAddress(),
          bookIndex: 0,
          startChapterNum: 0,
          startVerseNum: 4
        },
        "test passage test 5"
      ),
      selectedLevel: PASSAGELEVEL.l5
    }
  ] as PassageModel[];

  it("reducer should work", () => {
    const toggledLangState = reduce(testState, {
      name: ActionName.setLang,
      payload: LANGCODE.ua
    });
    expect(toggledLangState?.settings.langCode).toBe(LANGCODE.ua);
  });

  it("changes the language when nothing is left to be default in it", () => {
    // the default train mode follows the interface language by moving to the
    // default translation - and there may be no translation in that language at
    // all, and reaching into nothing throws and takes the language switch with it
    const noUkrainian = {
      ...testState,
      settings: {
        ...testState.settings,
        langCode: LANGCODE.en,
        translations: testState.settings.translations.filter(
          (tr) => tr.addressLanguage === LANGCODE.en
        )
      }
    };
    expect(noUkrainian.settings.translations.length).toBeGreaterThan(0);
    const switched = reduce(noUkrainian, {
      name: ActionName.setLang,
      payload: LANGCODE.ua
    });
    expect(switched?.settings.langCode).toBe(LANGCODE.ua);
    // the mode keeps the translation it had, which is the one still there
    expect(switched?.settings.trainModesList[0].translation).toBe(
      noUkrainian.settings.trainModesList[0].translation
    );
  });

  it("should be able to add or edit passage", () => {
    const reducerResult = reduce(testState, {
      name: ActionName.setPassage,
      payload: newPassage
    });

    expect(reducerResult?.passages[0].id).toBe(newPassage.id);
    if (reducerResult) {
      const reducerResult2 = reduce(reducerResult, {
        name: ActionName.setPassage,
        payload: { ...newPassage, verseText: "changed verse text" }
      });
      expect(reducerResult2?.passages[0].verseText).toBe("changed verse text");
    }
  });
  it("should change verse list", () => {
    const changesVListResult = reduce(testState, {
      name: ActionName.setPassagesList,
      payload: verseList
    });
    expect(changesVListResult?.passages.length).toBe(verseList.length);
  });
  const afterGeneratingTests = reduce(
    { ...testState, passages: verseList },
    { name: ActionName.generateTests }
  );
  it("should be able to generate tests", () => {
    expect(afterGeneratingTests?.testsActive.length).toBeGreaterThan(0);
  });
  it("should be ablue to finish tests", () => {
    const finishedTests = afterGeneratingTests?.testsActive.map((t) => {
      return { ...t, f: true };
    });
    if (finishedTests && afterGeneratingTests) {
      const afterFinishingTests = reduce(
        { ...afterGeneratingTests },
        { name: ActionName.finishTesting, payload: { tests: finishedTests } }
      );
      expect(afterFinishingTests?.testsHistory.length).toBeGreaterThan(0);
    }
  });
  it("should toggle filter correctly", () => {
    const testFilterList = {
      tag: "asd",
      selectedLevel: PASSAGELEVEL.l1,
      maxLevel: PASSAGELEVEL.l1,
      translationId: 0
    };
    const afterTogglingFilters = reduce(testState, {
      name: ActionName.toggleFilter,
      payload: testFilterList
    });
    if (afterTogglingFilters !== null) {
      expect(afterTogglingFilters?.filters).toMatchObject({
        tags: [ARCHIVED_NAME, testFilterList.tag],
        selectedLevels: [testFilterList.selectedLevel],
        maxLevels: [testFilterList.maxLevel],
        translations: []
      });
      const afterTogglingFiltersTwice = reduce(afterTogglingFilters, {
        name: ActionName.toggleFilter,
        payload: testFilterList
      });
      expect(afterTogglingFiltersTwice?.filters).toMatchObject({
        tags: [ARCHIVED_NAME],
        selectedLevels: [],
        maxLevels: [],
        translations: []
      });
    }
  });
  it("changes settings param", () => {
    const changedSettings = reduce(testState, {
      name: ActionName.setSettingsParam,
      payload: {
        param: SETTINGS.langCode,
        value: LANGCODE.ua
      }
    });
    expect(changedSettings?.settings.langCode).toBe(LANGCODE.ua);
  });

  it("heals a dangling left-swipe tag when its tag disappears", () => {
    const taggedPassage = {
      ...createPassage(createAddress(), "tagged passage"),
      tags: ["custom"]
    };
    const withPassage = reduce(testState, {
      name: ActionName.setPassage,
      payload: taggedPassage
    });
    const withSwipeTag =
      withPassage &&
      reduce(withPassage, {
        name: ActionName.setLeftSwipeTag,
        payload: "custom"
      });
    // tag still exists on a passage → kept
    expect(withSwipeTag?.settings.leftSwipeTag).toBe("custom");
    // remove the tag from the only passage that carried it → must fall back
    const afterUntag =
      withSwipeTag &&
      reduce(withSwipeTag, {
        name: ActionName.setPassage,
        payload: { ...taggedPassage, tags: [] }
      });
    expect(afterUntag?.settings.leftSwipeTag).toBe(ARCHIVED_NAME);
  });

  // A drill fills testsActive and touches nothing else. The point of the
  // assertions on settings is that a study session must not hijack the active
  // train mode the way ActionName.generateTests deliberately does.
  it("generates a study-one session without disturbing the train modes", () => {
    const studied = verseList[0];
    const before = { ...testState, passages: verseList };
    const after = reduce(before, {
      name: ActionName.generateStudyOneTests,
      payload: { passageId: studied.id }
    });
    expect(after?.testsActive.length).toBe(STUDY_ONE_REPEATS);
    expect(after?.testsActive.every((t) => t.pi === studied.id)).toBe(true);
    expect(after?.settings.activeTrainModeId).toBe(
      before.settings.activeTrainModeId
    );
    expect(after?.settings.trainModesList).toEqual(
      before.settings.trainModesList
    );
    // The reducer deep-clones nothing, so the parts an action did not touch come
    // back by identity, not by value.
    expect(after?.passages).toBe(before.passages);
  });

  it("is a no-op when the passage to study is gone", () => {
    const before = { ...testState, passages: verseList };
    expect(
      reduce(before, {
        name: ActionName.generateStudyOneTests,
        payload: { passageId: -1 }
      })
    ).toBe(null);
  });

  // No action ends in a JSON.parse(JSON.stringify(state)). These two hold both
  // halves of that: the untouched parts come back by identity, and nothing
  // writes into the state React has already rendered.
  describe("no deep clone of the whole state", () => {
    it("hands back the untouched parts of the state by identity", () => {
      const before = {
        ...testState,
        passages: verseList,
        testsHistory: [
          ...createAppState().testsHistory,
          {
            ...createTest(1, verseList[0].id, PASSAGELEVEL.l1),
            td: [[0, new Date().getTime()]]
          }
        ]
      };
      const after = reduce(before, {
        name: ActionName.setSorting,
        payload: SORTINGOPTION.address
      });
      expect(after?.sort).toBe(SORTINGOPTION.address);
      // a sort change copies nothing else — history is the big one
      expect(after?.passages).toBe(before.passages);
      expect(after?.testsHistory).toBe(before.testsHistory);
      expect(after?.settings).toBe(before.settings);
    });

    it("does not write into the previous state's settings object", () => {
      // setPassage builds a new top-level state but keeps the previous
      // `settings` reference, so a post-switch heal that assigns into it writes
      // into the state React has already rendered. Nothing here reaches `before`.
      const before = {
        ...testState,
        passages: [],
        settings: {
          ...testState.settings,
          leftSwipeTag: "gone",
          devModeEnabled: true,
          devModeActivationTime: 1
        }
      };
      const settingsBefore = { ...before.settings };
      const after = reduce(before, {
        name: ActionName.setPassage,
        payload: newPassage
      });
      // the heals still happen, on a copy
      expect(after?.settings.leftSwipeTag).toBe(ARCHIVED_NAME);
      expect(after?.settings.devModeEnabled).toBe(false);
      expect(after?.settings.devModeActivationTime).toBe(null);
      expect(after?.settings).not.toBe(before.settings);
      // and the state that was handed in is untouched
      expect(before.settings).toEqual(settingsBefore);
    });

    it("skips the dangling-tag scan when neither passages nor settings moved", () => {
      // The tag heal walks every passage; only a passage or settings change can
      // strand the tag, so an unrelated action must leave settings by identity
      // even while the tag is dangling.
      const before = {
        ...testState,
        passages: [],
        settings: { ...testState.settings, leftSwipeTag: "gone" }
      };
      const after = reduce(before, {
        name: ActionName.setSorting,
        payload: SORTINGOPTION.maxLevel
      });
      expect(after?.settings).toBe(before.settings);
      expect(after?.settings.leftSwipeTag).toBe("gone");
    });
  });
});

/**
 * The order every screen offers translations in. A state written by an older
 * build - or restored from a backup taken by one - carries the order that build
 * used, so the reducer puts it right rather than the six rendering sites each
 * remembering to sort.
 */
describe("the translation order is healed, not converted", () => {
  const shuffled = () => {
    const state = createAppState();
    return {
      ...state,
      settings: {
        ...state.settings,
        translations: [...state.settings.translations].reverse()
      }
    };
  };

  it("puts a list written in an older order back", () => {
    const healed = reduce(shuffled(), {
      name: ActionName.setTheme,
      payload: THEMETYPE.dark
    });
    expect(healed?.settings.translations.map((tr) => tr.sourceId)).toEqual(
      createAppState().settings.translations.map((tr) => tr.sourceId)
    );
  });

  it("leaves the settings object alone when the order is already right", () => {
    const state = createAppState();
    const unchanged = reduce(state, {
      name: ActionName.setTheme,
      payload: state.settings.theme
    });
    expect(unchanged?.settings.translations).toBe(state.settings.translations);
  });
});

/**
 * A try is one attempt at one test: it opens when the question is put and closes
 * when it is answered. Timed in the screen's render body instead, a duration is
 * the gap between two renders — on a level where typing re-renders per
 * keystroke, zero.
 */
describe("a try is one attempt, timed by the reducer", () => {
  const NOW = 1_700_000_000_000;
  const sessionWithOneTest = () => {
    const passage = {
      ...createPassage(createAddress(), "test passage test"),
      selectedLevel: PASSAGELEVEL.l1,
      maxLevel: PASSAGELEVEL.l3
    };
    const test = createTest(1, passage.id, PASSAGELEVEL.l1);
    const state = createAppState();
    return {
      passage,
      test,
      state: { ...state, passages: [passage], testsActive: [test] }
    };
  };

  beforeEach(() => {
    jest.useFakeTimers();
    jest.setSystemTime(NOW);
  });
  afterEach(() => {
    jest.useRealTimers();
  });

  it("opens a try on the test being shown", () => {
    const { state, test } = sessionWithOneTest();
    const shown = reduce(state, {
      name: ActionName.startTestTry,
      payload: { testId: test.i }
    });
    expect(shown?.testsActive[0].td).toEqual([[NOW]]);
  });

  it("leaves the state untouched when the attempt is already running", () => {
    const { state, test } = sessionWithOneTest();
    const shown = reduce(state, {
      name: ActionName.startTestTry,
      payload: { testId: test.i }
    });
    jest.setSystemTime(NOW + 5000);
    expect(
      reduce(shown as NonNullable<typeof shown>, {
        name: ActionName.startTestTry,
        payload: { testId: test.i }
      })
    ).toBeNull();
  });

  it("never re-times a test that is already answered", () => {
    const { state, test } = sessionWithOneTest();
    const finished = {
      ...state,
      testsActive: [{ ...test, f: true, td: [[NOW - 9000, NOW - 5000]] }]
    };
    expect(
      reduce(finished, {
        name: ActionName.startTestTry,
        payload: { testId: test.i }
      })
    ).toBeNull();
  });

  it("closes the open try on an answer and records the time it took", () => {
    const { state, test } = sessionWithOneTest();
    const shown = reduce(state, {
      name: ActionName.startTestTry,
      payload: { testId: test.i }
    }) as NonNullable<ReturnType<typeof reduce>>;
    jest.setSystemTime(NOW + 4000);
    const answered = reduce(shown, {
      name: ActionName.updateTest,
      payload: { test: shown.testsActive[0], isRight: true }
    });
    expect(answered?.testsActive[0].td).toEqual([[NOW, NOW + 4000]]);
  });

  it("does not put a third number into a try that is already closed", () => {
    const { state, test } = sessionWithOneTest();
    const closed = {
      ...state,
      testsActive: [{ ...test, td: [[NOW - 9000, NOW - 5000]] }]
    };
    const answered = reduce(closed, {
      name: ActionName.updateTest,
      payload: { test: closed.testsActive[0], isRight: false }
    });
    expect(answered?.testsActive[0].td).toEqual([[NOW - 9000, NOW - 5000]]);
  });

  it("gives a wrong answer its own try rather than one long one", () => {
    const { state, test } = sessionWithOneTest();
    const shown = reduce(state, {
      name: ActionName.startTestTry,
      payload: { testId: test.i }
    }) as NonNullable<ReturnType<typeof reduce>>;
    jest.setSystemTime(NOW + 4000);
    const wrong = reduce(shown, {
      name: ActionName.updateTest,
      payload: { test: shown.testsActive[0], isRight: false }
    }) as NonNullable<ReturnType<typeof reduce>>;
    // the user comes back to it a minute later, having answered others
    jest.setSystemTime(NOW + 64000);
    const shownAgain = reduce(wrong, {
      name: ActionName.startTestTry,
      payload: { testId: test.i }
    }) as NonNullable<ReturnType<typeof reduce>>;
    jest.setSystemTime(NOW + 68000);
    const right = reduce(shownAgain, {
      name: ActionName.updateTest,
      payload: { test: shownAgain.testsActive[0], isRight: true }
    });
    expect(right?.testsActive[0].td).toEqual([
      [NOW, NOW + 4000],
      [NOW + 64000, NOW + 68000]
    ]);
  });

  it("closes whatever is still open when the session is committed", () => {
    const { state, test } = sessionWithOneTest();
    const shown = reduce(state, {
      name: ActionName.startTestTry,
      payload: { testId: test.i }
    }) as NonNullable<ReturnType<typeof reduce>>;
    jest.setSystemTime(NOW + 7000);
    const finished = reduce(shown, {
      name: ActionName.finishTesting,
      payload: { tests: shown.testsActive }
    });
    expect(finished?.testsHistory[0].td).toEqual([[NOW, NOW + 7000]]);
  });
});

/**
 * Picking a level while a test is on screen re-asks that one test at the chosen
 * level. Unlike a downgrade it is a choice, not a failure: no error, no history
 * record, and the level the passage has earned is left where it was.
 */
describe("a test can be re-asked at another level", () => {
  const sessionAt = (selected: PASSAGELEVEL, max: PASSAGELEVEL) => {
    const passage = {
      ...createPassage(
        {
          ...createAddress(),
          bookIndex: 0,
          startChapterNum: 0,
          startVerseNum: 0,
          endChapterNum: null,
          endVerseNum: null
        },
        "test passage test one two three"
      ),
      selectedLevel: selected,
      maxLevel: max
    };
    const test = createTest(1, passage.id, selected);
    const state = createAppState();
    return {
      passage,
      test,
      state: { ...state, passages: [passage], testsActive: [test] }
    };
  };

  it("regenerates the test in place and moves the selected level", () => {
    const { state, test } = sessionAt(PASSAGELEVEL.l3, PASSAGELEVEL.l4);
    const releveled = reduce(state, {
      name: ActionName.restartTestAtLevel,
      payload: { test, level: PASSAGELEVEL.l1 }
    });
    expect(releveled?.testsActive).toHaveLength(1);
    expect(releveled?.testsActive[0].i).not.toBe(test.i);
    expect(releveled?.passages[0].selectedLevel).toBe(PASSAGELEVEL.l1);
  });

  it("goes up as readily as down", () => {
    const { state, test } = sessionAt(PASSAGELEVEL.l1, PASSAGELEVEL.l4);
    const releveled = reduce(state, {
      name: ActionName.restartTestAtLevel,
      payload: { test, level: PASSAGELEVEL.l4 }
    });
    expect(releveled?.passages[0].selectedLevel).toBe(PASSAGELEVEL.l4);
  });

  it("records no error and files nothing to history", () => {
    const { state, test } = sessionAt(PASSAGELEVEL.l3, PASSAGELEVEL.l4);
    const releveled = reduce(state, {
      name: ActionName.restartTestAtLevel,
      payload: { test, level: PASSAGELEVEL.l1 }
    });
    expect(releveled?.testsHistory).toHaveLength(0);
    expect(releveled?.testsActive[0].en).toBeNull();
    expect(releveled?.testsActive[0].et).toEqual([]);
  });

  it("leaves the level the passage has earned alone", () => {
    const { state, test } = sessionAt(PASSAGELEVEL.l3, PASSAGELEVEL.l4);
    const releveled = reduce(state, {
      name: ActionName.restartTestAtLevel,
      payload: { test, level: PASSAGELEVEL.l1 }
    });
    expect(releveled?.passages[0].maxLevel).toBe(PASSAGELEVEL.l4);
  });

  it("refuses a level the passage has not earned", () => {
    const { state, test } = sessionAt(PASSAGELEVEL.l1, PASSAGELEVEL.l2);
    expect(
      reduce(state, {
        name: ActionName.restartTestAtLevel,
        payload: { test, level: PASSAGELEVEL.l5 }
      })
    ).toBeNull();
  });

  it("does nothing when the level picked is the one already running", () => {
    const { state, test } = sessionAt(PASSAGELEVEL.l2, PASSAGELEVEL.l4);
    expect(
      reduce(state, {
        name: ActionName.restartTestAtLevel,
        payload: { test, level: PASSAGELEVEL.l2 }
      })
    ).toBeNull();
  });
});

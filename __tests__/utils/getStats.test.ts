import {
  PASSAGELEVEL,
  SETTINGS,
  STATSMETRICS,
  TESTLEVEL
} from "../../src/constants";
import { AppStateModel, PassageModel, TestModel } from "../../src/models";
import {
  getAppStats,
  getMaxStroke,
  getPassageStats,
  getStroke,
  getWeeklyStats
} from "../../src/utils/getStats";

describe("stats should work", () => {
  const testHistory = [
    {
      i: 333,
      si: 123123,
      pi: 212610751,
      td: [[0, new Date(new Date().getTime() - 1000 * 60 * 60 * 24).getTime()]],
      // ui: null,
      f: true,
      l: TESTLEVEL.l10,
      //d: undefined,
      en: 0,
      et: [],
      wa: [],
      wp: [],
      ww: []
    },
    {
      i: 334,
      si: 323213,
      pi: 212610751,
      td: [[0, new Date().getTime()]],
      f: true,
      l: TESTLEVEL.l10,
      en: 0,
      et: [],
      wa: [],
      wp: [],
      ww: []
    }
  ];
  const testStatsState = {
    passages: [
      {
        id: 212610751,
        ownerId: null,
        address: {
          bookIndex: 44,
          startChapterNum: 7,
          startVerseNum: 27,
          endChapterNum: null,
          endVerseNum: null
        },
        upgradeDates: {
          [PASSAGELEVEL.l1]: 1687376737087,
          [PASSAGELEVEL.l2]: 0,
          [PASSAGELEVEL.l3]: 0,
          [PASSAGELEVEL.l4]: 0,
          [PASSAGELEVEL.l5]: 0
        },
        versesNumber: 1,
        verseText:
          "Знаємо, що тим, які люблять Бога, котрі покликані за Його постановою, все сприяє до добра.",
        verseTranslation: null,
        dateCreated: 1684352164930,
        dateEdited: 1687498016447,
        dateTested: 1687376737087,
        minIntervalDaysNum: null,
        selectedLevel: 3,
        maxLevel: 3,
        isNewLevelAwalible: false,
        tags: [],
        isReminderOn: false,
        isCollapsed: false
      } as PassageModel
    ],
    testsHistory: testHistory,
    settings: {
      [SETTINGS.homeScreenWeeklyMetric]: STATSMETRICS.sesstions
    }
  } as never as AppStateModel;

  it("get stroke", () => {
    const emptyStroke = getStroke([]);
    expect(emptyStroke.length).toBe(0);
    const justStroke = getStroke(testHistory as never as TestModel[]);
    expect(justStroke.length).toBe(2);
    expect(justStroke.today).toBe(true);
  });

  it("get max stroke (record consecutive-day run)", () => {
    expect(getMaxStroke([])).toBe(0);
    // testHistory spans yesterday + today → two consecutive days
    expect(getMaxStroke(testHistory as never as TestModel[])).toBe(2);
  });

  it("caps the most-often address errors at 10", () => {
    const manyAddressErrors = Array.from({ length: 12 }, (_, i) => ({
      bookIndex: 0,
      startChapterNum: 0,
      startVerseNum: i,
      endChapterNum: null,
      endVerseNum: null
    }));
    const cappedState = {
      passages: [
        {
          id: 1,
          address: manyAddressErrors[0],
          verseText: "word one two",
          versesNumber: 1,
          tags: []
        }
      ],
      testsHistory: [
        {
          i: 1,
          si: 1,
          pi: 1,
          td: [[0, 1000]],
          f: true,
          l: TESTLEVEL.l11,
          en: 12,
          et: [],
          wa: manyAddressErrors,
          wp: [],
          ww: []
        }
      ],
      settings: {}
    } as never as AppStateModel;
    const passageStats = getPassageStats(
      cappedState,
      cappedState.passages[0] as PassageModel
    );
    expect(passageStats.mostOftenAdressErrors.length).toBe(10);
  });

  it("get weekly bar chart data", () => {
    const weeklyStats = getWeeklyStats(testStatsState);
    expect(weeklyStats.length).toBe(7);
    expect(weeklyStats[3]).toHaveProperty(["label"]);
  });

  it("get passage stats", () => {
    const passageStats = getPassageStats(
      testStatsState,
      testStatsState.passages[0]
    );
    expect(Object.keys(passageStats)).toMatchObject([
      "totalTimeSpentMS",
      "totalTestsNumber",
      "avgDurationMS",
      "avgDurationByLevel",
      "wordErrorsHeatMap",
      "mostOftenAdressErrors"
    ]);
    expect(passageStats.totalTestsNumber).toBe(2);
  });

  it("get app stats", () => {
    const appStats = getAppStats(testStatsState);
    expect(Object.keys(appStats)).toMatchObject([
      "absoluteScore",
      "relativeScore",
      "avgDayDuration",
      "avgDayDurationRelativePercent",
      "avgWeekDuration",
      "avgWeekDurationRelativePercent",
      "maxStroke",
      "totalTimeSpentMS",
      "totalTestsNumber",
      "avgDurationMS",
      "avgDurationByLevel",
      "avgSessionDurationMS",
      "allDaysStats"
    ]);
    expect(appStats.absoluteScore).toBe(0);
    expect(appStats.avgDayDurationRelativePercent).toBe(100);
    expect(appStats.totalTestsNumber).toBe(2);
    expect(appStats.maxStroke).toBe(2);
  });
});

/**
 * A stroke counts calendar days, and the calendar belongs to the phone. Both
 * sides are bucketed the same way, which is what these lock: whatever hour it
 * is, and however long the local day happens to be. Subtracting the day a test
 * was finished on from `now` in milliseconds instead puts a local calendar day
 * on one side and a real instant on the other, so the answer carries the user's
 * distance from UTC as well as their distance from yesterday.
 *
 * The arithmetic error itself is a function of the phone's offset, and jest
 * fixes the process timezone before a test can choose one, so these prove the
 * invariant rather than one traveller's evening.
 */
describe("a day is the phone's calendar day, not a 24-hour window", () => {
  const finishedAt = (at: number) =>
    ({
      i: at,
      si: 1,
      pi: 1,
      td: [[at - 60_000, at]],
      f: true,
      l: TESTLEVEL.l10,
      en: 0,
      et: [],
      wa: [],
      wp: [],
      ww: []
    }) as never as TestModel;

  /** a moment on a local calendar day, walked in days rather than in hours */
  const localDayAt = (daysAgo: number, hour: number, minute = 30) => {
    const d = new Date();
    d.setHours(hour, minute, 0, 0);
    d.setDate(d.getDate() - daysAgo);
    return d.getTime();
  };

  afterEach(() => {
    jest.useRealTimers();
  });

  it("counts a session as today's at every hour of the day", () => {
    jest.useFakeTimers();
    for (let hour = 0; hour < 24; hour++) {
      const trainedAt = localDayAt(0, hour);
      jest.setSystemTime(trainedAt + 60_000);
      const stroke = getStroke([finishedAt(trainedAt)]);
      expect({ hour, today: stroke.today, length: stroke.length }).toEqual({
        hour,
        today: true,
        length: 1
      });
    }
  });

  it("does not count last night's session as today's, but keeps the run", () => {
    jest.useFakeTimers();
    jest.setSystemTime(localDayAt(0, 9));
    const stroke = getStroke([
      finishedAt(localDayAt(1, 23)),
      finishedAt(localDayAt(2, 23))
    ]);
    expect(stroke.today).toBe(false);
    expect(stroke.length).toBe(2);
  });

  it("does not break a run over a day that is not 24 hours long", () => {
    // A year of late-night sessions spans whatever daylight-saving changes the
    // phone's zone has, so one local day in here is 23 hours long and another 25
    const DAYS = 400;
    jest.useFakeTimers();
    jest.setSystemTime(localDayAt(0, 23) + 60_000);
    const everyNight = Array.from({ length: DAYS }, (_, i) =>
      finishedAt(localDayAt(i, 23))
    );
    expect(getMaxStroke(everyNight)).toBe(DAYS);
    expect(getStroke(everyNight).length).toBe(DAYS);
  });

  it("breaks the run on a day that was actually missed", () => {
    jest.useFakeTimers();
    jest.setSystemTime(localDayAt(0, 12));
    const stroke = getStroke([
      finishedAt(localDayAt(0, 10)),
      finishedAt(localDayAt(1, 10)),
      // nothing on day 2
      finishedAt(localDayAt(3, 10))
    ]);
    expect(stroke.length).toBe(2);
  });
});

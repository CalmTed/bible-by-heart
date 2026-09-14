import { AddressType, AppStateModel, PassageModel, TestModel } from "../models";
import addZero from "./addZero";
import { DAY, PASSAGELEVEL, SETTINGS, STATSMETRICS } from "../constants";
import { Address } from "./address";
import { testLevelToPassageLevel } from "./levelsConvertion";
import { logger } from "./logger";

const dayInMs = DAY * 1000;

// Address errors are ranked most-frequent first and shown as a short list;
// cap it so a long history can't produce an unbounded array.
const TOP_ADDRESS_ERRORS_LIMIT = 10;

// The local calendar day a test was finished on, as a sortable string. Shared by
// getStroke and getMaxStroke so the two cannot drift on what "a day" means.
const testDayKey = (t: TestModel): string => {
  const d = new Date(t.td[t.td.length - 1][1] || 0);
  return `${addZero(d.getFullYear(), 4)}-${addZero(d.getMonth() + 1)}-${addZero(
    d.getDate()
  )}`;
};

// Which calendar day a moment falls on, counted in whole days rather than
// milliseconds. Days do not all last `dayInMs`: an hour goes missing or comes
// back twice at every daylight-saving change, so a gap measured in milliseconds
// makes neighbouring days look one apart on one side of the year and not on the
// other. Counting days answers "was that yesterday" the way a calendar does.
//
// `Date.UTC` of the LOCAL year/month/date is the trick: it takes the calendar
// fields the user sees and puts them on a timeline where every day is the same
// length, so the subtraction is exact and the offset cancels out.
const localDayNumber = (at: number): number =>
  Date.UTC(
    new Date(at).getFullYear(),
    new Date(at).getMonth(),
    new Date(at).getDate()
  ) / dayInMs;

// The same, for a day key `testDayKey` produced.
const dayKeyNumber = (key: string): number => {
  const [year, month, day] = key.split("-").map(Number);
  return Date.UTC(year, month - 1, day) / dayInMs;
};

// Unique days, first occurrence first — a Set, never an
// `arr.slice(0, i).includes(v)` per element: that allocates an array per record
// and compares O(n²) times (42 ms at 5 000 records on a desktop, and this runs
// on the home screen on every state change).
const uniqueInOrder = (values: string[]): string[] => {
  const seen = new Set<string>();
  const unique: string[] = [];
  values.forEach((v) => {
    if (!seen.has(v)) {
      seen.add(v);
      unique.push(v);
    }
  });
  return unique;
};

export const getStroke = (testHistory: TestModel[]) => {
  // Sort by a precomputed key, so the comparator does not re-flatten both
  // operands on every comparison.
  const allDays = testHistory
    .map((t) => ({ at: Math.max(...t.td.flat()), day: testDayKey(t) }))
    .sort((a, b) => b.at - a.at)
    .map((v) => v.day);
  const uniqueDays = uniqueInOrder(allDays);
  if (!uniqueDays.length) {
    return { length: 0, today: false };
  }
  // Whole days apart, not milliseconds apart. The day key names a LOCAL day but
  // `now` is a real moment, so subtracting one from the other measures the
  // user's distance from UTC as well as their distance from yesterday: west of
  // Greenwich a session at 8pm then reads as "not today" and the stroke counts
  // the day as missed.
  const today = localDayNumber(new Date().getTime());
  const dayNumbers = uniqueDays.map(dayKeyNumber);
  const isToday = dayNumbers[0] === today;
  const isYesterday = dayNumbers[0] === today - 1;
  // The stroke is the leading run of consecutive days, counted in one pass with
  // no allocation: building the whole boolean array and then dropping everything
  // from the first false on costs another O(n²) slice-includes for the same
  // answer.
  let strokeLength = 0;
  for (let i = 0; i < dayNumbers.length; i++) {
    const isUnbroken =
      i === 0
        ? isToday || isYesterday
        : dayNumbers[i - 1] - dayNumbers[i] === 1;
    if (!isUnbroken) {
      break;
    }
    strokeLength++;
  }
  return {
    length: strokeLength,
    today: isToday
  };
};

// Longest run of consecutive active days across the whole history (the record
// stroke). Mirrors getStroke's day bucketing (local calendar-day string) so the
// two agree on what "a day" and "consecutive" mean.
export const getMaxStroke: (testHistory: TestModel[]) => number = (
  testHistory
) => {
  const uniqueDayNumbers = uniqueInOrder(testHistory.map(testDayKey))
    .map(dayKeyNumber)
    .sort((a, b) => a - b);
  if (!uniqueDayNumbers.length) {
    return 0;
  }
  let maxStroke = 1;
  let currentStroke = 1;
  for (let i = 1; i < uniqueDayNumbers.length; i++) {
    const gap = uniqueDayNumbers[i] - uniqueDayNumbers[i - 1];
    if (gap === 1) {
      currentStroke++;
    } else {
      currentStroke = 1;
    }
    if (currentStroke > maxStroke) {
      maxStroke = currentStroke;
    }
  }
  return maxStroke;
};

interface DayStatsModel {
  label: string;
  number: number;
  errors: number;
}

type WeeklyStatsModel = DayStatsModel[];

const daysLabels = [
  "dayMO",
  "dayTU",
  "dayWE",
  "dayTH",
  "dayFR",
  "daySA",
  "daySU"
];

export const getWeeklyStats: (state: AppStateModel) => WeeklyStatsModel = (
  state
) => {
  const d3 = new Date();
  const timezoneoffset = d3.getTimezoneOffset() * 60 * 1000; //in MS
  const day = new Date().getDay();
  const todayWeekDay = day ? day - 1 : 6; //[0-6], 6 is sunday
  const passages = state.passages;
  const testHistory = state.testsHistory;
  const weekStats = new Array(7).fill(0).map((v, i) => {
    const selectedDay = new Date(d3.getTime() - dayInMs * (todayWeekDay - i));
    const selectedOnlyDate = new Date(
      `${selectedDay.getFullYear()}-${
        selectedDay.getMonth() + 1
      }-${selectedDay.getDate()}`
    ).getTime();
    const selectedDayActivity = testHistory.filter((t) => {
      const tryEndTime = t.td[t.td.length - 1][1] - timezoneoffset;
      return (
        tryEndTime > selectedOnlyDate && tryEndTime < selectedOnlyDate + dayInMs
      );
    });
    const versesPassageIds = selectedDayActivity.map((t) => t.pi);
    const versesNumber = versesPassageIds.reduce((partialSum, t) => {
      const passage = passages.find((p) => p.id === t);
      if (!passage) {
        return partialSum;
      }
      // the stored number is what the passage was saved with and stays that
      // way; only a passage that never got one is counted here, and then in its
      // own translation's numbering
      return (
        partialSum +
        (passage.versesNumber ||
          Address.versesCount(
            passage.address,
            state.settings.translations.find(
              (tr) => tr.id === passage.verseTranslation
            )?.sourceId
          ))
      );
    }, 0);
    const minutesNumber = Math.ceil(
      selectedDayActivity.reduce((partialSum, t) => {
        const testNumTime = t.td
          .map((td) => td[1] - td[0])
          .reduce((ps, deltaDt) => ps + deltaDt, 0);
        return partialSum + testNumTime;
      }, 0) /
        1000 /
        60
    ); //ronunding after summing to minutes
    const sessionNumber = selectedDayActivity
      .map((t) => t.si)
      .filter(
        (value, index, arr) => !arr.slice(0, index).includes(value)
      ).length;
    const metrics =
      state.settings[SETTINGS.homeScreenWeeklyMetric] === STATSMETRICS.verses
        ? versesNumber
        : state.settings[SETTINGS.homeScreenWeeklyMetric] ===
            STATSMETRICS.minutes
          ? minutesNumber
          : sessionNumber;
    const errorNumber = selectedDayActivity
      .map((t) => t.en || 0)
      .reduce((ps, s) => {
        return ps + s;
      }, 0);
    return {
      label: daysLabels[i],
      number: metrics,
      errors: errorNumber
    };
  });
  return weekStats;
};

interface testInfoByLevelModel {
  duration: number;
  number: number;
  errorRate: number;
}

interface PassageStatsModel {
  totalTimeSpentMS: number;
  totalTestsNumber: number;
  avgDurationMS: number;
  avgDurationByLevel: Record<PASSAGELEVEL, testInfoByLevelModel>;
  wordErrorsHeatMap: number[]; //i:word index,n:error number
  mostOftenAdressErrors: {
    address: AddressType;
    errorNumber: number;
  }[]; //ranked most-frequent first, capped at TOP_ADDRESS_ERRORS_LIMIT
}
export const getPassageStats: (
  state: AppStateModel,
  passage: PassageModel
) => PassageStatsModel = (state, passage) => {
  let totalTestsNumber = 0;
  const initialDataValue: testInfoByLevelModel = {
    duration: 0,
    number: 0,
    errorRate: 0
  }; //duration, level, errorRate
  let avgDurationByLevel = {
    [PASSAGELEVEL.l1]: initialDataValue,
    [PASSAGELEVEL.l2]: initialDataValue,
    [PASSAGELEVEL.l3]: initialDataValue,
    [PASSAGELEVEL.l4]: initialDataValue,
    [PASSAGELEVEL.l5]: initialDataValue
  };
  const wordErrorsHeatMap: number[] = Array(
    passage.verseText.split(" ").filter((w) => w.length).length
  ).fill(0);
  const mostOftenAdressErrors: {
    address: AddressType;
    errorNumber: number;
  }[] = [];
  state.testsHistory.forEach((th) => {
    if (th.pi === passage.id) {
      totalTestsNumber++;
      const durationMS = th.td[0][1] - th.td[0][0];
      //duration by level
      const passageLevel = testLevelToPassageLevel(th.l);
      avgDurationByLevel = {
        ...avgDurationByLevel,
        [passageLevel]: {
          duration: avgDurationByLevel[passageLevel].duration + durationMS,
          number: avgDurationByLevel[passageLevel].number + 1,
          errorRate: avgDurationByLevel[passageLevel].errorRate + (th.en || 0)
        }
      };
      if (th.ww.length) {
        th.ww.forEach(([i]) => {
          wordErrorsHeatMap[i] += 1;
        });
      }
      if (th.wa.length) {
        th.wa.forEach((a) => {
          const match = mostOftenAdressErrors.find(
            ({ address }) => Address.distance(a, address) === 0
          );
          if (match) {
            const indexMatch = mostOftenAdressErrors.indexOf(match);
            mostOftenAdressErrors[indexMatch].errorNumber += 1;
          } else {
            mostOftenAdressErrors.push({
              address: a,
              errorNumber: 1
            });
          }
        });
      }
      if (th.wp.length) {
        th.wp.forEach((p) => {
          const a = state.passages.find((passage) => passage.id === p)?.address;
          const match = a
            ? mostOftenAdressErrors.find(
                ({ address }) => Address.distance(a, address) === 0
              )
            : false;
          if (match) {
            const indexMatch = mostOftenAdressErrors.indexOf(match);
            mostOftenAdressErrors[indexMatch].errorNumber += 1;
          } else if (a) {
            mostOftenAdressErrors.push({
              address: a,
              errorNumber: 1
            });
          }
        });
      }
    }
  }); //foreach loop ends here
  const totalTimeSpentMS = Object.values(avgDurationByLevel)
    .map((i) => i.duration)
    .reduce((ps, v) => (ps += v), 0);
  const avgDurationMS = totalTimeSpentMS / totalTestsNumber;
  return {
    totalTimeSpentMS,
    totalTestsNumber,
    avgDurationMS,
    avgDurationByLevel,
    wordErrorsHeatMap,
    mostOftenAdressErrors: [...mostOftenAdressErrors]
      .sort((a, b) => b.errorNumber - a.errorNumber)
      .slice(0, TOP_ADDRESS_ERRORS_LIMIT)
  };
};

interface AppStatsModel {
  absoluteScore: number;
  relativeScore: number;
  totalTimeSpentMS: number;
  totalTestsNumber: number;
  avgDayDuration: number;
  avgDayDurationRelativePercent: number;
  avgWeekDuration: number;
  avgWeekDurationRelativePercent: number;
  maxStroke: number;
  avgDurationMS: number;
  avgDurationByLevel: Record<PASSAGELEVEL, testInfoByLevelModel>;
  avgSessionDurationMS: {
    sessionId: number;
    duration: number;
    testsNumber: number;
    errorNumber: number;
  }[];
  allDaysStats: number[];
}

export const getAppStats: (state: AppStateModel) => AppStatsModel = (state) => {
  let totalTestsNumber = 0;
  const initialDataValue: testInfoByLevelModel = {
    duration: 0,
    number: 0,
    errorRate: 0
  }; //duration, level, errorRate
  let avgDurationByLevel = {
    [PASSAGELEVEL.l1]: initialDataValue,
    [PASSAGELEVEL.l2]: initialDataValue,
    [PASSAGELEVEL.l3]: initialDataValue,
    [PASSAGELEVEL.l4]: initialDataValue,
    [PASSAGELEVEL.l5]: initialDataValue
  };
  let avgSessionDurationMS: {
    sessionId: number;
    duration: number;
    testsNumber: number;
    errorNumber: number;
  }[] = [];
  // TODO get duration get number > calculate average  ???including missing days or not???
  const allWeeksStats: number[] = [];
  const allDaysStats: number[] = [];
  state.testsHistory.forEach((th) => {
    totalTestsNumber++;
    const durationMS = th.td[0][1] - th.td[0][0];

    const weekNumber = Math.floor(th.td[0][1] / 1000 / DAY / 7);
    const dayNumber = Math.floor(th.td[0][1] / 1000 / DAY);
    if (!allDaysStats?.[dayNumber]) {
      allDaysStats[dayNumber] = durationMS;
    } else {
      allDaysStats[dayNumber] += durationMS;
    }
    if (!allWeeksStats?.[weekNumber]) {
      allWeeksStats[weekNumber] = durationMS;
    } else {
      allWeeksStats[weekNumber] += durationMS;
    }
    //duration by level
    const passageLevel = testLevelToPassageLevel(th.l);
    avgDurationByLevel = {
      ...avgDurationByLevel,
      [passageLevel]: {
        duration: avgDurationByLevel[passageLevel].duration + durationMS,
        number: avgDurationByLevel[passageLevel].number + 1,
        errorRate: avgDurationByLevel[passageLevel].errorRate + (th.en || 0)
      }
    };
    const targetSession = avgSessionDurationMS.find(
      (s) => s.sessionId === th.si
    );
    if (targetSession) {
      avgSessionDurationMS[avgSessionDurationMS.indexOf(targetSession)] = {
        ...targetSession,
        duration: targetSession.duration + durationMS,
        testsNumber: targetSession.testsNumber + 1,
        errorNumber: targetSession.errorNumber + (th.en || 0)
      };
    } else {
      avgSessionDurationMS.push({
        sessionId: th.si,
        duration: durationMS,
        testsNumber: 1,
        errorNumber: th.en || 0
      });
    }
  }); //foreach loop ends here
  const totalTimeSpentMS = Object.values(avgDurationByLevel)
    .map((i) => i.duration)
    .reduce((ps, v) => (ps += v), 0);
  const avgDurationMS = totalTimeSpentMS / (totalTestsNumber || 1);
  const now = new Date();
  //calculation strategy as for 2023-12-01
  //get time from start of the month (12-01 0000 - 12-05 1220)
  //get time from the same period from previus month (11-01 0000 - 11-05 1220)
  //-month + same time range
  //calculate maxScore for both ranges
  const startOfThisMonth = new Date(
    `${now.getFullYear()}-${now.getMonth() + 1}-01`
  ).getTime(); // state.statsDateRange.to ||
  const timeFromTheMonthStart = now.getTime() - startOfThisMonth; /// 1000 * DAY * 18;
  const startOfPreviusMonth = startOfThisMonth - 1000 * DAY * 30; //state.statsDateRange.from ||
  const currentScore = getTimeBoundStats(
    state,
    startOfThisMonth,
    startOfThisMonth + timeFromTheMonthStart
  );
  const previusEpisodeScore = getTimeBoundStats(
    state,
    startOfPreviusMonth,
    startOfPreviusMonth + timeFromTheMonthStart
  );

  //by day & by week
  const allDefinedDaysDuration = allDaysStats.filter((d) => d);
  const allDefinedWeeksDuration = allWeeksStats.filter((w) => w);
  const thisMonthStartDay = Math.floor(startOfThisMonth / 1000 / DAY);
  const previusEpisodeDays = allDaysStats.filter((d, i) => {
    return d && i < thisMonthStartDay;
  });
  const thisMonthStartWeek = Math.floor(startOfThisMonth / 1000 / DAY / 7);
  const previusEpisodeWeeks = allWeeksStats.filter((d, i) => {
    return d && i < thisMonthStartWeek;
  });
  const getAverage: (sum: number, len: number) => number = (sum, len) => {
    return sum / (len || 1);
  };
  const allDataAverageDayDuration = getAverage(
    allDefinedDaysDuration.reduce((ps, v) => ps + v, 0),
    allDefinedDaysDuration.length
  );
  const previusMonthAverageDayDuration = getAverage(
    previusEpisodeDays.reduce((ps, v) => ps + v, 0),
    previusEpisodeDays.length
  );

  const allDataAverageWeekDuration = getAverage(
    allDefinedWeeksDuration.reduce((ps, v) => ps + v, 0),
    allDefinedWeeksDuration.length
  );
  const previusMonthAverageWeekDuration = getAverage(
    previusEpisodeWeeks.reduce((ps, v) => ps + v, 0),
    previusEpisodeWeeks.length
  );
  const avgDayDurationRelativePercent =
    100 -
    Math.round(
      (100 / allDataAverageDayDuration) * previusMonthAverageDayDuration
    );
  const avgWeekDurationRelativePercent =
    100 -
    Math.round(
      (100 / allDataAverageWeekDuration) * previusMonthAverageWeekDuration
    );
  return {
    absoluteScore: currentScore.maxScore,
    relativeScore: currentScore.maxScore - previusEpisodeScore.maxScore,
    avgDayDuration: getAverage(
      allDefinedDaysDuration.reduce((ps, v) => ps + v, 0),
      allDefinedDaysDuration.length
    ),
    avgDayDurationRelativePercent,
    avgWeekDuration: getAverage(
      allDefinedWeeksDuration.reduce((ps, v) => ps + v, 0),
      allDefinedWeeksDuration.length
    ),
    avgWeekDurationRelativePercent,
    maxStroke: getMaxStroke(state.testsHistory),
    totalTimeSpentMS,
    totalTestsNumber,
    avgDurationMS,
    avgDurationByLevel,
    avgSessionDurationMS,
    allDaysStats
  };
};

interface TimeRangeStats {
  maxScore: number;
  totalTime: number;
  totalTests: number;
  totalPassages: number;
  totalSessions: number;
}
const getPassageScore: (
  passage: PassageModel,
  from?: number,
  to?: number
) => number = (passage, from, to) => {
  if (!from || !to || from > to) {
    if (from && to && from > to) {
      logger.error("getPassageScore: 'from' cant be larger then 'to'");
    }
    return passage.versesNumber * (passage.maxLevel - 1) * 2;
  } else {
    const maxLevel = [
      ...Object.values(PASSAGELEVEL)
        .filter((v) => typeof v === "string")
        .map((v, p) => {
          const targetLevel = p;
          const isCorrect =
            passage.upgradeDates[targetLevel as PASSAGELEVEL] !== 0 &&
            passage.upgradeDates[targetLevel as PASSAGELEVEL] < to;
          return {
            p: targetLevel,
            isCorrect
          };
        })
        .filter((l) => l.isCorrect)
    ].sort((a, b) => b.p - a.p);
    return passage.versesNumber * ((maxLevel?.[0]?.p || 1) - 1) * 2;
  }
};

//for last and this month
export const getTimeBoundStats: (
  state: AppStateModel,
  fromMS: number,
  toMS: number
) => TimeRangeStats = (state, fromMS, toMS) => {
  if (fromMS >= toMS) {
    logger.error(
      `getTimeBoundStats: fromMS cant be more then or equal to toMS`
    );
    return {
      maxScore: 0,
      totalTime: 0,
      totalSessions: 0,
      totalTests: 0,
      totalPassages: 0
    };
  }
  //filtering passages that wasn't created at that time
  const passagesCreatedBeforeToDate = state.passages.filter((p) => {
    return p.dateCreated < toMS;
  });
  const maxScore = passagesCreatedBeforeToDate.reduce(
    (ps, v) => ps + getPassageScore(v, fromMS, toMS),
    0
  );
  const filteredTests = state.testsHistory.filter(
    (h) => (h?.td?.[0]?.[0] || 0) > fromMS && (h?.td?.[0]?.[1] || 0) < toMS
  );
  const totalTime = filteredTests
    .map((h) => (h?.td?.[0]?.[1] || 0) - (h?.td?.[0]?.[0] || 0))
    .reduce((ps, v) => ps + v, 0);
  const totalTests = filteredTests.length;
  const passagesVerseNumber = state.passages.map((p) => {
    return {
      id: p.id,
      verseNUmber: p.versesNumber
    };
  });
  const totalPassages = filteredTests
    .map(
      (t) => passagesVerseNumber.find((p) => p.id === t.pi)?.verseNUmber || 0
    )
    .reduce((ps, v) => ps + v, 0);
  const totalSessions = filteredTests
    .map((t) => t.si)
    .filter((v, i, arr) => {
      return !arr.slice(0, i).includes(v);
    }).length;
  return {
    maxScore,
    totalTime,
    totalTests,
    totalPassages,
    totalSessions
  };
};

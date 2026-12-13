import React, {
  createContext,
  FC,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState
} from "react";
import { AppState as RNAppState, useColorScheme } from "react-native";
import * as Notifications from "expo-notifications";

import { ActionModel, ActionName, AppStateModel } from "../models";
import { reduce } from "../utils/reduce";
import {
  ThemeAndColorsModel,
  getThemeFromScheme
} from "../utils/getThemeFromScheme";
import { WORD, createT } from "../l10n";
import {
  DAY,
  LANGCODE,
  SCREEN,
  STATE_PERSIST_DEBOUNCE,
  STORAGE_BACKUP_NAME,
  STORAGE_NAME
} from "../constants";
import storage from "../storage";
import {
  checkSchedule,
  registerForPushNotificationsAsync
} from "../utils/notifications";
import { navigationRef } from "../navigator";
import { logger } from "../utils/logger";
import toastShow from "../utils/toastShow";

// The single global source of truth. App state lives here and nowhere else:
// navigation carries small screen-specific params only, never a copy of it.
export interface AppContextModel {
  state: AppStateModel;
  setState: React.Dispatch<React.SetStateAction<AppStateModel>>;
  // Sanctioned mutation path: wraps the reducer, ignoring null (no-op) results.
  dispatch: (action: ActionModel) => void;
  t: (w: WORD) => string;
  theme: ThemeAndColorsModel;
}

// Exported so tests (and any narrowly-scoped provider) can supply a context
// value directly without mounting the full AppProvider and its side effects.
export const AppContext = createContext<AppContextModel | null>(null);

export const useAppContext: () => AppContextModel = () => {
  const ctx = useContext(AppContext);
  if (!ctx) {
    throw new Error("useAppContext must be used within an AppProvider");
  }
  return ctx;
};

interface AppProviderModel {
  initialState: AppStateModel;
  children?: React.ReactNode;
}

export const AppProvider: FC<AppProviderModel> = ({
  initialState,
  children
}) => {
  const [state, setState] = useState(initialState);

  // Stable identity: the reducer + setState are constant, so dispatch never
  // needs to change. A fresh dispatch each render breaks React.memo on every
  // child that receives it, which is a top render-lag cause.
  const dispatch = useCallback((action: ActionModel) => {
    setState((prev) => {
      const next = reduce(prev, action);
      return next ? next : prev;
    });
  }, []);

  // Persist every state change + take a daily backup (moved here from useApp so
  // there is exactly one writer instead of one per mounted screen). Keyed on the
  // `state` reference — the reducer returns a new object only on a real change,
  // so this fires exactly when it should WITHOUT the per-render
  // `JSON.stringify(state)` that ran on every render regardless (O(history), and
  // a primary render-lag suspect).
  //
  // The write is coalesced to at most one per STATE_PERSIST_DEBOUNCE:
  // serializing the whole state is O(history) and answering a single test can
  // dispatch more than once. Whatever is pending is flushed the moment the app
  // leaves the foreground and on unmount, so a kill mid-window cannot lose an
  // answer.
  const pendingStateRef = useRef<AppStateModel | null>(null);
  const persistTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const flushState = useCallback(() => {
    if (persistTimerRef.current) {
      clearTimeout(persistTimerRef.current);
      persistTimerRef.current = null;
    }
    const pending = pendingStateRef.current;
    if (!pending) {
      return;
    }
    pendingStateRef.current = null;
    // This is also where a non-serializable state is caught, so the reducer does
    // not need a JSON round-trip of its own: storage.save() stringifies
    // synchronously, so the failure surfaces right here.
    try {
      storage
        .save({
          key: STORAGE_NAME,
          data: { ...pending }
        })
        .catch((e: unknown) => {
          logger.error(`Error on saving state in AppProvider e:${e}`);
          toastShow(String(e), 10000);
        });
    } catch (e) {
      logger.error(`Cant save app state ${e}`);
      toastShow(`Cant save app state ${String(e)}`, 10000);
    }
  }, []);

  useEffect(() => {
    pendingStateRef.current = state;
    if (!persistTimerRef.current) {
      persistTimerRef.current = setTimeout(() => {
        persistTimerRef.current = null;
        flushState();
      }, STATE_PERSIST_DEBOUNCE);
    }

    if ((state?.lastBackup || 0) < new Date().getTime() - DAY) {
      // Deep clone only on the once-a-day backup path, not on every save.
      const safeObject = JSON.parse(JSON.stringify(state)) as AppStateModel;
      // This is the ROLLING slot - always current-version, overwritten daily.
      // The pre-conversion snapshot lives in its own write-once key
      // (STORAGE_PRECONVERT_BACKUP_NAME, written by the boot path in App.tsx), so
      // this write cannot bury the last known-good pre-upgrade state 24h after
      // an upgrade.
      storage
        .save({
          key: STORAGE_BACKUP_NAME,
          data: safeObject
        })
        .then(() => {
          setState((prev) => ({
            ...prev,
            lastBackup: new Date().getTime()
          }));
        })
        .catch((e) => {
          // Never let a failed backup take the app down - the real state was
          // already saved above; lastBackup stays put so the next change retries.
          logger.error(`Error on saving daily backup in AppProvider e:${e}`);
        });
    }
  }, [state, flushState]);

  // The debounce's safety net: anything still pending goes to storage when the
  // app stops being the foreground app (Android kills backgrounded apps without
  // warning) and when the provider unmounts.
  useEffect(() => {
    const subscription = RNAppState.addEventListener("change", (next) => {
      if (next !== "active") {
        flushState();
      }
    });
    return () => {
      subscription.remove();
      flushState();
    };
  }, [flushState]);

  // Notification-response handling. Uses the imperative navigationRef + the
  // deep-link-aware stack instead of a per-screen navigation object.
  const notificationListener = useRef(
    undefined as unknown as Notifications.Subscription
  );
  // The state the notification listener reads when a response arrives. The
  // listener outlives the render that registered it, so it cannot close over
  // `state` — it asks the ref. Written after the commit rather than during the
  // render: a render must be free to run twice and leave nothing behind, and a
  // response can only arrive after a committed frame anyway.
  const stateRef = useRef(state);
  useEffect(() => {
    stateRef.current = state;
  });

  useEffect(() => {
    if (state.passages.length > 0 && state.settings.remindersEnabled) {
      registerForPushNotificationsAsync(
        state.settings?.langCode || LANGCODE.en
      );

      notificationListener.current =
        Notifications.addNotificationResponseReceivedListener((responce) => {
          const current = stateRef.current;
          logger.write(
            `Notification responce received. ${JSON.stringify(responce.notification.request.content)}`
          );
          const intentText =
            responce.notification.request.content.data?.[
              "android.intent.extra.TEXT"
            ];
          if (typeof intentText !== "undefined" && navigationRef.isReady()) {
            // The notification payload is untyped data; the param list wants a
            // string.
            navigationRef.navigate(SCREEN.listPassage, {
              passageText: String(intentText)
            });
          }
          if (
            typeof responce.notification.request.content.data?.id !==
            "undefined"
          ) {
            logger.write(
              `Recieved responce from reminder with id ${responce.notification.request.content.data?.id}`
            );
            // Generate a session then open training. dispatch mutates the global
            // state the tests screen reads; no state travels through navigation.
            dispatch({
              name: ActionName.generateTests,
              trainModeId: current.settings.trainModesList?.[0]?.id
            });
            if (navigationRef.isReady()) {
              navigationRef.navigate(SCREEN.test);
            }
          }
          checkSchedule(current);
        });

      Notifications.setNotificationHandler({
        handleNotification: async () => ({
          shouldShowAlert: true,
          shouldPlaySound: true,
          shouldSetBadge: false,
          shouldShowBanner: false,
          shouldShowList: false
        })
      });
    }
    return () => {
      if (notificationListener.current) {
        notificationListener.current.remove();
      }
    };
  }, []);

  const colorScheme = useColorScheme();

  // Stabilize theme/t so their identities only change when their real inputs do
  // (theme setting / OS scheme; language). Rebuilt every render they defeat any
  // React.memo downstream and re-style the whole tree on every dispatch; stable,
  // they are what makes row/component memoization possible at all.
  const theme = useMemo(
    () => getThemeFromScheme(state.settings.theme, colorScheme),
    [state.settings.theme, colorScheme]
  );
  const langCode = state?.settings?.langCode || LANGCODE.en;
  const t = useMemo(() => createT(langCode), [langCode]);

  // Memoize the context value so a provider re-render that does NOT change
  // state/theme/t (e.g. a parent re-render) doesn't hand consumers a new object.
  const value = useMemo(
    () => ({ state, setState, dispatch, t, theme }),
    [state, dispatch, t, theme]
  );

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
};

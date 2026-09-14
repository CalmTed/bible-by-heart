/**
 * The home column: the mark is a share of the screen and the blocks are spaced.
 *
 * Holding the logo in a `flex: 1` box that centres it collects every pixel of
 * slack into two equal voids — one above the mark, one under "Days stroke" —
 * and pins the week row above the buttons.
 */
import { render } from "@testing-library/react-native";
import { StyleSheet, View, useWindowDimensions } from "react-native";
import { SvgXml } from "react-native-svg";
import { SafeAreaProvider } from "react-native-safe-area-context";
import { AppContext } from "../../src/context/AppContext";
import { makeContextValue } from "../../test-utils/renderWithContext";
import { HomeScreen } from "../../src/screens/HomeScreen";
import { HomeSwipe } from "../../src/components/HomeSwipe";
import { LAYOUT, LOGO_RATIO, SCREEN } from "../../src/constants";
import { createAppState } from "../../src/initials";
import { makeLevelPassage } from "../fixtures/levelPassages";
import type {
  AppStateModel,
  RootStackParamList,
  ScreenPropsModel
} from "../../src/models";

jest.mock("react-native/Libraries/Utilities/useWindowDimensions");

const mockedDimensions = useWindowDimensions as jest.MockedFunction<
  typeof useWindowDimensions
>;

const setWindow = (width: number, height: number) =>
  mockedDimensions.mockReturnValue({
    width,
    height,
    scale: 2,
    fontScale: 1
  });

const safeAreaMetrics = {
  frame: { x: 0, y: 0, width: 390, height: 844 },
  insets: { top: 47, left: 0, right: 0, bottom: 34 }
};

const makeScreenProps = <T extends keyof RootStackParamList>(name: T) =>
  ({
    navigation: { navigate: jest.fn(), goBack: () => {}, addListener: () => () => {} },
    route: { key: `${String(name)}-stub`, name, params: undefined }
  }) as unknown as ScreenPropsModel<T>;

const renderHome = (
  screenProps: ScreenPropsModel<SCREEN.home> = makeScreenProps(SCREEN.home),
  state?: AppStateModel
) =>
  render(
    <AppContext.Provider value={makeContextValue({ state })}>
      <SafeAreaProvider initialMetrics={safeAreaMetrics}>
        <HomeScreen {...screenProps} />
      </SafeAreaProvider>
    </AppContext.Provider>
  );

/** A library with something in it, so practice and stats lead somewhere. */
const stateWithPassages = (): AppStateModel =>
  ({
    ...createAppState(),
    passages: [makeLevelPassage()]
  }) as AppStateModel;

const logoSize = (screen: ReturnType<typeof renderHome>) => {
  const svg = screen.UNSAFE_getAllByType(SvgXml)[0];
  return {
    width: Number(svg.props.width),
    height: Number(svg.props.height)
  };
};

describe("HomeScreen layout", () => {
  it("grows the mark with the screen instead of drawing 160px everywhere", () => {
    setWindow(390, 844);
    const tall = logoSize(renderHome());
    setWindow(390, 1180);
    const taller = logoSize(renderHome());

    expect(taller.height).toBeGreaterThan(tall.height);
    // and never distorted: the artwork's own ratio decides the width
    expect(tall.width / tall.height).toBeCloseTo(LOGO_RATIO, 5);
    expect(taller.width / taller.height).toBeCloseTo(LOGO_RATIO, 5);
  });

  it("keeps it a logo rather than an icon on a short phone", () => {
    setWindow(320, 480);
    expect(logoSize(renderHome()).height).toBeGreaterThanOrEqual(96);
  });

  it("stops the mark at the content column on an unfolded foldable", () => {
    setWindow(1800, 2200);
    expect(logoSize(renderHome()).width).toBeLessThanOrEqual(
      LAYOUT.maxContentWidth
    );
  });

  it("spaces the blocks instead of centring one of them in all the slack", () => {
    setWindow(390, 844);
    const screen = renderHome();
    // The column that holds logo / week / buttons hands the leftover to the
    // gaps BETWEEN them. Which of the three spacings it picks is a look, not a
    // behaviour - what must not come back is the slack pooling into two voids
    // around one centred block.
    const column = screen.UNSAFE_getAllByType(View).find((node) => {
      const style = StyleSheet.flatten(node.props.style);
      return (
        style?.flex === 1 &&
        style?.width === "100%" &&
        typeof style?.justifyContent === "string" &&
        style.justifyContent.startsWith("space-")
      );
    });
    expect(column).toBeTruthy();
  });
});

describe("HomeScreen swipes", () => {
  // The finger runs the way the card travels: settings lives beyond the LEFT
  // edge, so a swipe to the RIGHT is what pulls it in.
  it.each([
    ["right", SCREEN.settings],
    ["left", SCREEN.listPassage],
    ["up", SCREEN.stats]
  ] as const)("sends a %s swipe to its screen", (direction, screen) => {
    setWindow(390, 844);
    const screenProps = makeScreenProps(SCREEN.home);
    const home = renderHome(screenProps, stateWithPassages());
    home.UNSAFE_getByType(HomeSwipe).props.onSwipe(direction);
    expect(screenProps.navigation.navigate).toHaveBeenCalledWith(screen);
  });

  it("starts a session on the pull down, exactly as the button does", () => {
    setWindow(390, 844);
    const screenProps = makeScreenProps(SCREEN.home);
    const home = renderHome(screenProps, stateWithPassages());
    home.UNSAFE_getByType(HomeSwipe).props.onSwipe("down");
    expect(screenProps.navigation.navigate).toHaveBeenCalledWith(SCREEN.test);
  });

  it("offers nothing to practise or count when the library is empty", () => {
    setWindow(390, 844);
    const home = renderHome();
    expect(home.UNSAFE_getByType(HomeSwipe).props.available).toEqual([
      "left",
      "right"
    ]);
  });
});

import {DefaultTheme} from './DefaultTheme';
import {PurpleTheme} from './PurpleTheme';

describe('Themes', () => {
  it.each([
    ['DefaultTheme', DefaultTheme],
    ['PurpleTheme', PurpleTheme],
  ])('%s should have all required properties', (_name, theme) => {
    expect(theme.Colors).toEqual(expect.any(Object));
    expect(theme.Colors.ProfileIconColor).toBeDefined();
    expect(theme.TextStyles).toEqual(expect.any(Object));
    expect(theme.ButtonStyles).toEqual(expect.any(Object));
    expect(typeof theme.spacing).toBe('function');
    expect(typeof theme.elevation).toBe('function');
  });

  it('PurpleTheme should have different colors than DefaultTheme', () => {
    expect(PurpleTheme.Colors).not.toEqual(DefaultTheme.Colors);
  });

  it('PurpleTheme should have same structure as DefaultTheme', () => {
    const defaultKeys = Object.keys(DefaultTheme);
    const purpleKeys = Object.keys(PurpleTheme);
    expect(purpleKeys.sort()).toEqual(defaultKeys.sort());
  });

  it('spacing should return styles', () => {
    const defaultSpacing = DefaultTheme.spacing('margin', 'xs');
    const purpleSpacing = PurpleTheme.spacing('padding', 'sm');
    expect(defaultSpacing).toBeDefined();
    expect(purpleSpacing).toBeDefined();
  });

  it('elevation should return styles', () => {
    const defaultElevation = DefaultTheme.elevation(2);
    const purpleElevation = PurpleTheme.elevation(3);
    expect(defaultElevation).toBeDefined();
    expect(purpleElevation).toBeDefined();
  });

  // #2761: Android draws these from `elevation`, which iOS ignores, so each
  // style also needs the shadow* props for iOS to show the same thing.
  describe.each([
    ['DefaultTheme', DefaultTheme],
    ['PurpleTheme', PurpleTheme],
  ])('%s shadows (same style on Android and iOS)', (_name, theme) => {
    it('Receive Card / Received Cards box', () => {
      expect(theme.Styles.receiveCardsContainer).toMatchObject({
        backgroundColor: '#FFFFFF',
        elevation: 1,
        shadowColor: '#000000',
        shadowOffset: {width: 0, height: 0},
        shadowOpacity: 0.35,
        shadowRadius: 1.5,
      });
    });

    it('line above the bottom tab bar', () => {
      expect(theme.BottomTabBarStyle.tabBarStyle).toMatchObject({
        elevation: 8,
        shadowColor: '#000000',
        shadowOffset: {width: 0, height: -1},
        shadowOpacity: 0.14,
        shadowRadius: 3,
      });
    });
  });
});

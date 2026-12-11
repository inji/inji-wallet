// The global jest setup stubs useEffect and useState, so load real React and the hook fresh for each test
let renderHook: typeof import('@testing-library/react-native').renderHook;
let act: typeof import('@testing-library/react-native').act;
let cleanup: typeof import('@testing-library/react-native').cleanup;
let useIsBluetoothPoweredOn: typeof import('./useIsBluetoothPoweredOn').useIsBluetoothPoweredOn;
let mockOnStateChange: jest.Mock;

describe('useIsBluetoothPoweredOn', () => {
  let reportState: (state: string) => void;
  let subscription: {remove: jest.Mock};

  beforeEach(() => {
    jest.resetModules();
    jest.doMock('react', () => jest.requireActual('react'));
    jest.doMock('react-native-bluetooth-state-manager', () => ({
      onStateChange: jest.fn(),
    }));
    ({
      renderHook,
      act,
      cleanup,
    } = require('@testing-library/react-native/pure'));
    ({useIsBluetoothPoweredOn} = require('./useIsBluetoothPoweredOn'));
    mockOnStateChange =
      require('react-native-bluetooth-state-manager').onStateChange;
    subscription = {remove: jest.fn()};
    mockOnStateChange.mockImplementation(listener => {
      reportState = listener;
      return subscription;
    });
  });

  afterEach(() => cleanup());

  it('returns null until Bluetooth reports its first state', () => {
    const {result} = renderHook(() => useIsBluetoothPoweredOn(true));

    expect(result.current).toBeNull();
  });

  it('returns false when Bluetooth reports it is powered off', () => {
    const {result} = renderHook(() => useIsBluetoothPoweredOn(true));

    act(() => reportState('PoweredOff'));

    expect(result.current).toBe(false);
  });

  it('returns true for any state other than powered off', () => {
    // iOS reports Unknown or Resetting while it sets Bluetooth up; only PoweredOff means off
    const {result} = renderHook(() => useIsBluetoothPoweredOn(true));

    act(() => reportState('Resetting'));

    expect(result.current).toBe(true);
  });

  it('does not listen for Bluetooth state while disabled', () => {
    renderHook(() => useIsBluetoothPoweredOn(false));

    expect(mockOnStateChange).not.toHaveBeenCalled();
  });

  it('subscribes once however many times Bluetooth state changes', () => {
    renderHook(() => useIsBluetoothPoweredOn(true));

    act(() => reportState('PoweredOff'));
    act(() => reportState('PoweredOn'));

    expect(mockOnStateChange).toHaveBeenCalledTimes(1);
  });

  it('forgets the last Bluetooth state while disabled', () => {
    const {result, rerender} = renderHook(
      ({isEnabled}) => useIsBluetoothPoweredOn(isEnabled),
      {initialProps: {isEnabled: true}},
    );
    act(() => reportState('PoweredOff'));
    rerender({isEnabled: false});

    rerender({isEnabled: true});

    expect(result.current).toBeNull();
  });

  it('removes the Bluetooth state listener on unmount', () => {
    const {unmount} = renderHook(() => useIsBluetoothPoweredOn(true));

    unmount();

    expect(subscription.remove).toHaveBeenCalled();
  });
});

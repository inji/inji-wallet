import React from 'react';
import {I18nManager} from 'react-native';
import {render} from '@testing-library/react-native';

const mockScreenOptions: Record<string, any> = {};

jest.mock('@react-navigation/native-stack', () => ({
  createNativeStackNavigator: () => ({
    Navigator: (props: any) => {
      const {View} = require('react-native');
      return <View testID="navigator">{props.children}</View>;
    },
    Screen: (props: any) => {
      const {View} = require('react-native');
      mockScreenOptions[props.name] = props.options;
      return <View testID={`screen-${props.name}`} />;
    },
  }),
}));

const mockController = {
  isDone: true,
  isAccepted: false,
  isRejected: false,
  isNavigatingToReceivedCards: false,
  errorStatusOverlay: null,
  RESET: jest.fn(),
  DISMISS: jest.fn(),
  GOTO_HOME: jest.fn(),
};
jest.mock('./RequestLayoutController', () => ({
  useRequestLayout: () => mockController,
}));

jest.mock('../Home/ReceivedVcsTabController', () => ({
  useReceivedVcsTab: () => ({}),
}));

jest.mock('./RequestScreen', () => ({RequestScreen: () => null}));
jest.mock('./ReceiveVcScreen', () => ({ReceiveVcScreen: () => null}));
jest.mock('../Settings/ReceivedCardsModal', () => ({
  ReceivedCardsModal: () => null,
}));
jest.mock('../../components/ui/SquircleIconPopUpModal', () => ({
  SquircleIconPopUpModal: () => null,
}));
jest.mock('../../components/BannerNotificationContainer', () => ({
  BannerNotificationContainer: () => null,
}));
jest.mock('../Scan/SharingStatusModal', () => ({
  SharingStatusModal: () => null,
}));
jest.mock('../../components/ui/svg', () => ({
  SvgImage: {ErrorLogo: () => 'ErrorLogo'},
}));
jest.mock('../../components/Message', () => ({Message: () => null}));
jest.mock('react-native-linear-gradient', () => 'LinearGradient');
const mockBackButton = jest.fn<null, [any]>(() => null);
jest.mock('../../components/ui/backButton/BackButton', () => ({
  BackButton: (props: any) => mockBackButton(props),
}));
jest.mock('../../routes/routesConstants', () => ({
  REQUEST_ROUTES: {RequestScreen: 'Request', ReceiveVcScreen: 'ReceiveVc'},
}));

import {RequestLayout} from './RequestLayout';

describe('RequestLayout', () => {
  beforeEach(() => {
    mockController.isDone = true;
    mockBackButton.mockClear();
    for (const screenName in mockScreenOptions) {
      delete mockScreenOptions[screenName];
    }
  });

  it('should render default state', () => {
    const {toJSON} = render(<RequestLayout />);
    expect(toJSON()).toMatchSnapshot();
  });

  describe('Incoming Card header back button', () => {
    // Uses the app's BackButton, like every other flow (About Inji, Backup &
    // Restore, Receive Card), so it looks the same on Android and iOS.
    const renderReceiveVcHeader = (slot: 'headerLeft' | 'headerRight') => {
      mockController.isDone = false;
      render(<RequestLayout />);
      const options = mockScreenOptions.ReceiveVc;
      expect(options).toBeDefined();
      render(<>{options[slot]()}</>);
    };

    it('shows the app back button in LTR (headerLeft)', () => {
      renderReceiveVcHeader('headerLeft');
      expect(mockBackButton).toHaveBeenCalledTimes(1);
    });

    it('shows the app back button in RTL (headerRight)', () => {
      const restore = jest.replaceProperty(I18nManager, 'isRTL', true);
      try {
        renderReceiveVcHeader('headerRight');
      } finally {
        restore.restore();
      }
      expect(mockBackButton).toHaveBeenCalledTimes(1);
    });

    it('resets the request flow when the back button is pressed', () => {
      renderReceiveVcHeader('headerLeft');
      mockController.RESET.mockClear();
      mockBackButton.mock.calls[0][0].onPress();
      expect(mockController.RESET).toHaveBeenCalledTimes(1);
    });
  });
});

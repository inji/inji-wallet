import {useEffect, useState} from 'react';
import BluetoothStateManager from 'react-native-bluetooth-state-manager';

// null until the first state arrives, so screens don't flash "Bluetooth is off" while it is still unknown
export function useIsBluetoothPoweredOn(isEnabled: boolean): boolean | null {
  const [isPoweredOn, setIsPoweredOn] = useState<boolean | null>(null);

  useEffect(() => {
    if (!isEnabled) {
      setIsPoweredOn(null);
      return;
    }
    const subscription = BluetoothStateManager.onStateChange(state => {
      setIsPoweredOn(state !== 'PoweredOff');
    }, true);
    return () => subscription.remove();
  }, [isEnabled]);

  return isPoweredOn;
}

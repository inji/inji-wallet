import {getVcStatus, isStatusUndetermined} from './vcStatus';

const card = (fields: object) => ({
  isVerified: true,
  isRevoked: 'FALSE' as const,
  isSuspended: 'FALSE' as const,
  isExpired: false,
  ...fields,
});

describe('getVcStatus', () => {
  it.each([
    ['a valid card', {}, 'VALID'],
    ['an unverified card', {isVerified: false}, 'PENDING'],
    [
      'an unverified revoked card',
      {isVerified: false, isRevoked: 'TRUE'},
      'PENDING',
    ],
    ['a revoked card', {isRevoked: 'TRUE'}, 'REVOKED'],
    ['a suspended card', {isSuspended: 'TRUE'}, 'SUSPENDED'],
    ['an expired card', {isExpired: true}, 'EXPIRED'],
    [
      'a revoked and suspended card',
      {isRevoked: 'TRUE', isSuspended: 'TRUE'},
      'REVOKED',
    ],
    [
      'a revoked and expired card',
      {isRevoked: 'TRUE', isExpired: true},
      'REVOKED',
    ],
    [
      'a suspended and expired card',
      {isSuspended: 'TRUE', isExpired: true},
      'SUSPENDED',
    ],
    [
      'a card whose revocation check failed',
      {isRevoked: 'UNDETERMINED'},
      'PENDING',
    ],
    [
      'a card whose suspension check failed',
      {isSuspended: 'UNDETERMINED'},
      'PENDING',
    ],
    [
      'a suspended card whose revocation check failed',
      {isRevoked: 'UNDETERMINED', isSuspended: 'TRUE'},
      'SUSPENDED',
    ],
    [
      'an expired card whose status check failed',
      {isRevoked: 'UNDETERMINED', isExpired: true},
      'EXPIRED',
    ],
  ])('returns the status for %s', (_case, fields, expected) => {
    expect(getVcStatus(card(fields))).toBe(expected);
  });

  it('treats a card saved before isSuspended existed as not suspended', () => {
    expect(getVcStatus({isVerified: true, isRevoked: 'FALSE'})).toBe('VALID');
  });
});

describe('isStatusUndetermined', () => {
  it.each([
    [{isRevoked: 'UNDETERMINED'}, true],
    [{isSuspended: 'UNDETERMINED'}, true],
    [{isRevoked: 'TRUE', isSuspended: 'FALSE'}, false],
    [{isRevoked: 'FALSE', isSuspended: 'TRUE'}, false],
    [{isRevoked: 'FALSE'}, false],
  ])('returns %s -> %s', (fields, expected) => {
    expect(isStatusUndetermined(card(fields))).toBe(expected);
  });
});

import {
  checkIsStatusRevoked,
  checkIsStatusSuspended,
  VerificationErrorType,
  VerificationErrorMessage,
  VERIFICATION_TIMEOUT_IN_MS,
} from './verifyCredential';

jest.mock('@digitalcredentials/jsonld', () => ({
  documentLoaders: {xhr: jest.fn(() => 'mockLoader')},
}));
jest.mock('@digitalcredentials/vc', () => ({
  verifyCredential: jest.fn(() => Promise.resolve({verified: true})),
}));
jest.mock(
  '../../lib/jsonld-signatures/suites/rsa2018/RsaSignature2018',
  () => ({
    RsaSignature2018: jest
      .fn()
      .mockImplementation(() => ({type: 'RsaSignature2018'})),
  }),
);
jest.mock(
  '../../lib/jsonld-signatures/suites/ed255192018/Ed25519Signature2018',
  () => ({
    Ed25519Signature2018: jest
      .fn()
      .mockImplementation(() => ({type: 'Ed25519Signature2018'})),
  }),
);
jest.mock('../../lib/jsonld-signatures/purposes/AssertionProofPurpose', () => ({
  AssertionProofPurpose: jest
    .fn()
    .mockImplementation(() => ({purpose: 'assertion'})),
}));
jest.mock('../../lib/jsonld-signatures/purposes/PublicKeyProofPurpose', () => ({
  PublicKeyProofPurpose: jest
    .fn()
    .mockImplementation(() => ({purpose: 'publicKey'})),
}));
jest.mock('../telemetry/TelemetryUtils', () => ({
  sendErrorEvent: jest.fn(),
  getErrorEventData: jest.fn((...args) => args),
}));
jest.mock('../telemetry/TelemetryConstants', () => ({
  TelemetryConstants: {
    FlowType: {vcVerification: 'vcVerification'},
    ErrorId: {
      vcVerificationFailed: 'vc_verification_failed',
      tampered: 'tampered',
    },
    ErrorMessage: {vcVerificationFailed: 'VC verification failed'},
  },
}));
jest.mock('../commonUtil', () => ({
  getMosipIdentifier: jest.fn(() => 'UIN123'),
}));
jest.mock('../constants', () => ({
  isAndroid: jest.fn(() => false),
  isIOS: jest.fn(() => false),
}));
jest.mock('../VCFormat', () => ({
  VCFormat: {
    mso_mdoc: 'mso_mdoc',
    vc_sd_jwt: 'vc+sd-jwt',
    dc_sd_jwt: 'dc+sd-jwt',
    ldp_vc: 'ldp_vc',
  },
}));
jest.mock('../vcVerifier/VcVerifier', () => ({
  __esModule: true,
  default: {
    getInstance: jest.fn(() => ({
      getVerificationSummary: jest.fn(() =>
        Promise.resolve({
          verificationStatus: true,
          verificationMessage: '',
          verificationErrorCode: '',
          credentialStatus: {},
        }),
      ),
      getCredentialStatus: jest.fn(() => Promise.resolve({})),
    })),
  },
  RevocationStatus: {
    FALSE: 'FALSE',
    TRUE: 'TRUE',
    UNDETERMINED: 'UNDETERMINED',
  },
  RevocationStatusType: {},
  CredentialStatusResult: {},
  VerificationSummaryResult: {},
}));

describe('shared/vcjs/verifyCredential', () => {
  describe('VerificationErrorType', () => {
    it('should have NO_ERROR as empty string', () => {
      expect(VerificationErrorType.NO_ERROR).toBe('');
    });

    it('should have GENERIC_TECHNICAL_ERROR', () => {
      expect(VerificationErrorType.GENERIC_TECHNICAL_ERROR).toBe('ERR_GENERIC');
    });

    it('should have NETWORK_ERROR', () => {
      expect(VerificationErrorType.NETWORK_ERROR).toBe('ERR_NETWORK');
    });

    it('should have EXPIRATION_ERROR', () => {
      expect(VerificationErrorType.EXPIRATION_ERROR).toBe('ERR_VC_EXPIRED');
    });

    it('should have RANGE_ERROR', () => {
      expect(VerificationErrorType.RANGE_ERROR).toBe('ERR_RANGE');
    });
  });

  describe('VerificationErrorMessage', () => {
    it('should have NO_ERROR as empty string', () => {
      expect(VerificationErrorMessage.NO_ERROR).toBe('');
    });

    it('should have RANGE_ERROR', () => {
      expect(VerificationErrorMessage.RANGE_ERROR).toBe('RangeError');
    });

    it('should have NETWORK_ERROR', () => {
      expect(VerificationErrorMessage.NETWORK_ERROR).toBe('NetworkError');
    });
  });

  describe('VERIFICATION_TIMEOUT_IN_MS', () => {
    it('should be 5000ms', () => {
      expect(VERIFICATION_TIMEOUT_IN_MS).toBe(5000);
    });
  });

  describe('checkIsStatusRevoked', () => {
    it('should return FALSE for null vcStatus', async () => {
      const result = await checkIsStatusRevoked(null);
      expect(result).toBe('FALSE');
    });

    it('should return FALSE for empty vcStatus', async () => {
      const result = await checkIsStatusRevoked({});
      expect(result).toBe('FALSE');
    });

    it('should return FALSE when no revocation key', async () => {
      const result = await checkIsStatusRevoked({suspension: {isValid: true}});
      expect(result).toBe('FALSE');
    });

    it('should return FALSE when revocation isValid is true', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {isValid: true},
      });
      expect(result).toBe('FALSE');
    });

    it('should return UNDETERMINED when there is an error', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {
          isValid: false,
          error: {code: 'ERR', message: 'Network error'},
        },
      });
      expect(result).toBe('UNDETERMINED');
    });

    it('should return TRUE when revoked (isValid false, no error)', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {isValid: false},
      });
      expect(result).toBe('TRUE');
    });

    it('should return FALSE when only suspended (suspension is not revocation)', async () => {
      const result = await checkIsStatusRevoked({
        suspension: {isValid: false, error: null},
      });
      expect(result).toBe('FALSE');
    });

    it('should return TRUE when both revoked and suspended (revocation wins)', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {isValid: false, error: null},
        suspension: {isValid: false, error: null},
      });
      expect(result).toBe('TRUE');
    });

    it('should return FALSE when revocation and suspension are both valid', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {isValid: true, error: null},
        suspension: {isValid: true, error: null},
      });
      expect(result).toBe('FALSE');
    });

    it('should return UNDETERMINED when the suspension status cannot be read', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {isValid: true, error: null},
        suspension: {
          isValid: false,
          error: {code: 'STATUS_LIST_FETCH_FAILED', message: 'fetch failed'},
        },
      });
      expect(result).toBe('UNDETERMINED');
    });

    it('should return UNDETERMINED when suspended but the revocation status cannot be read', async () => {
      const result = await checkIsStatusRevoked({
        revocation: {
          isValid: false,
          error: {code: 'STATUS_LIST_FETCH_FAILED', message: 'fetch failed'},
        },
        suspension: {isValid: false, error: null},
      });
      expect(result).toBe('UNDETERMINED');
    });
  });

  describe('checkIsStatusSuspended', () => {
    type StatusMap = Parameters<typeof checkIsStatusSuspended>[0];
    const fetchError = {
      code: 'STATUS_LIST_FETCH_FAILED',
      message: 'fetch failed',
    };

    it.each([
      ['no status', {}, false],
      [
        'only a valid revocation entry',
        {revocation: {isValid: true, error: null}},
        false,
      ],
      [
        'a valid suspension entry',
        {suspension: {isValid: true, error: null}},
        false,
      ],
      ['a suspended entry', {suspension: {isValid: false, error: null}}, true],
      [
        'a suspended entry when revocation cannot be read',
        {
          revocation: {isValid: false, error: fetchError},
          suspension: {isValid: false, error: null},
        },
        false,
      ],
      [
        'revoked and suspended (revocation wins)',
        {
          revocation: {isValid: false, error: null},
          suspension: {isValid: false, error: null},
        },
        false,
      ],
      [
        'a suspension entry that cannot be read',
        {suspension: {isValid: false, error: fetchError}},
        false,
      ],
    ])('returns %s -> %s', (_case, vcStatus, expected) => {
      expect(checkIsStatusSuspended(vcStatus as StatusMap)).toBe(expected);
    });

    it('returns false for a null status', () => {
      expect(checkIsStatusSuspended(null as unknown as StatusMap)).toBe(false);
    });
  });

  describe('verifyCredential on Android for mso_mdoc status results', () => {
    const statusListError = {
      code: 'STATUS_LIST_FETCH_FAILED',
      message: 'Failed to retrieve status list',
    };

    beforeEach(() => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(true);
      isIOS.mockReturnValue(false);
    });

    const verifyMdocWith = async (summary: object) => {
      const VCVerifier = require('../vcVerifier/VcVerifier').default;
      VCVerifier.getInstance.mockReturnValueOnce({
        getVerificationSummary: jest.fn(() => Promise.resolve(summary)),
      });
      const {verifyCredential} = require('./verifyCredential');
      return verifyCredential('base64url-mdoc', 'mso_mdoc');
    };

    it.each([
      [
        'a 1-bit VALID entry',
        {revocation: {isValid: true, error: null}},
        'FALSE',
      ],
      [
        'a 2-bit VALID entry',
        {
          revocation: {isValid: true, error: null},
          suspension: {isValid: true, error: null},
        },
        'FALSE',
      ],
      [
        'an INVALID (revoked) entry',
        {revocation: {isValid: false, error: null}},
        'TRUE',
      ],
      [
        'a SUSPENDED entry',
        {suspension: {isValid: false, error: null}},
        'FALSE',
      ],
      [
        'a status list that cannot be fetched or validated',
        {
          revocation: {isValid: false, error: statusListError},
          suspension: {isValid: false, error: statusListError},
        },
        'UNDETERMINED',
      ],
      ['no status reference in the MSO', {}, 'FALSE'],
    ])('maps %s to isRevoked %s', async (_case, credentialStatus, expected) => {
      const result = await verifyMdocWith({
        verificationStatus: true,
        verificationMessage: '',
        verificationErrorCode: '',
        credentialStatus,
      });
      expect(result.isVerified).toBe(true);
      expect(result.isRevoked).toBe(expected);
    });

    it.each([
      ['a SUSPENDED entry', {suspension: {isValid: false, error: null}}, true],
      [
        'a 2-bit VALID entry',
        {
          revocation: {isValid: true, error: null},
          suspension: {isValid: true, error: null},
        },
        false,
      ],
      [
        'an INVALID (revoked) entry',
        {revocation: {isValid: false, error: null}},
        false,
      ],
      [
        'a status list that cannot be fetched or validated',
        {
          revocation: {isValid: false, error: statusListError},
          suspension: {isValid: false, error: statusListError},
        },
        false,
      ],
      [
        'a suspended entry whose revocation list cannot be read',
        {
          revocation: {isValid: false, error: statusListError},
          suspension: {isValid: false, error: null},
        },
        false,
      ],
    ])(
      'maps %s to isSuspended %s',
      async (_case, credentialStatus, expected) => {
        const result = await verifyMdocWith({
          verificationStatus: true,
          verificationMessage: '',
          verificationErrorCode: '',
          credentialStatus,
        });
        expect(result.isSuspended).toBe(expected);
      },
    );

    it('keeps Pending when the revocation list cannot be read but suspension is set', async () => {
      const result = await verifyMdocWith({
        verificationStatus: true,
        verificationMessage: '',
        verificationErrorCode: '',
        credentialStatus: {
          revocation: {isValid: false, error: statusListError},
          suspension: {isValid: false, error: null},
        },
      });
      expect(result.isRevoked).toBe('UNDETERMINED');
      expect(result.isSuspended).toBe(false);
    });

    it('reports a verification failure without a status when the mDoc fails verification', async () => {
      const result = await verifyMdocWith({
        verificationStatus: false,
        verificationMessage: 'Verification failed',
        verificationErrorCode: 'ERR_SIGNATURE_VERIFICATION_FAILED',
        credentialStatus: {},
      });
      expect(result.isVerified).toBe(false);
      expect(result.verificationErrorCode).toBe(
        'ERR_SIGNATURE_VERIFICATION_FAILED',
      );
      expect(result.isRevoked).toBe('FALSE');
    });
  });

  describe('verifyCredential', () => {
    it('returns success for iOS with mso_mdoc format', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {proof: {type: 'Ed25519Signature2020'}},
        'mso_mdoc',
      );
      expect(result.isVerified).toBe(true);
      expect(result.verificationErrorCode).toBe('');
    });

    it('returns success for iOS with vc+sd-jwt format', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential({proof: {}}, 'vc+sd-jwt');
      expect(result.isVerified).toBe(true);
    });

    it('returns success for iOS with dc+sd-jwt format', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential({proof: {}}, 'dc+sd-jwt');
      expect(result.isVerified).toBe(true);
    });

    it('returns success for iOS with Ed25519Signature2020 proof type', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'Ed25519Signature2020',
            proofPurpose: 'assertionMethod',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(true);
    });

    it('calls Android VcVerifier for Android platform', async () => {
      const {isAndroid} = require('../constants');
      isAndroid.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {proof: {type: 'RsaSignature2018'}},
        'ldp_vc',
      );
      expect(result).toBeDefined();
      expect(result.isVerified).toBe(true);
    });

    it('returns generic error on exception', async () => {
      const {isAndroid} = require('../constants');
      isAndroid.mockReturnValue(true);
      const VCVerifier = require('../vcVerifier/VcVerifier').default;
      VCVerifier.getInstance.mockReturnValueOnce({
        getVerificationSummary: jest.fn(() =>
          Promise.reject(new Error('crash')),
        ),
      });
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential({proof: {}}, 'ldp_vc');
      expect(result.isVerified).toBe(false);
      expect(result.verificationErrorCode).toBe('ERR_GENERIC');
    });

    it('handles vcVerifier returning failed verification on Android', async () => {
      const {isAndroid} = require('../constants');
      isAndroid.mockReturnValue(true);
      const VCVerifier = require('../vcVerifier/VcVerifier').default;
      VCVerifier.getInstance.mockReturnValueOnce({
        getVerificationSummary: jest.fn(() =>
          Promise.resolve({
            verificationStatus: false,
            verificationMessage: 'Invalid signature',
            verificationErrorCode: '',
            credentialStatus: {},
          }),
        ),
      });
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {proof: {type: 'RsaSignature2018'}, credentialSubject: {UIN: '123'}},
        'ldp_vc',
      );
      expect(result.isVerified).toBe(false);
    });

    it('verifies on iOS with RsaSignature2018 proof using vcjs', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const vcjs = require('@digitalcredentials/vc');
      vcjs.verifyCredential.mockResolvedValueOnce({verified: true});
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'RsaSignature2018',
            proofPurpose: 'assertionMethod',
            verificationMethod: 'key1',
            created: '2024-01-01',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(true);
    });

    it('should use DocumentLoader.didWebDocumentLoader with vcjs', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);

      const vcjs = require('@digitalcredentials/vc');
      vcjs.verifyCredential.mockResolvedValueOnce({
        verified: true,
      });

      const documentLoader = require('./DocumentLoader');

      const {verifyCredential} = require('./verifyCredential');

      await verifyCredential(
        {
          proof: {
            type: 'RsaSignature2018',
            proofPurpose: 'assertionMethod',
            verificationMethod: 'key1',
            created: '2024-01-01',
          },
        },
        'ldp_vc',
      );

      expect(vcjs.verifyCredential).toHaveBeenCalledWith(
        expect.objectContaining({
          documentLoader: documentLoader.DocumentLoader.didWebDocumentLoader,
        }),
      );
    });

    it('handles failed vcjs verification on iOS with InvalidUrl', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const vcjs = require('@digitalcredentials/vc');
      vcjs.verifyCredential.mockResolvedValueOnce({
        verified: false,
        results: [{error: {name: 'jsonld.InvalidUrl'}}],
      });
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'RsaSignature2018',
            proofPurpose: 'assertionMethod',
            verificationMethod: 'k',
            created: '2024',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(false);
      expect(result.verificationErrorCode).toBe('ERR_NETWORK');
    });

    it('handles RangeError in vcjs verification on iOS', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const vcjs = require('@digitalcredentials/vc');
      vcjs.verifyCredential.mockResolvedValueOnce({
        verified: false,
        results: [{error: {name: 'RangeError'}}],
      });
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'RsaSignature2018',
            proofPurpose: 'assertionMethod',
            verificationMethod: 'k',
            created: '2024',
          },
        },
        'ldp_vc',
      );
      // RangeError is treated as verified but with error code
      expect(result.isVerified).toBe(true);
      expect(result.verificationErrorCode).toBe('ERR_RANGE');
    });

    it('handles publicKey proof purpose on iOS', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const vcjs = require('@digitalcredentials/vc');
      vcjs.verifyCredential.mockResolvedValueOnce({verified: true});
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'RsaSignature2018',
            proofPurpose: 'publicKey',
            verificationMethod: 'k',
            created: '2024',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(true);
    });

    it('handles Ed25519Signature2018 proof type on iOS', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const vcjs = require('@digitalcredentials/vc');
      vcjs.verifyCredential.mockResolvedValueOnce({verified: true});
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'Ed25519Signature2018',
            proofPurpose: 'assertionMethod',
            verificationMethod: 'k',
            created: '2024',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(true);
    });

    it('handles Android string credential', async () => {
      const {isAndroid} = require('../constants');
      isAndroid.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential('{"proof":{}}', 'ldp_vc');
      expect(result).toBeDefined();
    });

    it('handles unsupported proof purpose on iOS', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'RsaSignature2018',
            proofPurpose: 'unknownPurpose',
            verificationMethod: 'k',
            created: '2024',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(false);
      expect(result.verificationErrorCode).toBe('ERR_GENERIC');
    });

    it('handles unsupported proof type on iOS', async () => {
      const {isIOS, isAndroid} = require('../constants');
      isAndroid.mockReturnValue(false);
      isIOS.mockReturnValue(true);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential(
        {
          proof: {
            type: 'UnknownSuiteType',
            proofPurpose: 'assertionMethod',
            verificationMethod: 'k',
            created: '2024',
          },
        },
        'ldp_vc',
      );
      expect(result.isVerified).toBe(false);
      expect(result.verificationErrorCode).toBe('ERR_GENERIC');
    });

    it('handles vcVerifier handleVcVerifierResponse catch block on Android', async () => {
      const {isAndroid} = require('../constants');
      isAndroid.mockReturnValue(true);
      const VCVerifier = require('../vcVerifier/VcVerifier').default;
      VCVerifier.getInstance.mockReturnValueOnce({
        getVerificationSummary: jest.fn(() =>
          Promise.resolve({
            verificationStatus: true,
            verificationMessage: '',
            verificationErrorCode: '',
            credentialStatus: {revocation: {isValid: false}},
          }),
        ),
      });
      const {isIOS: isIOSFn} = require('../constants');
      isIOSFn.mockReturnValue(false);
      const {verifyCredential} = require('./verifyCredential');
      const result = await verifyCredential({proof: {}}, 'ldp_vc');
      expect(result.isVerified).toBe(true);
      expect(result.isRevoked).toBe('TRUE');
    });
  });

  describe('checkIsStatusRevoked iOS paths', () => {
    it('calls handleStatusListVCVerification for valid status on iOS', async () => {
      const {isIOS} = require('../constants');
      isIOS.mockReturnValue(true);
      const result = await checkIsStatusRevoked({
        revocation: {isValid: true, statusListVC: {}},
      });
      expect(result).toBe('FALSE');
    });

    it('calls handleStatusListVCVerification for revoked status on iOS', async () => {
      const {isIOS} = require('../constants');
      isIOS.mockReturnValue(true);
      const consoleSpy = jest.spyOn(console, 'error').mockImplementation();
      const result = await checkIsStatusRevoked({
        revocation: {isValid: false},
      });
      expect(result).toBe('TRUE');
      consoleSpy.mockRestore();
    });
  });
});

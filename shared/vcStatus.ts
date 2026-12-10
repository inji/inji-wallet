import {VerificationStatus} from './Utils';
import {StatusCheckState, StatusCheckStateType} from './vcVerifier/VcVerifier';

type VcStatusFields = {
  isVerified?: boolean;
  isRevoked?: StatusCheckStateType;
  isSuspended?: StatusCheckStateType;
  isExpired?: boolean;
};

export function isStatusUndetermined(vcMetadata: VcStatusFields): boolean {
  return (
    vcMetadata.isRevoked === StatusCheckState.UNDETERMINED ||
    vcMetadata.isSuspended === StatusCheckState.UNDETERMINED
  );
}

export function getVcStatus(vcMetadata: VcStatusFields): VerificationStatus {
  if (!vcMetadata.isVerified) return VerificationStatus.PENDING;
  if (vcMetadata.isRevoked === StatusCheckState.TRUE) {
    return VerificationStatus.REVOKED;
  }
  if (vcMetadata.isSuspended === StatusCheckState.TRUE) {
    return VerificationStatus.SUSPENDED;
  }
  if (vcMetadata.isExpired) return VerificationStatus.EXPIRED;
  if (isStatusUndetermined(vcMetadata)) return VerificationStatus.PENDING;
  return VerificationStatus.VALID;
}

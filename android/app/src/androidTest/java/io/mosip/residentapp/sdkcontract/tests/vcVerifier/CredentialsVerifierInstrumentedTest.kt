package io.mosip.residentapp.sdkcontract.tests.vcVerifier

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mosip.openID4VP.constants.FormatType
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.prettyPrint
import io.mosip.vercred.vcverifier.CredentialsVerifier
import io.mosip.vercred.vcverifier.constants.CredentialFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CredentialsVerifierInstrumentedTest {
  @Test
  fun verifyCredential() {
    val credentialsVerifier = CredentialsVerifier();
    val live = SdkContractTestSupport.lastDownloadedCredential?:error("No live Credential found")
    val liveCredential = live.credentialJson
    val liveFormatType = when (live.format) {
      FormatType.LDP_VC -> CredentialFormat.LDP_VC
      FormatType.VC_SD_JWT -> CredentialFormat.VC_SD_JWT
      FormatType.MSO_MDOC -> CredentialFormat.MSO_MDOC
      FormatType.DC_SD_JWT -> CredentialFormat.DC_SD_JWT
    }
    Log.i(TAG, prettyPrint(liveCredential))
    Log.i(TAG, "using live credential")
    val result = credentialsVerifier.verifyAndGetCredentialStatus(credential = liveCredential, credentialFormat = liveFormatType)
    Log.i(TAG, prettyPrint(result))
    assertTrue("Credential verification failed: ${result.verificationResult.verificationMessage}", result.verificationResult.verificationStatus)
  }
  private companion object {
    const val TAG = "VcVerifierInstrumentedTest"
  }
}

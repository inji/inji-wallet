package io.mosip.residentapp.sdkcontract.tests.vcVerifier

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.prettyPrint
import io.mosip.vercred.vcverifier.PresentationVerifier
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PresentationVerifierInstrumentedTest {
  @Test
  fun verifyPresentation() {
    val presentationVerifier = PresentationVerifier()
    val livePresentation = SdkContractTestSupport.lastBuiltPresentation
    assertTrue(
      "No live presentation found.",
      !livePresentation.isNullOrBlank(),
    )
    Log.i(TAG, prettyPrint(livePresentation))
    Log.i(TAG, "using live built presentation")
    //verify
    val result = presentationVerifier.verifyV2(livePresentation!!)
    Log.i(TAG, prettyPrint(result))

    assertTrue(
      "Presentation proof verification failed: ${result.proofVerificationResult.verificationMessage}",
      result.proofVerificationResult.verificationStatus,
    )
    assertTrue("vcResults is empty", result.vcResults.isNotEmpty())
    result.vcResults.forEachIndexed { index, vcResult ->
      assertTrue("vcResults[$index].vc is blank", vcResult.vc.isNotBlank())
      assertTrue(
        "vcResults[$index] verification failed: ${vcResult.verificationResult.verificationMessage}",
        vcResult.verificationResult.verificationStatus,
      )
    }
  }

  private companion object {
    const val TAG = "PresentationVerifierInstrumentedTest"
  }
}

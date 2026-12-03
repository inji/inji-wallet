package io.mosip.residentapp.sdkcontract.suites

import io.mosip.residentapp.sdkcontract.tests.CredentialPresentationInstrumentedTest
import io.mosip.residentapp.sdkcontract.tests.SunbirdCredentialDownloadInstrumentedTest
import io.mosip.residentapp.sdkcontract.tests.vcVerifier.CredentialsVerifierInstrumentedTest
import io.mosip.residentapp.sdkcontract.tests.vcVerifier.PresentationVerifierInstrumentedTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

@RunWith(Suite::class)
@Suite.SuiteClasses(
    SunbirdCredentialDownloadInstrumentedTest::class,
    CredentialPresentationInstrumentedTest::class,
    CredentialsVerifierInstrumentedTest::class,
    PresentationVerifierInstrumentedTest::class
)
class SunbirdFlowSuite {
}

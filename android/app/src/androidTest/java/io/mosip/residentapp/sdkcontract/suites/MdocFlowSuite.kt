package io.mosip.residentapp.sdkcontract.suites

import io.mosip.residentapp.sdkcontract.tests.MdocCredentialDownloadInstrumentedTest
import io.mosip.residentapp.sdkcontract.tests.vcVerifier.CredentialsVerifierInstrumentedTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

@RunWith(Suite::class)
@Suite.SuiteClasses(
  MdocCredentialDownloadInstrumentedTest::class,
  CredentialsVerifierInstrumentedTest::class,
)
class MdocFlowSuite {
}

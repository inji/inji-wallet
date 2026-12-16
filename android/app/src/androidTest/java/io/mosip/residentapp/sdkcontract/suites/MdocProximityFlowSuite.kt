package io.mosip.residentapp.sdkcontract.suites

import io.mosip.residentapp.sdkcontract.tests.MdocCredentialDownloadInstrumentedTest
import io.mosip.residentapp.sdkcontract.tests.mdocBle.MdocProximityHolderAutomationInstrumentedTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

@RunWith(Suite::class)
@Suite.SuiteClasses(
  MdocCredentialDownloadInstrumentedTest::class,
  MdocProximityHolderAutomationInstrumentedTest::class,
)
class MdocProximityFlowSuite {
}


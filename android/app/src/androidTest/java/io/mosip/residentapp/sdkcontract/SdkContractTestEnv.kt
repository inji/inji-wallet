package io.mosip.residentapp.sdkcontract

import androidx.test.platform.app.InstrumentationRegistry

object SdkContractTestEnv {

    //base URLs
    val mimotoHost: String by lazy { argument("mimotoHost", trimTrailingSlash = true) }
    val verifyHost: String by lazy { argument("verifyHost", trimTrailingSlash = true) }

    val mockIndividualId: String by lazy { argument("mockIndividualId") }
    val mockOtp: String by lazy { argument("mockOtp") }
    val mdocIndividualId: String by lazy { argument("mdocIndividualId") }
    val sunbirdPolicyName: String by lazy { argument("sunbirdPolicyName") }
    val sunbirdPolicyNumber: String by lazy { argument("sunbirdPolicyNumber") }
    val sunbirdDob: String by lazy { argument("sunbirdDob") } // yyyy-MM-dd
    val trustedVerifiers: String by lazy { argument("trustedVerifiers") }

    val stayProtectedIssuerId: String by lazy { argument("stayProtectedIssuerId") }
    val stayProtectedCredentialConfigurationId: String by lazy { argument("stayProtectedCredentialConfigurationId") }
    val mockIssuerId: String by lazy { argument("mockIssuerId") }
    val mockCredentialConfigurationId: String by lazy { argument("mockCredentialConfigurationId") }
    val mdocIssuerId: String by lazy { argument("mdocIssuerId") }
    val mdocCredentialConfigurationId: String by lazy { argument("mdocCredentialConfigurationId") }

    private fun argument(name: String, trimTrailingSlash: Boolean = false): String =
        InstrumentationRegistry.getArguments().getString(name)
            ?.trim()
            ?.let { if (trimTrailingSlash) it.trimEnd('/') else it }
            ?.takeIf { it.isNotEmpty() }
          ?: error("Missing test environment variable $name")
}

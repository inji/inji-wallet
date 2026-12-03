package io.mosip.residentapp.sdkcontract

import androidx.test.platform.app.InstrumentationRegistry

object SdkContractTestEnv {
    val mimotoHost: String by lazy { argument("mimotoHost") }
    val verifyHost: String by lazy { argument("verifyHost") }

    private fun argument(name: String): String =
        InstrumentationRegistry.getArguments().getString(name)
            ?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
          ?: error("Missing test environment variable $name")
}

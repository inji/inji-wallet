package io.mosip.residentapp.sdkcontract.tests

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mosip.openID4VP.constants.FormatType
import io.mosip.residentapp.sdkcontract.authenticators.EsignetAuthMethod
import io.mosip.residentapp.sdkcontract.authenticators.EsignetWebViewAuthenticator
import io.mosip.residentapp.sdkcontract.resolvers.IssuerRuntimeConfig
import io.mosip.residentapp.sdkcontract.resolvers.MimotoIssuerConfigResolver
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.TRACEABILITY_ID
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.logBanner
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.logMultiline
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.prettyPrint
import io.mosip.residentapp.sdkcontract.SdkDownloadCallbacks
import io.mosip.vciclient.VCIClient
import io.mosip.vciclient.authorizationCodeFlow.AuthorizationMethod
import io.mosip.vciclient.authorizationCodeFlow.clientMetadata.ClientMetadata
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MdocCredentialDownloadInstrumentedTest {
  @Test
  fun downloadsRealCredentialFromTrustedIssuer(){
    val runtimeConfig = MimotoIssuerConfigResolver.resolveOrFallback(
      issuerId = MOCK_ISSUER_ID,
      credentialConfigurationId = CREDENTIAL_CONFIGURATION_ID,
      fallback = IssuerRuntimeConfig(
        issuerId = MOCK_ISSUER_ID,
        credentialIssuer = CREDENTIAL_ISSUER,
        credentialConfigurationId = CREDENTIAL_CONFIGURATION_ID,
        tokenEndpointProxy = MIMOTO_TOKEN_PROXY,
        clientId = CLIENT_ID,
      ),
    )
    val vciClient = VCIClient(TRACEABILITY_ID)
    val callbacks = SdkDownloadCallbacks(
      tokenEndpointOverride = runtimeConfig.tokenEndpointProxy,
      clientId = runtimeConfig.clientId,
    )

    val authenticator = EsignetWebViewAuthenticator(
      instrumentation = InstrumentationRegistry.getInstrumentation(),
      authMethod = EsignetAuthMethod.Otp(INDIVIDUAL_ID,OTP)
    )

    val credentialResponse = runBlocking {
      vciClient.fetchCredentialsFromTrustedIssuer(
        credentialIssuer = runtimeConfig.credentialIssuer,
        credentialConfigurationId = runtimeConfig.credentialConfigurationId,
        getTokenResponse = { tokenRequest -> callbacks.exchangeToken(tokenRequest) },
        clientMetadata = ClientMetadata(runtimeConfig.clientId, REDIRECT_URI),
        authorizations = listOf(
          AuthorizationMethod.RedirectToWeb(
            openWebPage = { authorizationUrl ->
              Log.i(TAG, "authorizationUrl = $authorizationUrl")
              mapOf("code" to authenticator.obtainAuthorizationCode(authorizationUrl))
            },
          ),
        ),
        getProofs = {metadata -> callbacks.buildProofs(metadata)},
        downloadTimeoutInMillis = DOWNLOAD_TIMEOUT_MILLIS,
      )
    }

    logBanner(TAG, "CREDENTIAL DOWNLOADED")
    logMultiline(TAG, prettyPrint(credentialResponse))

    //credentials
    val credentials = credentialResponse.credentials
    assertNotNull("CredentialResponse carried no credentials list", credentials)
    assertFalse("Issuer returned zero credentials", credentials!!.isEmpty())

    //Credential Configuration ID
    assertEquals(
      "Unexpected credentialConfigurationId",
      runtimeConfig.credentialConfigurationId,
      credentialResponse.credentialConfigurationId,
    )

    //Credential issuer
    assertEquals(
      "Unexpected credentialIssuer",
      runtimeConfig.credentialIssuer,
      credentialResponse.credentialIssuer,
    )

    val credential = credentials.first().credential
    assertNotNull("CredentialItem carried no credential payload", credential)
    assertTrue("Mdoc credential payload is not a string", credential!!.isJsonPrimitive)

    val credentialMdoc = credential.asString
    SdkContractTestSupport.lastDownloadedCredential =
      SdkContractTestSupport.DownloadedCredential(credentialJson = credentialMdoc, format = FormatType.MSO_MDOC)
    SdkContractTestSupport.lastHolderPrivateKey = callbacks.lastUsedHolderEcPrivateKey
    SdkContractTestSupport.lastCredentialConfigurationId = CREDENTIAL_CONFIGURATION_ID
    Log.i(TAG, "PASS - downloaded a real SD-JWT credential bound to the test holder key")

  }

  private companion object {
    const val TAG = "MdocCredentialDownloadTest"
    const val MOCK_ISSUER_ID = "MockMdl"
    //fallbacks
    const val CREDENTIAL_ISSUER = "https://injicertify-mdl.released.mosip.net"
    const val CREDENTIAL_CONFIGURATION_ID = "DrivingLicenseCredential"
    const val MIMOTO_TOKEN_PROXY = "https://api.qainji.mosip.net/v1/mimoto/get-token/MockMdl"
    const val CLIENT_ID = "mpartner-qainji-mimoto-mock-oidc"
    const val REDIRECT_URI = "io.mosip.residentapp.inji://oauthredirect"
    const val INDIVIDUAL_ID = "2154189532"
    const val OTP = "111111"
    const val DOWNLOAD_TIMEOUT_MILLIS = 60_000L
  }
}

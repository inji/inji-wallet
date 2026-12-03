package io.mosip.residentapp.sdkcontract.tests

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.TRACEABILITY_ID
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.logBanner
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.logMultiline
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.prettyPrint
import io.mosip.vciclient.VCIClient
import io.mosip.vciclient.authorizationCodeFlow.AuthorizationMethod
import io.mosip.vciclient.authorizationCodeFlow.clientMetadata.ClientMetadata
import io.mosip.openID4VP.constants.FormatType
import io.mosip.residentapp.sdkcontract.authenticators.EsignetAuthMethod
import io.mosip.residentapp.sdkcontract.authenticators.EsignetWebViewAuthenticator
import io.mosip.residentapp.sdkcontract.resolvers.IssuerRuntimeConfig
import io.mosip.residentapp.sdkcontract.resolvers.MimotoIssuerConfigResolver
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport
import io.mosip.residentapp.sdkcontract.SdkDownloadCallbacks
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Callbacks
 * openWebPage->to get an authcode
 * getTokenResponse->to get a token
 * getProofs->build proofs
 */
@RunWith(AndroidJUnit4::class)
class MockCredentialDownloadInstrumentedTest {

    @Test
    fun downloadsRealCredentialFromTrustedIssuer() {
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
          authMethod = EsignetAuthMethod.Otp(
            individualId = INDIVIDUAL_ID,
            otp = OTP,
          ),
        )

        val credentialResponse = runBlocking {
            vciClient.fetchCredentialsFromTrustedIssuer(
                credentialIssuer = runtimeConfig.credentialIssuer,
                credentialConfigurationId = runtimeConfig.credentialConfigurationId,
                clientMetadata = ClientMetadata(runtimeConfig.clientId, REDIRECT_URI),
                getTokenResponse = { tokenRequest -> callbacks.exchangeToken(tokenRequest) },
                authorizations = listOf(
                    AuthorizationMethod.RedirectToWeb(
                        openWebPage = { authorizationUrl ->
                            Log.i(TAG, "authorizationUrl = $authorizationUrl")
                            mapOf("code" to authenticator.obtainAuthorizationCode(authorizationUrl))
                        },
                    ),
                ),
                getProofs = { metadata -> callbacks.buildProofs(metadata) },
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
      //SD-JWT credentials are returned as a plain string, not a JSON object
      assertTrue("SD-JWT credential payload is not a string", credential!!.isJsonPrimitive)

      val credentialSdJwt = credential.asString
      assertTrue("SD-JWT has no disclosure separator '~'", credentialSdJwt.contains("~"))

      val sdJwtPayload = decodeSdJwtPayload(credentialSdJwt)
      Log.i(TAG, prettyPrint(sdJwtPayload))
      assertEquals("Unexpected vct", CREDENTIAL_CONFIGURATION_ID, sdJwtPayload.optString("vct"))
      assertEquals("Validation of INDIVIDUAL ID", INDIVIDUAL_ID, sdJwtPayload.optString("UIN"))
      val credentialId = sdJwtPayload.optString("id")
        .ifBlank { "${java.util.UUID.randomUUID()}_injicertify-mock-sd-jwt" }

      SdkContractTestSupport.lastDownloadedCredential =
        SdkContractTestSupport.DownloadedCredential(credentialSdJwt, credentialId, FormatType.VC_SD_JWT)
      SdkContractTestSupport.lastHolderPrivateKey = callbacks.lastUsedHolderEcPrivateKey
      SdkContractTestSupport.lastCredentialConfigurationId = CREDENTIAL_CONFIGURATION_ID
      Log.i(TAG, "PASS - downloaded a real SD-JWT credential bound to the test holder key")
    }

    //compact SD-JWT: <header>.<payload>.<signature>~<disclosure>~...~
    private fun decodeSdJwtPayload(sdJwt: String): JSONObject {
        val payload = sdJwt.substringBefore('~').split('.')[1]
        val decoded = android.util.Base64.decode(
            payload,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
        )
        return JSONObject(String(decoded, Charsets.UTF_8))
    }

    private companion object {
        const val TAG = "MockCredentialDownloadTest"
        const val MOCK_ISSUER_ID = "Mock"
        //fallbacks
        const val CREDENTIAL_ISSUER = "https://injicertify-mock.released.mosip.net"
        const val CREDENTIAL_CONFIGURATION_ID = "MockVerifiableCredential_SD_JWT"
        const val MIMOTO_TOKEN_PROXY = "https://api.qainji.mosip.net/v1/mimoto/get-token/Mock"
        const val CLIENT_ID = "mpartner-qainji-mimoto-mock-oidc"
        const val REDIRECT_URI = "io.mosip.residentapp.inji://oauthredirect"

        const val INDIVIDUAL_ID = "1231231231"
        const val OTP = "111111"

        const val DOWNLOAD_TIMEOUT_MILLIS = 60_000L
    }
}

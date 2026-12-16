package io.mosip.residentapp.sdkcontract.tests

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.gson.Gson
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.TRACEABILITY_ID
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.logBanner
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.logMultiline
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport.prettyPrint
import io.mosip.openID4VP.OpenID4VP
import io.mosip.openID4VP.authorizationRequest.AuthorizationDcqlRequest
import io.mosip.openID4VP.authorizationRequest.AuthorizationRequest
import io.mosip.openID4VP.authorizationRequest.Verifier
import io.mosip.openID4VP.authorizationRequest.WalletConfig
import io.mosip.openID4VP.authorizationResponse.vpTokenSigningResult.VPTokenSigningResult
import io.mosip.openID4VP.constants.FormatType
import io.mosip.openID4VP.constants.SpecVersion
import io.mosip.openID4VP.wallet.Credential
import io.mosip.residentapp.sdkcontract.SdkContractTestEnv
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.runner.RunWith
import java.net.URLEncoder
import java.security.SecureRandom
import java.security.Signature
import java.util.concurrent.TimeUnit

private enum class ClientIdentification {
    PRE_REGISTERED,
    DID,
    X509;

    fun clientId(verifyHost: String): String {
        val host = verifyHost.removePrefix("https://").removePrefix("http://")
        return when (this) {
            PRE_REGISTERED -> "$host/"
            DID -> "decentralized_identifier:did:web:$host:v1:verify"
            X509 -> ""
        }
    }
}

/**
 *  SDK calls
 *  1.AuthenticateVerifier
 *  2.ConstructUnsignedVPToken
 *  3.ConstructVPResponse (local, no network) -> stored for the vc-verifier test
 *  4.SendVPResponseToVerifier
 */
@RunWith(AndroidJUnit4::class)
class CredentialPresentationInstrumentedTest {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Test
    fun presentCredentialToVerifier() {
        val walletConfig = WalletConfig(trustedVerifiers = fetchTrustedVerifiers())
        val openid4vp = OpenID4VP(TRACEABILITY_ID, walletConfig)

        val credentialConfigurationId = SdkContractTestSupport.lastCredentialConfigurationId
            ?: error("lastCredentialConfigurationId is null")
        val identification = CLIENT_IDENTIFICATION[credentialConfigurationId]
            ?: error("No client identification mapped for credential configuration id '$credentialConfigurationId'")

        logBanner(TAG, "STEP 1 – AUTHENTICATE VERIFIER ($identification)")
        val authorizationRequest = fetchAuthorizationRequestForDCQLQuery(identification)
        Log.i(TAG, "authorization request = $authorizationRequest")
        @Suppress("UNCHECKED_CAST")
        val authRequest : AuthorizationRequest = when (authorizationRequest) {
            is String -> openid4vp.authenticateVerifier(authorizationRequest)
            is Map<*, *> -> openid4vp.authenticateVerifier(authorizationRequest as Map<String, Any>)
            else -> error("Unsupported authorization request type: ${authorizationRequest::class.java.name}")
        }
        logMultiline(TAG, prettyPrint(authRequest))

        //validations
        assertEquals("clientId", identification.clientId(VERIFY_HOST), authRequest.clientId)
        assertEquals("responseMode", "direct_post", authRequest.responseMode)
        assertEquals("responseType", "vp_token", authRequest.responseType)
        assertNotNull("responseUri", authRequest.responseUri)
        assertTrue("responseUri is https", authRequest.responseUri!!.startsWith("https://"))
        assertTrue("nonce is not blank", authRequest.nonce.isNotBlank())
        val dcqlRequest = authRequest as AuthorizationDcqlRequest
        val dcqlCredentialId = DCQL_CREDENTIAL_IDS[SdkContractTestSupport.lastCredentialConfigurationId]
            ?: error("No DCQL credential id mapped for '${SdkContractTestSupport.lastCredentialConfigurationId}'")
        assertEquals(
            "dcql credential id",
            dcqlCredentialId,
            dcqlRequest.dcqlQuery.credentials.first().id,
        )

        logBanner(TAG, "STEP 2 – CONSTRUCT UNSIGNED VP TOKEN")
        val lastDownloadedCredential = SdkContractTestSupport.lastDownloadedCredential
        assumeTrue(
            "No live credential found. Run SunbirdDownloadThenPresentSuite to execute download -> present -> verify in one process.",
            lastDownloadedCredential != null,
        )
        val resolvedJson = lastDownloadedCredential!!.credentialJson
        val resolvedId  = lastDownloadedCredential.credentialId
        Log.i(TAG, "using live downloaded credential id = ${lastDownloadedCredential.credentialId}")
        @Suppress("UNCHECKED_CAST")
        val credential = if (lastDownloadedCredential.format == FormatType.LDP_VC) {
          @Suppress("UNCHECKED_CAST")
          Credential(lastDownloadedCredential.format, Gson().fromJson(resolvedJson, Map::class.java) as Map<String, Any>, resolvedId)
        } else {
          Credential(lastDownloadedCredential.format, resolvedJson, resolvedId)
        }
        val selectedVCs = mapOf(dcqlCredentialId to listOf(credential))
        val unsignedTokens = openid4vp.constructUnsignedVPToken(selectedVCs)
        logMultiline(TAG, prettyPrint(unsignedTokens))

        //validations
        assertTrue("unsignedTokens is not empty", unsignedTokens.isNotEmpty())
        val token = unsignedTokens.first()
        assertTrue("token id is not blank", token.id.isNotBlank())
        assertTrue("signatureAlgorithm is not blank", token.signatureAlgorithm.isNotBlank())
        assertTrue("dataToSign is not empty", token.dataToSign.isNotEmpty())

        //signing data
        logBanner(TAG, "STEP 3–SIGN DATA")
        val signingResults = unsignedTokens.map { t ->
            VPTokenSigningResult(t.id, signBytes(t.dataToSign, t.signatureAlgorithm))
        }

        // construct vp_token for vc-verifier
        logBanner(TAG, "STEP 4–CONSTRUCT & STORE PRESENTATION")
        val authorizationResponse = openid4vp.constructVPResponse(signingResults)
        val vpToken = authorizationResponse["vp_token"]
          ?: error("constructVPResponse did not return a 'vp_token' entry: $authorizationResponse")
        val vpTokenJson = if (vpToken is String) vpToken else Gson().toJson(vpToken)
        logMultiline(TAG, vpTokenJson)
        val presentations = JSONObject(vpTokenJson).getJSONArray(dcqlCredentialId)
        val presentationForVerifier = if (lastDownloadedCredential.format == FormatType.LDP_VC) {
          presentations.getJSONObject(0).toString()
        } else {
          presentations.getString(0)
        }
        logMultiline(TAG, presentationForVerifier)
        SdkContractTestSupport.lastBuiltPresentation = presentationForVerifier
        Log.i(TAG, "stored built presentation for vc-verifier test")

        //submitting presentation
        logBanner(TAG, "STEP 5–SUBMIT PRESENTATION")
        val verifierResponse = openid4vp.sendVPResponseToVerifier(signingResults)
        logMultiline(TAG, prettyPrint(verifierResponse))
        Log.i(TAG, "verifier status = ${verifierResponse.statusCode}")
        assertEquals("verifier statusCode", 200, verifierResponse.statusCode)
    }

    //dcql request
    private fun fetchAuthorizationRequestForDCQLQuery(identification: ClientIdentification): Any {
        if (identification == ClientIdentification.X509) TODO("x509 client identification")
        val credentialConfigurationId = SdkContractTestSupport.lastCredentialConfigurationId
            ?: error("lastCredentialConfigurationId is null")
        val dcqlCredentialId = DCQL_CREDENTIAL_IDS[credentialConfigurationId]
            ?: error("No DCQL credential id mapped for credential configuration id '$credentialConfigurationId'")
        val dcqlCredentialType = DCQL_CREDENTIAL_TYPES[credentialConfigurationId]
            ?: error("No DCQL credential type mapped for credential configuration id '$credentialConfigurationId'")
        val formatType = FORMAT_TYPE[credentialConfigurationId]
            ?: error("No Format type mapped for credential configuration id '$credentialConfigurationId'")
        val nonce = android.util.Base64.encodeToString(
            ByteArray(32).also { SecureRandom().nextBytes(it) },
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
        )
        val requestBody = mapOf(
            "clientId" to identification.clientId(VERIFY_HOST),
            "nonce" to nonce,
            "dcqlQuery" to mapOf(
                "credentials" to listOf(
                    mapOf(
                        "format" to formatType,
                        "id" to dcqlCredentialId,
                        "meta" to mapOf(
                            if(credentialConfigurationId.equals("MockVerifiableCredential_SD_JWT")) "vct_values" to listOf(dcqlCredentialType)
                            else "type_values" to listOf(listOf(dcqlCredentialType))
                        ),
                        "multiple" to true,
                    ),
                ),
            ),
            "responseMode" to "direct_post",
        )

        val request = Request.Builder()
            .url(VP_REQUEST_V2_URL)
            .post(Gson().toJson(requestBody).toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            check(response.isSuccessful) {
                "vp-request failed: HTTP ${response.code} $responseBody"
            }
            Log.i(TAG, "vp-request response = $responseBody")

            val json = Gson().fromJson(responseBody, Map::class.java)
            Log.i(TAG, "Transaction Id: ${json["transactionId"]}")
            Log.i(TAG, "Request Id: ${json["requestId"]}")

            @Suppress("UNCHECKED_CAST")
            val authorizationDetails = json["authorizationDetails"] as? Map<String, Any>
            if (authorizationDetails != null && identification == ClientIdentification.PRE_REGISTERED) {
                val requestId = requireNotNull(json["requestId"] as? String) {
                    "vp-request response has no requestId: $responseBody"
                }
                return authorizationDetails.mapKeys { (key, _) -> camelToSnakeCase(key) } +
                    ("state" to requestId)
            }

            val requestUri = requireNotNull(json["requestUri"] as? String) {
                "vp-request response has neither authorizationDetails nor requestUri: $responseBody"
            }
            return "openid4vp://authorize?" +
                "client_id=${URLEncoder.encode(identification.clientId(VERIFY_HOST), "UTF-8")}" +
                "&request_uri=${URLEncoder.encode(requestUri, "UTF-8")}"
        }
    }

    private fun camelToSnakeCase(key: String): String =
        key.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()

    private fun fetchTrustedVerifiers(): List<Verifier> {
        val request = Request.Builder()
            .url(TRUSTED_VERIFIERS_URL)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            check(response.isSuccessful) {
                "trusted verifiers fetch failed: HTTP ${response.code} $responseBody"
            }

            val hostWithoutScheme = VERIFY_HOST.removePrefix("https://").removePrefix("http://")
            val root = JSONObject(responseBody)
            val verifiersJson = root.optJSONObject("response")?.optJSONArray("verifiers")
                ?: error("trusted verifiers response missing 'response.verifiers' array")

            val verifiers = mutableListOf<Verifier>()
            for (i in 0 until verifiersJson.length()) {
                val verifierJson = verifiersJson.getJSONObject(i)
                val clientId = resolveVerifierTemplate(verifierJson.getString("client_id"), hostWithoutScheme)
                val responseUris = verifierJson.optJSONArray("response_uris")
                    ?.let { array -> (0 until array.length()).map { resolveVerifierTemplate(array.getString(it), hostWithoutScheme) } }
                    ?: emptyList()

                if (responseUris.isEmpty()) continue

                verifiers.add(
                    Verifier(
                        clientId = clientId,
                        responseUris = responseUris,
                        allowUnsignedRequest = verifierJson.optBoolean("allow_unsigned_request", false),
                        specVersion = parseSpecVersion(verifierJson.optString("spec_version", "v1")),
                    ),
                )
            }

            check(verifiers.isNotEmpty()) { "No valid trusted verifiers resolved from trusted verifiers config." }
            Log.i(TAG, "Loaded trusted verifiers count=${verifiers.size}")
            return verifiers
        }
    }

    private fun resolveVerifierTemplate(input: String, hostWithoutScheme: String): String =
        input.replace("\${mosip.injiverify.host}", hostWithoutScheme)

    private fun parseSpecVersion(raw: String): SpecVersion {
        return when (raw.trim().lowercase()) {
            "v1" -> SpecVersion.V1
            "draft23" -> SpecVersion.DRAFT_23
            else -> error("Unsupported spec_version '$raw' in trusted verifiers config.")
        }
    }

    private fun signBytes(dataToSign: ByteArray, algorithm: String): ByteArray {
        Log.i(TAG, "signing – algorithm=$algorithm dataLen=${dataToSign.size}")
        val livePrivateKey = requireNotNull(SdkContractTestSupport.lastHolderPrivateKey) {
            "Missing holder EC private key for $algorithm signing. " +
                "Run SunbirdDownloadThenPresentSuite so the credential download step stores the holder key."
        }
        Log.i(TAG, "signing with lastDownloadedCredential holder EC key from credential download")
        return signEcdsaRawRS(dataToSign, livePrivateKey)
    }

    private fun signEcdsaRawRS(dataToSign: ByteArray, privateKey: java.security.PrivateKey): ByteArray {
        val derSignature = Signature.getInstance("SHA256withECDSA").apply {
            initSign(privateKey)
            update(dataToSign)
        }.sign()
        return derToRawEcdsaSignature(derSignature, componentLength = 32)
    }

    //der to raw transformation
    private fun derToRawEcdsaSignature(derSignature: ByteArray, componentLength: Int): ByteArray {
        var index = 0
        require(derSignature[index] == 0x30.toByte()) { "Not a DER sequence" }
        index++
        index += derLengthByteCount(derSignature, index)

        require(derSignature[index] == 0x02.toByte()) { "Expected INTEGER for r" }
        index++
        val rLen = derSignature[index].toInt() and 0xFF
        index++
        val r = derSignature.copyOfRange(index, index + rLen)
        index += rLen

        require(derSignature[index] == 0x02.toByte()) { "Expected INTEGER for s" }
        index++
        val sLen = derSignature[index].toInt() and 0xFF
        index++
        val s = derSignature.copyOfRange(index, index + sLen)

        return toFixedLength(r, componentLength) + toFixedLength(s, componentLength)
    }

    private fun derLengthByteCount(der: ByteArray, lengthOffset: Int): Int {
        val first = der[lengthOffset].toInt() and 0xFF
        return if (first and 0x80 == 0) 1 else 1 + (first and 0x7F)
    }

    //convert to fixed 32 length
    private fun toFixedLength(bytes: ByteArray, length: Int): ByteArray {
        val trimmed = if (bytes.size > length && bytes[0] == 0x00.toByte()) {
            bytes.copyOfRange(1, bytes.size)
        } else {
            bytes
        }
        return when {
            trimmed.size == length -> trimmed
            trimmed.size < length -> ByteArray(length - trimmed.size) + trimmed
            else -> trimmed.copyOfRange(trimmed.size - length, trimmed.size)
        }
    }

    private companion object {
        const val TAG = "CredentialPresentationTest"
        //DCQL constants
        val VERIFY_HOST get() = SdkContractTestEnv.verifyHost
        val VP_REQUEST_V2_URL get() = "$VERIFY_HOST/v1/verify/v2/vp-session-request"
        val TRUSTED_VERIFIERS_URL get() = SdkContractTestEnv.trustedVerifiers

        //credential configuration id -> how the verifier is identified. Switch an entry to DID to test that flow
        val CLIENT_IDENTIFICATION = mapOf(
            "InsuranceCredential" to ClientIdentification.PRE_REGISTERED,
            "MOSIPVerifiableCredential" to ClientIdentification.DID,
            "LifeInsuranceCredential" to ClientIdentification.DID,
            "RegistrationReceiptCredential" to ClientIdentification.DID,
            "MockVerifiableCredential_SD_JWT" to ClientIdentification.DID,
        )

        //credential configuration id -> DCQL credential id
        val DCQL_CREDENTIAL_IDS = mapOf(
            "InsuranceCredential" to "health_insurance_credential_id",
            "MOSIPVerifiableCredential" to "mosip_verifiable_credential_id",
            "LifeInsuranceCredential" to "life_insurance_credential_id",
            "RegistrationReceiptCredential" to "land_statement_credential_id",
            "MockVerifiableCredential_SD_JWT" to "mock_identity_sd_jwt_credential_id",
        )

        val FORMAT_TYPE = mapOf(
          "InsuranceCredential" to "ldp_vc",
          "MOSIPVerifiableCredential" to "ldp_vc",
          "LifeInsuranceCredential" to "ldp_vc",
          "RegistrationReceiptCredential" to "ldp_vc",
          "MockVerifiableCredential_SD_JWT" to "dc+sd-jwt",
        )

        //credential configuration id -> DCQL credential type
        val DCQL_CREDENTIAL_TYPES = mapOf(
            "InsuranceCredential" to "https://inji.github.io/inji-config/contexts/insurance-context.json#InsuranceCredential",
            "MOSIPVerifiableCredential" to "https://inji.github.io/inji-config/contexts/mosip-identity-context.json#MOSIPVerifiableCredential",
            "LifeInsuranceCredential" to "https://inji.github.io/inji-config/contexts/insurance-context.json#InsuranceCredential",
            "RegistrationReceiptCredential" to "https://inji.github.io/inji-config/contexts/landregistry-registration-receipt-context.json#RegistrationReceiptCredential",
            "MockVerifiableCredential_SD_JWT" to "MockVerifiableCredential_SD_JWT",
        )
    }
}

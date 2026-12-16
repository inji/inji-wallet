package io.mosip.residentapp.sdkcontract.tests.mdocBle

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mosip.openID4VP.OpenID4VP
import io.mosip.openID4VP.authorizationRequest.WalletConfig
import io.mosip.openID4VP.mdoc.MdocProximity
import io.mosip.openID4VP.mdoc.MdocSigningInput
import io.mosip.residentapp.sdkcontract.SdkContractTestSupport
import io.mosip.tuvali.iso.MdocCallbacks
import io.mosip.tuvali.iso.MdocPresentationOptions
import io.mosip.tuvali.iso.MdocPresenter
import io.mosip.tuvali.iso.MdocProgress
import io.mosip.tuvali.iso.MdocRequest
import io.mosip.tuvali.iso.MdocResult
import io.mosip.tuvali.iso.MdocSharingDecision
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.PrivateKey
import java.security.Signature
import kotlin.time.Duration.Companion.milliseconds

@RunWith(AndroidJUnit4::class)
class MdocProximityHolderAutomationInstrumentedTest {

    @Test
    fun presenterAndOpenId4Vp_startSession_emitQr_andCancelWithoutReader() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val holderFlow = HolderMdocAutomationFlow(
            presenter = MdocPresenter(context),
            openId4VP = OpenID4VP(SdkContractTestSupport.TRACEABILITY_ID, WalletConfig()),
            downloadedMdoc = resolveDownloadedMdoc(),
            holderPrivateKey = resolveDownloadedHolderPrivateKey(),
        )

        val qrTextDeferred = CompletableDeferred<String>()
        val resultDeferred = CompletableDeferred<Result<MdocResult>>()

        val presenterJob = launch(Dispatchers.Default) {
            runCatching {
                holderFlow.presenter.present(
                    MdocPresentationOptions(),
                    object : MdocCallbacks {
                        override suspend fun onQrReady(qrText: String) {
                            Log.i(TAG, "MDOC_QR_TEXT=$qrText")
                            Log.i(TAG, "Mdoc engagement QR is ready.")
                            Log.i(TAG, "MDOC_QR_READY_HOLD_MS=$DEFAULT_HOLD_SECONDS")
                            qrTextDeferred.complete(qrText)
                        }

                        override fun onProgress(progress: MdocProgress) {
                            Log.i(TAG, "Mdoc progress: ${progress.name}")
                        }

                        override suspend fun onRequest(request: MdocRequest): MdocSharingDecision {
                            Log.i(
                                TAG,
                                "Mdoc request received: requestNumber=${request.requestNumber}, " +
                                    "documents=${request.documents.size}, " +
                                    "docTypes=${request.documents.joinToString(",") { it.docType }}",
                            )
                            request.documents.forEachIndexed { index, document ->
                                val namespaces = document.nameSpaces.keys.joinToString(",")
                                Log.i(
                                    TAG,
                                    "Mdoc request doc[$index]: docType=${document.docType}, " +
                                        "namespaces=[$namespaces], readerTrust=${document.readerTrust}",
                                )
                            }
                            val decision = holderFlow.buildDecision(request)
                            Log.i(TAG, "Mdoc response decision prepared: $decision")
                            return decision
                        }
                    },
                )
            }.let { resultDeferred.complete(it) }
        }

        val qrText = waitForDeferred(qrTextDeferred, QR_TIMEOUT_MS, "No mdoc engagement QR emitted.")
        assertTrue("Expected mdoc engagement QR. Received: $qrText", qrText.startsWith("mdoc:"))

        delay(DEFAULT_HOLD_SECONDS.milliseconds)
        if (!resultDeferred.isCompleted) {
            holderFlow.presenter.cancel()
        }
        val result = waitForDeferred(
            resultDeferred,
            CANCEL_TIMEOUT_MS,
            "Session did not complete after cancel.",
        ).getOrElse { throw AssertionError("Mdoc session failed with exception: ${it.message}", it) }
        assertTrue(
            "Unexpected mdoc session result after hold/cancel window. Received: $result",
          result is MdocResult.Completed,
        )

        presenterJob.cancelAndJoin()
    }

    private fun resolveDownloadedMdoc(): String {
        val downloaded = SdkContractTestSupport.lastDownloadedCredential
            ?.takeIf { it.format.name == "MSO_MDOC" }
            ?.credentialJson
            .orEmpty()
            .trim()
        require(downloaded.isNotBlank()) {
            "Missing downloaded mdoc credential. Run MdocCredentialDownloadInstrumentedTest in the same suite before proximity sharing."
        }
        return downloaded
    }

    private fun resolveDownloadedHolderPrivateKey(): PrivateKey {
        return requireNotNull(SdkContractTestSupport.lastHolderPrivateKey) {
            "Missing downloaded holder private key. Run MdocCredentialDownloadInstrumentedTest in the same suite before proximity sharing."
        }.also {
            Log.i(TAG, "Using holder private key from SdkContractTestSupport.lastHolderPrivateKey.")
        }
    }

    private suspend fun <T> waitForDeferred(
        deferred: CompletableDeferred<T>,
        timeoutMs: Long,
        failureMessage: String,
    ): T {
        return try {
            withTimeout(timeoutMs) { deferred.await() }
        } catch (_: Exception) {
            throw AssertionError(failureMessage)
        }
    }

    private data class HolderMdocAutomationFlow(
        val presenter: MdocPresenter,
        val openId4VP: OpenID4VP,
        val downloadedMdoc: String,
        val holderPrivateKey: PrivateKey,
    ) {
        suspend fun buildDecision(request: MdocRequest): MdocSharingDecision {
            require(downloadedMdoc.isNotBlank()) { "Downloaded mdoc payload must not be blank." }
            // OpenID4VP is intentionally instantiated as part of the holder automation surface.
            openId4VP.hashCode()
            val response = MdocProximity.buildDeviceResponse(
                request.sessionTranscript,
                listOf(downloadedMdoc),
                ::sign,
            )
            Log.i(TAG, "Mdoc device response generated (bytes=${response.size})")
            return MdocSharingDecision.Send(response)
        }

        private suspend fun sign(input: MdocSigningInput): ByteArray {
            val derSignature = Signature.getInstance("SHA256withECDSA").apply {
                initSign(holderPrivateKey)
                update(input.dataToSign)
            }.sign()
            return derToRawEcdsaSignature(derSignature, 32)
        }

        private fun derToRawEcdsaSignature(derSignature: ByteArray, componentLength: Int): ByteArray {
            var index = 0
            require(derSignature[index] == 0x30.toByte()) { "Not a DER sequence." }
            index++
            index += derLengthByteCount(derSignature, index)

            require(derSignature[index] == 0x02.toByte()) { "Expected INTEGER for r." }
            index++
            val rLen = derSignature[index].toInt() and 0xFF
            index++
            val r = derSignature.copyOfRange(index, index + rLen)
            index += rLen

            require(derSignature[index] == 0x02.toByte()) { "Expected INTEGER for s." }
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
    }

    private companion object {
        const val TAG = "MdocProximityHolderIT"
        const val QR_TIMEOUT_MS = 15_000L
        const val CANCEL_TIMEOUT_MS = 15_000L
        const val DEFAULT_HOLD_SECONDS = 90_000L
    }
}

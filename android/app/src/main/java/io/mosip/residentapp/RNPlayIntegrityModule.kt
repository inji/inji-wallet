package io.mosip.residentapp

import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.IntegrityTokenRequest

class RNPlayIntegrityModule(reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    override fun getName(): String = "RNPlayIntegrityModule"

    @ReactMethod
    fun requestIntegrityToken(nonce: String, cloudProjectNumber: String?, promise: Promise) {
        val builder = IntegrityTokenRequest.builder().setNonce(nonce)
        val projectNumber = cloudProjectNumber?.trim()?.takeIf { it.isNotEmpty() }
            ?: reactApplicationContext.getString(R.string.play_integrity_cloud_project_number).trim()
        projectNumber.toLongOrNull()?.let { builder.setCloudProjectNumber(it) }

        IntegrityManagerFactory.create(reactApplicationContext)
            .requestIntegrityToken(builder.build())
            .addOnSuccessListener { response -> promise.resolve(response.token()) }
            .addOnFailureListener { error ->
                val code = (error as? IntegrityServiceException)?.errorCode?.toString() ?: "PLAY_INTEGRITY_ERROR"
                promise.reject(code, error.message, error)
            }
    }
}

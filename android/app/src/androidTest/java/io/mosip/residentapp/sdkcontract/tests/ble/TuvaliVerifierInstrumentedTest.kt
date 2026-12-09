package io.mosip.residentapp.sdkcontract.tests.ble

import android.bluetooth.BluetoothAdapter
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mosip.tuvali.common.events.DataReceivedEvent
import io.mosip.tuvali.common.events.Event
import io.mosip.tuvali.common.events.SecureChannelEstablishedEvent
import io.mosip.tuvali.verifier.Verifier
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class TuvaliVerifierInstrumentedTest {

  private val verifierEvents = LinkedBlockingQueue<Event>()
  private var verifier: Verifier? = null

  @After
  fun tearDown() {
    runCatching { verifier?.disconnect() }
  }

  @Test
  fun advertise_waitReceive_sendStatuses() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val adapter = BluetoothAdapter.getDefaultAdapter()
    assumeTrue("Bluetooth adapter not available", adapter != null)
    assumeTrue("Bluetooth must be enabled", adapter!!.isEnabled)

    verifier = Verifier(context)
    verifier!!.subscribe { event ->
      verifierEvents.offer(event)
      Unit
    }

    val uri = verifier!!.startAdvertisement("OVPMOSIP")
    assertNotNull("startAdvertisement returned null", uri)
    assertFalse("startAdvertisement returned blank URI", uri.isBlank())

    Log.i(TAG, "TUVALI_URI=$uri")
    Log.i(TAG, "Waiting for wallet to connect and send data")

    val connected = pollEvent(
      timeoutMs = CONNECT_TIMEOUT_MS,
      predicate = { it is SecureChannelEstablishedEvent },
    )
    requireNotNull(connected) { "Secure channel not established within timeout" }

    val dataEvent = pollEvent(
      timeoutMs = DATA_TIMEOUT_MS,
      predicate = { it is DataReceivedEvent },
    ) as DataReceivedEvent?
    requireNotNull(dataEvent) { "No DataReceivedEvent within timeout" }

    Log.i(TAG, "Received payload from wallet: ${dataEvent.data}")

    verifier!!.sendVerificationStatus(STATUS_ACCEPTED)
    Log.i(TAG, "Sent verification status: $STATUS_ACCEPTED")

    // Keep the connection open so the status reaches the wallet before tearDown disconnects.
    Thread.sleep(STATUS_DELIVERY_WAIT_MS)
  }

  private fun pollEvent(timeoutMs: Long, predicate: (Event) -> Boolean): Event? {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      val event = verifierEvents.poll(300, TimeUnit.MILLISECONDS) ?: continue
      Log.i(TAG, "Verifier event: ${event.javaClass.simpleName}")
      if (predicate(event)) return event
    }
    return null
  }

  companion object {
    private const val TAG = "TuvaliVerifierIT"
    private const val CONNECT_TIMEOUT_MS = 180_000L
    private const val DATA_TIMEOUT_MS = 120_000L
    private const val STATUS_ACCEPTED = 0
    private const val STATUS_DELIVERY_WAIT_MS = 10_000L
  }
}

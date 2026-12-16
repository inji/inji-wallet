package io.mosip.residentapp.sdkcontract.tests.ble

import android.bluetooth.BluetoothAdapter
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mosip.tuvali.common.events.DataReceivedEvent
import io.mosip.tuvali.common.events.Event
import io.mosip.tuvali.common.events.SecureChannelEstablishedEvent
import io.mosip.tuvali.verifier.Verifier
import io.mosip.residentapp.sdkcontract.utilities.BleEventPolling
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue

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

    val connected = BleEventPolling.pollEvent(
      events = verifierEvents,
      timeoutMs = CONNECT_TIMEOUT_MS,
      tag = TAG,
      predicate = { it is SecureChannelEstablishedEvent },
    )
    requireNotNull(connected) { "Secure channel not established within timeout" }

    val dataEvent = BleEventPolling.pollEvent(
      events = verifierEvents,
      timeoutMs = DATA_TIMEOUT_MS,
      tag = TAG,
      predicate = { it is DataReceivedEvent },
    ) as DataReceivedEvent?
    requireNotNull(dataEvent) { "No DataReceivedEvent within timeout" }

    Log.i(TAG, "Received payload from wallet: ${dataEvent.data}")

    verifier!!.sendVerificationStatus(STATUS_ACCEPTED)
    Log.i(TAG, "Sent verification status: $STATUS_ACCEPTED")

    Thread.sleep(STATUS_DELIVERY_WAIT_MS)
  }

  companion object {
    private const val TAG = "TuvaliVerifierIT"
    private const val CONNECT_TIMEOUT_MS = 180_000L
    private const val DATA_TIMEOUT_MS = 120_000L
    private const val STATUS_ACCEPTED = 0
    private const val STATUS_DELIVERY_WAIT_MS = 10_000L
  }
}

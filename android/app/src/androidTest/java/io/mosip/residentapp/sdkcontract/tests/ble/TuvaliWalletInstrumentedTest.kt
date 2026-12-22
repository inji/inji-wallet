package io.mosip.residentapp.sdkcontract.tests.ble

import android.bluetooth.BluetoothAdapter
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mosip.tuvali.common.events.DataSentEvent
import io.mosip.tuvali.common.events.Event
import io.mosip.tuvali.common.events.SecureChannelEstablishedEvent
import io.mosip.tuvali.common.events.VerificationStatusEvent
import io.mosip.tuvali.wallet.Wallet
import io.mosip.residentapp.sdkcontract.utilities.BleEventPolling
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue

@RunWith(AndroidJUnit4::class)
class TuvaliWalletInstrumentedTest {

  private val walletEvents = LinkedBlockingQueue<Event>()
  private var wallet: Wallet? = null

  @After
  fun tearDown() {
    runCatching { wallet?.disconnect() }
  }

  @Test
  fun connect_send_receiveStatuses() {
    val args = InstrumentationRegistry.getArguments()
    val openIdUri = args.getString("openIdUri").orEmpty()
    require(openIdUri.isNotBlank()) {
      "Missing instrumentation arg openIdUri"
    }

    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val adapter = BluetoothAdapter.getDefaultAdapter()
    assumeTrue("Bluetooth adapter not available", adapter != null)
    assumeTrue("Bluetooth must be enabled", adapter!!.isEnabled)

    wallet = Wallet(context)
    wallet!!.subscribe { event ->
      walletEvents.offer(event)
      Unit
    }

    wallet!!.startConnection(openIdUri)
    Log.i(TAG, "Connecting with URI: $openIdUri")

    val connected = BleEventPolling.pollEvent(
      events = walletEvents,
      timeoutMs = CONNECT_TIMEOUT_MS,
      tag = TAG,
      predicate = { it is SecureChannelEstablishedEvent },
    )
    requireNotNull(connected) { "Secure channel not established within timeout" }

    val payload = """{"id":"vc-1","type":"sample","name":"tuvali-e2e"}"""
    wallet!!.sendData(payload)
    Log.i(TAG, "Sent payload: $payload")

    val sent = BleEventPolling.pollEvent(
      events = walletEvents,
      timeoutMs = DATA_TIMEOUT_MS,
      tag = TAG,
      predicate = { it is DataSentEvent },
    )
    requireNotNull(sent) { "No DataSentEvent within timeout" }

    val statusEvent = BleEventPolling.pollEvent(
      events = walletEvents,
      timeoutMs = STATUS_TIMEOUT_MS,
      tag = TAG,
      predicate = { it is VerificationStatusEvent },
    ) as VerificationStatusEvent?
    val receivedStatus = statusEvent?.status?.value

    assertTrue(
      "Did not receive ACCEPTED status ($STATUS_ACCEPTED). Received: $receivedStatus",
      receivedStatus == STATUS_ACCEPTED,
    )
  }

  companion object {
    private const val TAG = "TuvaliWalletIT"
    private const val STATUS_ACCEPTED = 0
    private const val CONNECT_TIMEOUT_MS = 120_000L
    private const val DATA_TIMEOUT_MS = 120_000L
    private const val STATUS_TIMEOUT_MS = 120_000L
  }
}

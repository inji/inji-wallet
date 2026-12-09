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
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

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

    val connected = pollEvent(
      timeoutMs = CONNECT_TIMEOUT_MS,
      predicate = { it is SecureChannelEstablishedEvent },
    )
    requireNotNull(connected) { "Secure channel not established within timeout" }

    val payload = """{"id":"vc-1","type":"sample","name":"tuvali-e2e"}"""
    wallet!!.sendData(payload)
    Log.i(TAG, "Sent payload: $payload")

    val sent = pollEvent(
      timeoutMs = DATA_TIMEOUT_MS,
      predicate = { it is DataSentEvent },
    )
    requireNotNull(sent) { "No DataSentEvent within timeout" }

    var receivedStatus = STATUS_NOT_RECEIVED
    val deadline = System.currentTimeMillis() + STATUS_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline) {
      val e = walletEvents.poll(300, TimeUnit.MILLISECONDS) ?: continue
      Log.i(TAG, "Wallet event: ${e.javaClass.simpleName}")
      if (e is VerificationStatusEvent) {
        receivedStatus = e.status.value
        Log.i(TAG, "Received verification status: ${e.status.value}")
        break
      }
    }

    assertTrue(
      "Did not receive ACCEPTED status ($STATUS_ACCEPTED). Received: $receivedStatus",
      receivedStatus == STATUS_ACCEPTED,
    )
  }

  private fun pollEvent(timeoutMs: Long, predicate: (Event) -> Boolean): Event? {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      val event = walletEvents.poll(300, TimeUnit.MILLISECONDS) ?: continue
      Log.i(TAG, "Wallet event: ${event.javaClass.simpleName}")
      if (predicate(event)) return event
    }
    return null
  }

  companion object {
    private const val TAG = "TuvaliWalletIT"
    private const val STATUS_NOT_RECEIVED = -1
    private const val STATUS_ACCEPTED = 0
    private const val CONNECT_TIMEOUT_MS = 120_000L
    private const val DATA_TIMEOUT_MS = 120_000L
    private const val STATUS_TIMEOUT_MS = 120_000L
  }
}

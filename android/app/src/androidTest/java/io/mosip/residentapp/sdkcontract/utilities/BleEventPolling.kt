package io.mosip.residentapp.sdkcontract.utilities

import android.util.Log
import io.mosip.tuvali.common.events.Event
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

object BleEventPolling {

    fun pollEvent(
        events: LinkedBlockingQueue<Event>,
        timeoutMs: Long,
        tag: String,
        predicate: (Event) -> Boolean,
    ): Event? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val event = events.poll(POLL_INTERVAL_MS, TimeUnit.MILLISECONDS) ?: continue
            Log.i(tag, "Event: ${event.javaClass.simpleName}")
            if (predicate(event)) return event
        }
        return null
    }

    private const val POLL_INTERVAL_MS = 300L
}

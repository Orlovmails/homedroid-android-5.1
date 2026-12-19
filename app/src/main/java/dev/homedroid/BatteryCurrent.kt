package dev.homedroid

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Reads the battery current ([BatteryCurrentCore]). Takes about a second: not for the main thread. */
object BatteryCurrent {
    private const val SAMPLES = 5
    private const val EVERY_MS = 200L
    private const val ROOT_TIMEOUT_MS = 3_000L

    private class Sample(val at: Long, val charger: Boolean, val reading: BatteryCurrentCore.Reading?)

    @Volatile private var last: Sample? = null
    private val reading = AtomicBoolean()

    /**
     * The last reading, at once, for the polled status; asks for a newer one in the background. Null before the first
     * one, once it is old (nobody polled), after the [charger] was plugged or unplugged, or where the phone doesn't tell.
     */
    fun recent(ctx: Context, charger: Boolean): BatteryCurrentCore.Reading? {
        val app = ctx.applicationContext
        val now = SystemClock.elapsedRealtime()
        val sample = last?.takeIf { it.charger == charger }
        if (BatteryCurrentCore.due(sample?.at, now) && reading.compareAndSet(false, true)) {
            val worker = Thread({
                try {
                    val r = runCatching { read(app) }.getOrNull()
                    last = Sample(SystemClock.elapsedRealtime(), charger, r)
                } finally { reading.set(false) }
            }, "battery-current")
            worker.isDaemon = true
            runCatching { worker.start() }.onFailure { reading.set(false) }
        }
        return sample?.takeIf { BatteryCurrentCore.usable(it.at, now) }?.reading
    }

    fun read(ctx: Context): BatteryCurrentCore.Reading? {
        val gauge = File(BatteryCurrentCore.MTK_GAUGE)
        val ma = BatteryCurrentCore.average((1..SAMPLES).mapNotNull {
            if (it > 1) Thread.sleep(EVERY_MS)
            runCatching { BatteryCurrentCore.mtkMa(gauge.readText()) }.getOrNull() ?: return android(ctx)
        }) ?: return null
        // Only where root features are already on and granted; this never asks for root.
        val root = Root.get(ctx)
        val log = if (root.ready) root.run(BatteryCurrentCore.MTK_DIRECTION_SCRIPT, ROOT_TIMEOUT_MS).output else ""
        return BatteryCurrentCore.Reading(ma, BatteryCurrentCore.mtkCharging(log))
    }

    private fun android(ctx: Context): BatteryCurrentCore.Reading? =
        BatteryCurrentCore.fromAndroid(ctx.systemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW))
}

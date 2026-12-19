package dev.homedroid

import android.content.Context
import android.os.BatteryManager
import java.io.File

/** Reads the battery current ([BatteryCurrentCore]). Takes about a second: not for the main thread. */
object BatteryCurrent {
    private const val SAMPLES = 5
    private const val EVERY_MS = 200L
    private const val ROOT_TIMEOUT_MS = 3_000L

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

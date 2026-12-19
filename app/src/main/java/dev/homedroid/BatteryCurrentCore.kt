package dev.homedroid

import kotlin.math.abs

/** How fast the battery charges, for the clock widget and the dashboard; kept free of Android so it can be tested. */
object BatteryCurrentCore {
    /** MediaTek's fuel gauge: the battery current in 0.1 mA, always positive. World readable. */
    const val MTK_GAUGE = "/sys/devices/platform/battery/FG_Battery_CurrentConsumption"
    /** The gauge's direction is only in the kernel log ("[FGADC] 1,…" charging, "[FGADC] 0,…" not), which takes root. */
    const val MTK_DIRECTION_SCRIPT = "dmesg | grep -a FGADC"
    private val DIRECTION = Regex("""\[FGADC] ([01]),""")
    private const val MAX_MA = 10_000
    private const val FRESH_MS = 8_000L
    private const val USABLE_MS = 30_000L

    /** Whether a reading from [at] (null: none) should be followed by a newer one. */
    fun due(at: Long?, now: Long): Boolean = at == null || now - at >= FRESH_MS

    /** Whether a reading from [at] may still be shown as the current one. */
    fun usable(at: Long, now: Long): Boolean = now - at in 0..USABLE_MS

    /** [ma] is the size; [charging] tells into the battery from out of it, null when the phone doesn't say. */
    data class Reading(val ma: Int, val charging: Boolean?)

    fun mtkMa(text: String): Int? = text.trim().toLongOrNull()?.takeIf { it in 0..MAX_MA * 10L }?.let { (it / 10).toInt() }

    /** The newest direction in the kernel log's lines, or null without one. */
    fun mtkCharging(log: String): Boolean? = DIRECTION.findAll(log).lastOrNull()?.let { it.groupValues[1] == "1" }

    /** Single readings jump with the phone's own load. */
    fun average(samples: List<Int>): Int? = if (samples.isEmpty()) null else samples.sum() / samples.size

    /**
     * BatteryManager's CURRENT_NOW: microamperes, positive into the battery. Zero and the smallest
     * values mean "not supported", or a phone that answers in milliamperes against the documentation.
     */
    fun fromAndroid(microamps: Int): Reading? =
        if (microamps == Int.MIN_VALUE || abs(microamps) < 10_000 || abs(microamps) > MAX_MA * 1000) null
        else Reading(abs(microamps) / 1000, microamps > 0)

    /** "+630", "−90", or "630" when the direction isn't known. */
    fun signed(r: Reading): String = when (r.charging) { true -> "+"; false -> "−"; null -> "" } + r.ma
}

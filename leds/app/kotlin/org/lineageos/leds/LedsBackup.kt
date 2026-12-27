/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.leds

/**
 * Isi cadangan LED: "enabled=1;effect=3;frequency=2;custom=0;reboot=1;status=1;colors=RRGGBB,...".
 * Bagian yang tidak ada atau rusak = null dan tidak diubah saat dipulihkan.
 */
data class LedsBackup(
    val enabled: Boolean?,
    val effect: Int?,
    val frequency: Int?,
    val useCustomColors: Boolean?,
    val restoreOnReboot: Boolean?,
    val statusLight: Boolean?,
    val colors: List<Int>,
) {
    fun encode(): String {
        val out = mutableListOf<String>()
        fun flag(k: String, v: Boolean?) { if (v != null) out += "$k=${if (v) 1 else 0}" }
        flag("enabled", enabled)
        if (effect != null) out += "effect=$effect"
        if (frequency != null) out += "frequency=$frequency"
        flag("custom", useCustomColors)
        flag("reboot", restoreOnReboot)
        flag("status", statusLight)
        if (colors.isNotEmpty()) {
            out += "colors=" + colors.joinToString(",") { (it and 0xFFFFFF).toString(16).padStart(6, '0') }
        }
        return out.joinToString(";")
    }

    companion object {
        fun decode(raw: String): LedsBackup? {
            val map = raw.trim().split(';').mapNotNull { p ->
                val eq = p.indexOf('=')
                if (eq <= 0) null else p.substring(0, eq) to p.substring(eq + 1)
            }.toMap()
            if (map.isEmpty()) return null
            fun flag(k: String) = when (map[k]) { "1" -> true; "0" -> false; else -> null }
            fun num(k: String) = map[k]?.toIntOrNull()?.takeIf { it >= 0 }
            val colors = map["colors"]?.split(',')?.map { it.toIntOrNull(16)?.takeIf { c -> c in 0..0xFFFFFF } }
            return LedsBackup(
                flag("enabled"), num("effect"), num("frequency"), flag("custom"), flag("reboot"), flag("status"),
                // Satu warna rusak = daftar warnanya dilewati, supaya urutannya tidak bergeser.
                if (colors == null || colors.any { it == null }) emptyList() else colors.filterNotNull(),
            )
        }
    }
}

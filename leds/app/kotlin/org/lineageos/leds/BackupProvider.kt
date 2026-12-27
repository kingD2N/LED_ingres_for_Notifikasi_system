/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.leds

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.lineageos.leds.proto.settings

/**
 * Pintu cadangan untuk Ingres Parts (Alat > Cadangkan/Pulihkan setelan): hanya call() "export" dan
 * "import". Dijaga izin STATUS_BAR_SERVICE (signature), jadi hanya aplikasi sistem yang bisa memakai.
 */
class BackupProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context?.applicationContext ?: return null
        ctx.enforceCallingOrSelfPermission(PERMISSION, "cadangan LED")
        return try {
            when (method) {
                "export" -> Bundle().apply { putString(KEY_DATA, export(ctx).encode()) }
                "import" -> {
                    val b = extras?.getString(KEY_DATA)?.let { LedsBackup.decode(it) } ?: return null
                    import(ctx, b)
                    Bundle().apply { putString(KEY_DATA, b.encode()) }
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.e(TAG, "$method gagal", e)
            null
        }
    }

    /** Keadaan LED sekarang dari service, ditambah pilihan yang disimpan aplikasi. */
    private fun export(ctx: Context): LedsBackup {
        val leds = org.lineageos.leds.Application.INSTANCE.ledsService
        val data = runBlocking { ctx.settings.data.first() }
        return LedsBackup(
            leds.isEnabled, leds.currentEffect, leds.frequency, data.useCustomColors, data.restoreOnReboot,
            leds.isStatusLightEnabled, leds.allColors.toList(),
        )
    }

    /** Simpan lalu terapkan ke service, sama seperti BootCompletedReceiver. */
    private fun import(ctx: Context, b: LedsBackup) {
        val leds = org.lineageos.leds.Application.INSTANCE.ledsService
        val effect = b.effect?.takeIf { it in leds.availableEffects.indices }
        val colors = b.colors.take(leds.allColors.size)
        val data = runBlocking {
            ctx.settings.updateData { old ->
                old.toBuilder().apply {
                    b.enabled?.let { setEnabled(it) }
                    effect?.let { setEffect(it) }
                    b.frequency?.let { setFrequency(it) }
                    b.useCustomColors?.let { setUseCustomColors(it) }
                    b.restoreOnReboot?.let { setRestoreOnReboot(it) }
                    colors.forEachIndexed { i, c -> putColors(i, c) }
                }.build()
            }
        }
        b.statusLight?.let { leds.isStatusLightEnabled = it }
        b.enabled?.let { leds.isEnabled = it }
        effect?.let { leds.currentEffect = it }
        b.frequency?.let { leds.frequency = it }
        colors.forEachIndexed { i, c -> leds.setColor(i, c) }
        leds.flushConfig(data.useCustomColors)
    }

    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, s: String?, a: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?): Int = 0

    private companion object {
        const val TAG = "LedsBackup"
        const val PERMISSION = "android.permission.STATUS_BAR_SERVICE"
        const val KEY_DATA = "data"
    }
}

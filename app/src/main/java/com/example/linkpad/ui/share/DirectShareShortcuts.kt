package com.example.linkpad.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.linkpad.R

object DirectShareShortcuts {

    private const val TAG = "LinkPadStartup"
    const val SHORTCUT_SAVE_MAIN = "shortcut_save_main"
    const val SHORTCUT_SAVE_VAULT = "shortcut_save_vault"

    private const val CATEGORY_SAVE_MAIN = "com.example.linkpad.category.SAVE_MAIN"
    private const val CATEGORY_SAVE_VAULT = "com.example.linkpad.category.SAVE_VAULT"

    fun publish(context: Context) {
        try {
            val mainIntent = Intent(context, ShareReceiverActivity::class.java).apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(ShareReceiverActivity.EXTRA_HIDE_IN_VAULT, false)
            }

            val vaultIntent = Intent(context, ShareReceiverActivity::class.java).apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(ShareReceiverActivity.EXTRA_HIDE_IN_VAULT, true)
            }

            val mainIcon = drawableToIconCompat(context, R.drawable.ic_linkpad_brand, 128)
                ?: IconCompat.createWithResource(context, R.drawable.ic_tile_linkpad)
            val vaultIcon = drawableToIconCompat(context, R.drawable.ic_lock_notif, 128)
                ?: IconCompat.createWithResource(context, R.drawable.ic_lock_notif)

            val mainShortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_SAVE_MAIN)
                .setShortLabel(context.getString(R.string.shortcut_save_main))
                .setLongLabel(context.getString(R.string.shortcut_save_main))
                .setIcon(mainIcon)
                .setCategories(setOf(CATEGORY_SAVE_MAIN))
                .setLongLived(true)
                .setRank(0)
                .setIntent(mainIntent)
                .build()

            val vaultShortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_SAVE_VAULT)
                .setShortLabel(context.getString(R.string.shortcut_save_vault))
                .setLongLabel(context.getString(R.string.shortcut_save_vault))
                .setIcon(vaultIcon)
                .setCategories(setOf(CATEGORY_SAVE_VAULT))
                .setLongLived(true)
                .setRank(1)
                .setIntent(vaultIntent)
                .build()

            ShortcutManagerCompat.pushDynamicShortcut(context, mainShortcut)
            ShortcutManagerCompat.pushDynamicShortcut(context, vaultShortcut)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to publish Direct Share shortcuts", t)
        }
    }

    private fun drawableToIconCompat(context: Context, resId: Int, sizePx: Int): IconCompat? {
        return try {
            val drawable = ContextCompat.getDrawable(context, resId) ?: return null
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            IconCompat.createWithAdaptiveBitmap(bitmap)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed converting drawable $resId to bitmap icon", t)
            null
        }
    }
}

package com.example.linkpad.ui.share

import android.content.Context
import android.content.Intent
import android.util.Log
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

            val mainIcon = IconCompat.createWithResource(context, R.drawable.ic_shortcut_save)
            val vaultIcon = IconCompat.createWithResource(context, R.drawable.ic_shortcut_vault)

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
}

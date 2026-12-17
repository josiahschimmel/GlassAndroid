package com.nuvio.tv.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.nuvio.tv.R

/**
 * Opens [url] in whatever app handles it. Many Fire TV and Android TV devices ship without a
 * browser, where a bare startActivity throws ActivityNotFoundException and crashes the app.
 * Returns false (after a short toast) instead.
 */
fun Context.openExternalUrl(url: String): Boolean {
    val opened = runCatching {
        startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
    if (!opened) {
        Toast.makeText(this, R.string.error_open_browser_failed, Toast.LENGTH_SHORT).show()
    }
    return opened
}

package com.huddlz.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

fun Context.openPage(url: String) = open(Intent(Intent.ACTION_VIEW, url.toUri()), "No browser found.")

fun Context.share(title: String, url: String) {
    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TITLE, title).putExtra(Intent.EXTRA_TEXT, url)
    startActivity(Intent.createChooser(share, null))
}

fun Context.open(intent: Intent, otherwise: String) = try {
    startActivity(intent)
} catch (_: ActivityNotFoundException) {
    toast(otherwise)
}

fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

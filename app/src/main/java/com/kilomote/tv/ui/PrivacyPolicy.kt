package com.kilomote.tv.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

internal fun Activity.openPrivacyPolicy() {
    val url = "https://kartikeyakotkar.github.io/KiloMote/privacy.html"
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Install a web browser to open the privacy policy.", Toast.LENGTH_LONG).show()
    }
}

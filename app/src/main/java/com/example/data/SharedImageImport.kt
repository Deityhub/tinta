package com.example.data

import android.content.Intent
import android.net.Uri
import android.os.Build

object SharedImageIntentParser {
    fun extractUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
            return emptyList()
        }

        val uris = buildList {
            when (action) {
                Intent.ACTION_SEND -> {
                    streamUri(intent)?.let(::add)
                }
                Intent.ACTION_SEND_MULTIPLE -> {
                    streamUris(intent)?.let(::addAll)
                }
            }

            if (isEmpty()) {
                val clipData = intent.clipData
                if (clipData != null) {
                    for (index in 0 until clipData.itemCount) {
                        clipData.getItemAt(index)?.uri?.let(::add)
                    }
                }
            }
        }
        return uris.distinct()
    }

    private fun streamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    private fun streamUris(intent: Intent): List<Uri>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
        }
}

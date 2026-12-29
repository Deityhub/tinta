package com.example.data

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SharedImageIntentParserTest {
    private val first = Uri.parse("content://com.example.provider/image/1")
    private val second = Uri.parse("content://com.example.provider/image/2")

    @Test
    fun `single share extracts the stream uri`() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, first)
        }

        assertEquals(listOf(first), SharedImageIntentParser.extractUris(intent))
    }

    @Test
    fun `multiple share extracts all stream uris and preserves order`() {
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(first, second, first))
        }

        assertEquals(listOf(first, second), SharedImageIntentParser.extractUris(intent))
    }

    @Test
    fun `share falls back to clip data when stream extra is missing`() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            clipData = ClipData.newRawUri("Shared image", second)
        }

        assertEquals(listOf(second), SharedImageIntentParser.extractUris(intent))
    }

    @Test
    fun `non share intent is ignored`() {
        val intent = Intent(Intent.ACTION_MAIN)

        assertTrue(SharedImageIntentParser.extractUris(intent).isEmpty())
        assertTrue(SharedImageIntentParser.extractUris(null).isEmpty())
    }
}

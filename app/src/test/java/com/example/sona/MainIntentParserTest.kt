package com.example.sona

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainIntentParserTest {
    @Test
    fun parsesSharedHttpsUrlFromSendIntentText() {
        val parsed = MainIntentParser.parse(
            action = Intent.ACTION_SEND,
            sharedText = "Listen to this (https://youtu.be/RAov563V8vI).",
        )

        assertEquals("https://youtu.be/RAov563V8vI", parsed.sharedUrl)
        assertNull(parsed.openedAudioUriString)
    }

    @Test
    fun parsesSharedHttpUrlWithQueryAndTrimmedTrailingPunctuation() {
        val result = MainIntentParser.parseSharedUrl(
            action = Intent.ACTION_SEND,
            sharedText = "Track: http://example.com/listen?id=42&tag=new],",
        )

        assertEquals("http://example.com/listen?id=42&tag=new", result)
    }

    @Test
    fun ignoresSharedTextWithoutHttpOrHttpsUrl() {
        assertNull(
            MainIntentParser.parseSharedUrl(
                action = Intent.ACTION_SEND,
                sharedText = "ftp://example.com/song.mp3 or plain text",
            ),
        )
    }

    @Test
    fun ignoresSharedUrlWhenActionIsNotSend() {
        assertNull(
            MainIntentParser.parseSharedUrl(
                action = Intent.ACTION_VIEW,
                sharedText = "https://example.com/song",
            ),
        )
    }

    @Test
    fun parsesContentAudioUriFromViewIntent() {
        val parsed = MainIntentParser.parse(
            action = Intent.ACTION_VIEW,
            dataUriString = "content://media/external/audio/media/123",
            mimeType = "audio/mpeg",
        )

        assertEquals("content://media/external/audio/media/123", parsed.openedAudioUriString)
        assertNull(parsed.sharedUrl)
    }

    @Test
    fun parsesFileAudioUriWhenMimeTypeIsNullOrUppercase() {
        assertEquals(
            "file:///storage/emulated/0/Music/song%20one.flac",
            MainIntentParser.parseOpenedAudioUriString(
                action = Intent.ACTION_VIEW,
                dataUriString = "file:///storage/emulated/0/Music/song%20one.flac",
                mimeType = null,
            ),
        )
        assertEquals(
            "CONTENT://com.example.files/track.ogg",
            MainIntentParser.parseOpenedAudioUriString(
                action = Intent.ACTION_VIEW,
                dataUriString = "CONTENT://com.example.files/track.ogg",
                mimeType = "APPLICATION/OGG; codecs=opus",
            ),
        )
    }

    @Test
    fun rejectsViewIntentWithUnsupportedSchemeOrMimeTypeOrEmptyUri() {
        assertNull(
            MainIntentParser.parseOpenedAudioUriString(
                action = Intent.ACTION_VIEW,
                dataUriString = "https://example.com/song.mp3",
                mimeType = "audio/mpeg",
            ),
        )
        assertNull(
            MainIntentParser.parseOpenedAudioUriString(
                action = Intent.ACTION_VIEW,
                dataUriString = "content://media/external/file/123",
                mimeType = "text/plain",
            ),
        )
        assertNull(
            MainIntentParser.parseOpenedAudioUriString(
                action = Intent.ACTION_VIEW,
                dataUriString = "file:///",
                mimeType = "audio/mpeg",
            ),
        )
        assertNull(
            MainIntentParser.parseOpenedAudioUriString(
                action = Intent.ACTION_SEND,
                dataUriString = "content://media/external/audio/media/123",
                mimeType = "audio/mpeg",
            ),
        )
    }
}

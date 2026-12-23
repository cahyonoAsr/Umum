package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.BuildConfig
import java.util.Locale

data class SpokenTextSegment(
    val blockId: String,
    val text: String
)

/**
 * 100% Offline on-device Indonesian Text-to-Speech (TTS) reader.
 * Reads SOP text blocks or AI-extracted photo text aloud without requiring internet access.
 */
class OfflineTextSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    var isReady by mutableStateOf(false)
        private set

    var isSpeaking by mutableStateOf(false)
        private set

    var activeBlockId by mutableStateOf<String?>(null)
        private set

    var statusError by mutableStateOf<String?>(null)
        private set

    var speechRate by mutableFloatStateOf(1.0f)
        private set

    private var tts: TextToSpeech? = null
    private var isInitializing = false
    private var isReleased = false
    private var pendingSegments: List<SpokenTextSegment>? = null
    private var queuedLastUtteranceId: String? = null
    private var utteranceCounter = 0L

    private fun ensureTtsInitialized() {
        if (isReleased || tts != null || isInitializing) return
        isInitializing = true
        tts = TextToSpeech(appContext) { status ->
            mainHandler.post {
                isInitializing = false
                if (isReleased) {
                    runCatching { tts?.shutdown() }
                    tts = null
                    return@post
                }
                if (status == TextToSpeech.SUCCESS) {
                    configureIndonesianOfflineVoice()
                    isReady = true
                    statusError = null
                    pendingSegments?.let { queued ->
                        pendingSegments = null
                        speakSegmentsInternal(queued)
                    }
                } else {
                    isReady = false
                    isSpeaking = false
                    activeBlockId = null
                    pendingSegments = null
                    statusError = "Mesin pembaca suara (TTS) offline belum aktif di perangkat ini."
                    if (BuildConfig.DEBUG) {
                        Log.e(TAG, "TextToSpeech init failed with status=$status")
                    }
                }
            }
        }
    }

    private fun configureIndonesianOfflineVoice() {
        val engine = tts ?: return
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        engine.setAudioAttributes(audioAttributes)

        // Try Indonesian locale ("id-ID"), then legacy ("in-ID"), then device default
        val indonesianLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
        val legacyLocale = Locale.Builder().setLanguage("in").setRegion("ID").build()
        val langResult = engine.setLanguage(indonesianLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            val legacyRes = engine.setLanguage(legacyLocale)
            if (legacyRes == TextToSpeech.LANG_MISSING_DATA || legacyRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.getDefault())
            }
        }

        // Prefer an offline (non-network) Indonesian voice when available on the device
        runCatching {
            val offlineIndonesianVoice = engine.voices
                ?.filter { voice ->
                    !voice.isNetworkConnectionRequired &&
                        (voice.locale.language.equals("id", ignoreCase = true) ||
                            voice.locale.language.equals("in", ignoreCase = true))
                }
                ?.minByOrNull { it.latency }
            if (offlineIndonesianVoice != null) {
                engine.voice = offlineIndonesianVoice
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Selected offline Indonesian TTS voice: ${offlineIndonesianVoice.name}")
                }
            }
        }

        engine.setSpeechRate(speechRate)
        engine.setPitch(1.0f)

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val blockId = utteranceId?.substringBefore(UTTERANCE_SEP)
                mainHandler.post {
                    isSpeaking = true
                    activeBlockId = blockId
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId == queuedLastUtteranceId) {
                        isSpeaking = false
                        activeBlockId = null
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    isSpeaking = false
                    activeBlockId = null
                    statusError = "Gagal memutar suara pembaca teks offline."
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    isSpeaking = false
                    activeBlockId = null
                    statusError = "Gagal memutar suara pembaca teks (kode $errorCode)."
                }
            }
        })
    }

    fun cycleSpeechRate() {
        val next = when {
            speechRate < 0.95f -> 1.0f
            speechRate < 1.15f -> 1.25f
            else -> 0.85f
        }
        speechRate = next
        tts?.setSpeechRate(next)
    }

    fun speakSingle(blockId: String, text: String) {
        val cleaned = sanitizeForIndonesianSpeech(text)
        if (cleaned.isBlank()) {
            statusError = "Tidak ada teks yang dapat dibacakan."
            return
        }
        speakSegments(listOf(SpokenTextSegment(blockId = blockId, text = cleaned)))
    }

    fun speakSegments(segments: List<SpokenTextSegment>) {
        val valid = segments
            .map { it.copy(text = sanitizeForIndonesianSpeech(it.text)) }
            .filter { it.text.isNotBlank() }

        if (valid.isEmpty()) {
            statusError = "Belum ada teks pada halaman ini untuk dibacakan."
            return
        }

        statusError = null
        if (!isReady) {
            pendingSegments = valid
            isSpeaking = true
            activeBlockId = valid.first().blockId
            ensureTtsInitialized()
            return
        }
        speakSegmentsInternal(valid)
    }

    private fun speakSegmentsInternal(segments: List<SpokenTextSegment>) {
        val engine = tts ?: return
        engine.stop()
        engine.setSpeechRate(speechRate)

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        var isFirst = true
        var lastId: String? = null

        for (segment in segments) {
            val chunks = splitIntoSpeechChunks(segment.text, maxChunkLength = 340)
            for (chunk in chunks) {
                utteranceCounter += 1
                val utteranceId = "${segment.blockId}${UTTERANCE_SEP}$utteranceCounter"
                val queueMode = if (isFirst) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                engine.speak(chunk, queueMode, params, utteranceId)
                isFirst = false
                lastId = utteranceId
            }
        }

        queuedLastUtteranceId = lastId
        if (lastId != null) {
            isSpeaking = true
            activeBlockId = segments.first().blockId
        }
    }

    fun stop() {
        pendingSegments = null
        queuedLastUtteranceId = null
        runCatching { tts?.stop() }
        isSpeaking = false
        activeBlockId = null
    }

    fun clearError() {
        statusError = null
    }

    fun release() {
        isReleased = true
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
        isInitializing = false
    }

    private fun sanitizeForIndonesianSpeech(raw: String): String {
        return raw
            .lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.equals("ASLI", ignoreCase = true) &&
                    !line.equals("COPY", ignoreCase = true) &&
                    !line.equals("SALINAN", ignoreCase = true)
            }
            .joinToString(". ")
            .replace("•", "")
            .replace("▸", "")
            .replace(Regex("\\bNo\\.\\s*", RegexOption.IGNORE_CASE), "Nomor ")
            .replace(Regex("\\bJl\\.\\s*", RegexOption.IGNORE_CASE), "Jalan ")
            .replace(Regex("\\bRSMPP\\b", RegexOption.IGNORE_CASE), "RS Mitra Plumbon Patrol")
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("\\.\\s*\\."), ".")
            .trim()
    }

    private fun splitIntoSpeechChunks(text: String, maxChunkLength: Int): List<String> {
        if (text.length <= maxChunkLength) return listOf(text)
        val result = mutableListOf<String>()
        val sentences = text.split(Regex("(?<=[.!?;])\\s+"))
        val current = StringBuilder()

        for (sentence in sentences) {
            val trimmed = sentence.trim()
            if (trimmed.isEmpty()) continue
            if (current.length + trimmed.length + 1 <= maxChunkLength) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(trimmed)
            } else {
                if (current.isNotEmpty()) {
                    result.add(current.toString())
                    current.clear()
                }
                if (trimmed.length <= maxChunkLength) {
                    current.append(trimmed)
                } else {
                    // Hard-wrap very long sentences cleanly at word boundaries
                    var remaining = trimmed
                    while (remaining.length > maxChunkLength) {
                        val splitAt = remaining.lastIndexOf(' ', maxChunkLength)
                            .takeIf { it > 0 } ?: maxChunkLength
                        result.add(remaining.substring(0, splitAt).trim())
                        remaining = remaining.substring(splitAt).trim()
                    }
                    if (remaining.isNotEmpty()) current.append(remaining)
                }
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private companion object {
        const val TAG = "OfflineTextSpeaker"
        const val UTTERANCE_SEP = "__utt__"
    }
}

@Composable
fun rememberOfflineTextSpeaker(): OfflineTextSpeaker {
    val context = LocalContext.current
    val speaker = remember(context) { OfflineTextSpeaker(context) }
    DisposableEffect(speaker) {
        onDispose { speaker.release() }
    }
    return speaker
}

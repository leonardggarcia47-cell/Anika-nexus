package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.domain.SunoCatalog
import com.example.domain.SunoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class PlaybackSourceMode(val label: String) {
    IDLE("IDLE"),
    LOCAL_AUDIO_FILE("MASTER FILE"),
    STREAM_URL("LIVE STREAM"),
    LIVE_SYNTH_432_HZ("LIVE AUDIO · 432/528 HZ")
}

data class LivePlaybackState(
    val trackId: String? = null,
    val trackTitle: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val sourceMode: PlaybackSourceMode = PlaybackSourceMode.IDLE,
    val waveformLevel: Float = 0f,
    val statusNote: String? = null,
    val errorMessage: String? = null
)

data class TrackAudioSynthProfile(
    val rootFreqHz: Double,
    val fifthFreqHz: Double,
    val harmonicFreqHz: Double,
    val pulseHz: Double
)

object LiveAudioDspUtils {
    const val SAMPLE_RATE_HZ = 44_100

    fun parseDurationSeconds(duration: String): Int {
        val parts = duration.trim().split(":")
        return when (parts.size) {
            2 -> {
                val mins = parts[0].toIntOrNull() ?: 0
                val secs = parts[1].toIntOrNull() ?: 0
                (mins * 60 + secs).coerceAtLeast(15)
            }
            3 -> {
                val hrs = parts[0].toIntOrNull() ?: 0
                val mins = parts[1].toIntOrNull() ?: 0
                val secs = parts[2].toIntOrNull() ?: 0
                (hrs * 3600 + mins * 60 + secs).coerceAtLeast(15)
            }
            else -> 180
        }
    }

    fun formatSecondsClock(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    fun buildTrackProfile(track: SunoTrack): TrackAudioSynthProfile {
        val hash = abs((track.id + "|" + track.title).hashCode())
        val uses528 = track.stylePrompt.contains("528", ignoreCase = true)
        val scaleOffsetSemitones = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 10.0)[hash % 6]
        val baseRef = if (uses528) 264.0 else 216.0 // 528Hz octave / 432Hz octave sub-root
        val root = baseRef * Math.pow(2.0, scaleOffsetSemitones / 12.0) / 2.0 // warm sub-bass root ~108-190 Hz
        val fifth = root * 1.4983
        val harmonic = if (uses528) 528.0 else 432.0
        val bpm = when {
            track.stylePrompt.contains("152", ignoreCase = true) -> 152.0
            track.stylePrompt.contains("85", ignoreCase = true) -> 90.0
            track.stylePrompt.contains("trap", ignoreCase = true) -> 136.0
            else -> 94.0 + (hash % 24)
        }
        return TrackAudioSynthProfile(
            rootFreqHz = root,
            fifthFreqHz = fifth,
            harmonicFreqHz = harmonic,
            pulseHz = bpm / 60.0
        )
    }

    fun renderPcmBlock(
        profile: TrackAudioSynthProfile,
        sampleCount: Int,
        startSampleIndex: Long
    ): ShortArray {
        val out = ShortArray(sampleCount)
        val sr = SAMPLE_RATE_HZ.toDouble()
        for (i in 0 until sampleCount) {
            val t = (startSampleIndex + i) / sr
            val beatPhase = (t * profile.pulseHz) % 1.0
            val kickEnv = Math.exp(-beatPhase * 6.5)
            val subBass = sin(2.0 * PI * profile.rootFreqHz * t) * (0.42 + 0.35 * kickEnv)
            val fifthPad = sin(2.0 * PI * profile.fifthFreqHz * t) * 0.22
            val shimmer = sin(2.0 * PI * profile.harmonicFreqHz * t) * (0.14 * (0.5 + 0.5 * sin(2.0 * PI * (profile.pulseHz / 2.0) * t)))
            val sample = ((subBass + fifthPad + shimmer) * 0.55).coerceIn(-0.95, 0.95)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}

/**
 * In-app Live Song Playback Engine supporting real local audio files/HTTPS streams via [MediaPlayer]
 * and real-time audible 432 Hz / 528 Hz Studio Master synthesis via [AudioTrack] for catalog songs
 * that do not yet have an attached external audio file URI. Also maintains reactive live play counts.
 */
class LiveSongPlaybackEngine(
    private val context: Context,
    initialTracks: List<SunoTrack> = SunoCatalog.tracks
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _playbackState = MutableStateFlow(LivePlaybackState())
    val playbackState: StateFlow<LivePlaybackState> = _playbackState.asStateFlow()

    private val _livePlayCounts = MutableStateFlow(
        initialTracks.associate { it.id to it.plays }
    )
    val livePlayCounts: StateFlow<Map<String, Int>> = _livePlayCounts.asStateFlow()

    private val _attachedAudioUris = MutableStateFlow<Map<String, String>>(emptyMap())
    val attachedAudioUris: StateFlow<Map<String, String>> = _attachedAudioUris.asStateFlow()

    private var playbackJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null

    fun attachAudioSource(trackId: String, uriOrFilePath: String) {
        val clean = uriOrFilePath.trim()
        if (trackId.isBlank() || clean.isEmpty()) return
        _attachedAudioUris.update { it + (trackId to clean) }
    }

    fun playOrToggleTrack(
        track: SunoTrack,
        overrideSource: String? = null,
        headlessSimulation: Boolean = false
    ) {
        val current = _playbackState.value
        if (current.trackId == track.id && current.isPlaying) {
            pause()
            return
        }
        if (current.trackId == track.id && current.isPaused) {
            resume(headlessSimulation)
            return
        }
        startNewTrack(track, overrideSource, headlessSimulation)
    }

    private fun startNewTrack(
        track: SunoTrack,
        overrideSource: String?,
        headlessSimulation: Boolean
    ) {
        stopInternal(resetTrackInfo = false)

        val totalSecs = LiveAudioDspUtils.parseDurationSeconds(track.duration)
        val attached = overrideSource?.trim()?.takeIf { it.isNotEmpty() }
            ?: _attachedAudioUris.value[track.id]

        // Increment live play counter immediately upon real in-app playback start
        _livePlayCounts.update { counts ->
            val currentCount = counts[track.id] ?: track.plays
            counts + (track.id to (currentCount + 1))
        }

        if (!headlessSimulation && !attached.isNullOrBlank()) {
            val startedMedia = startMediaPlayer(track, attached, totalSecs)
            if (startedMedia) return
        }

        val mode = if (attached.isNullOrBlank()) {
            PlaybackSourceMode.LIVE_SYNTH_432_HZ
        } else if (attached.startsWith("https://", ignoreCase = true) || attached.startsWith("http://", ignoreCase = true)) {
            PlaybackSourceMode.STREAM_URL
        } else {
            PlaybackSourceMode.LOCAL_AUDIO_FILE
        }

        _playbackState.value = LivePlaybackState(
            trackId = track.id,
            trackTitle = track.title,
            artist = track.artist,
            isPlaying = true,
            isPaused = false,
            elapsedSeconds = 0,
            totalSeconds = totalSecs,
            sourceMode = mode,
            waveformLevel = 0.65f,
            statusNote = "Live audio active (${mode.label}) · ${track.artist}",
            errorMessage = null
        )

        if (headlessSimulation) {
            return
        }

        startSynthStreamLoop(track, totalSecs)
    }

    private fun startMediaPlayer(track: SunoTrack, source: String, fallbackTotalSecs: Int): Boolean {
        return runCatching {
            val isRemote = source.startsWith("https://", ignoreCase = true) ||
                source.startsWith("http://", ignoreCase = true) ||
                source.startsWith("content://", ignoreCase = true)
            if (!isRemote && !File(source).exists()) {
                return false
            }
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (source.startsWith("content://", ignoreCase = true)) {
                    setDataSource(context, android.net.Uri.parse(source))
                } else {
                    setDataSource(source)
                }
                setOnPreparedListener { player ->
                    player.start()
                    val durSecs = (player.duration / 1000).takeIf { it > 0 } ?: fallbackTotalSecs
                    _playbackState.value = LivePlaybackState(
                        trackId = track.id,
                        trackTitle = track.title,
                        artist = track.artist,
                        isPlaying = true,
                        isPaused = false,
                        elapsedSeconds = 0,
                        totalSeconds = durSecs,
                        sourceMode = if (isRemote) PlaybackSourceMode.STREAM_URL else PlaybackSourceMode.LOCAL_AUDIO_FILE,
                        waveformLevel = 0.72f,
                        statusNote = "Streaming master audio for '${track.title}'",
                        errorMessage = null
                    )
                    launchMediaProgressTicker(player, track.id, durSecs)
                }
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, what, extra ->
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            errorMessage = "Audio stream error ($what/$extra); switched to 432Hz master synth."
                        )
                    }
                    startSynthStreamLoop(track, fallbackTotalSecs)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            true
        }.getOrElse {
            false
        }
    }

    private fun launchMediaProgressTicker(mp: MediaPlayer, trackId: String, durSecs: Int) {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            while (isActive && _playbackState.value.trackId == trackId && _playbackState.value.isPlaying) {
                val posSecs = runCatching { mp.currentPosition / 1000 }.getOrDefault(0)
                val level = 0.35f + 0.55f * ((posSecs % 4) / 3f)
                _playbackState.update {
                    it.copy(elapsedSeconds = posSecs.coerceAtMost(durSecs), waveformLevel = level)
                }
                delay(500L)
            }
        }
    }

    private fun startSynthStreamLoop(track: SunoTrack, totalSecs: Int) {
        val profile = LiveAudioDspUtils.buildTrackProfile(track)
        playbackJob?.cancel()
        playbackJob = scope.launch(Dispatchers.IO) {
            val sr = LiveAudioDspUtils.SAMPLE_RATE_HZ
            val minBuf = runCatching {
                AudioTrack.getMinBufferSize(
                    sr,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrDefault(4096).coerceAtLeast(4096)

            val trackOut = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                    .apply { play() }
            }.getOrNull()
            audioTrack = trackOut

            var sampleCursor = 0L
            val chunkSamples = sr / 10 // 100ms chunks
            var elapsedMs = 0L

            while (isActive && _playbackState.value.trackId == track.id) {
                if (_playbackState.value.isPaused) {
                    delay(120L)
                    continue
                }
                if (!_playbackState.value.isPlaying) break

                val pcm = LiveAudioDspUtils.renderPcmBlock(profile, chunkSamples, sampleCursor)
                sampleCursor += chunkSamples
                elapsedMs += 100L

                if (trackOut != null) {
                    runCatching {
                        trackOut.write(pcm, 0, pcm.size)
                    }
                } else {
                    delay(100L)
                }

                val elapsedSecs = (elapsedMs / 1000L).toInt()
                val peak = (abs(pcm.firstOrNull()?.toInt() ?: 0) / 32767f).coerceIn(0.2f, 0.95f)
                _playbackState.update {
                    it.copy(
                        elapsedSeconds = elapsedSecs.coerceAtMost(totalSecs),
                        waveformLevel = peak
                    )
                }
                if (elapsedSecs >= totalSecs) {
                    stop()
                    break
                }
            }
        }
    }

    fun pause() {
        runCatching {
            mediaPlayer?.takeIf { it.isPlaying }?.pause()
            audioTrack?.pause()
        }
        _playbackState.update {
            if (it.trackId != null) {
                it.copy(
                    isPlaying = false,
                    isPaused = true,
                    waveformLevel = 0.08f,
                    statusNote = "Paused · ${it.trackTitle ?: ""}"
                )
            } else {
                it
            }
        }
    }

    fun resume(headlessSimulation: Boolean = false) {
        val current = _playbackState.value
        val trackId = current.trackId ?: return
        runCatching {
            mediaPlayer?.start()
            audioTrack?.play()
        }
        _playbackState.update {
            it.copy(
                isPlaying = true,
                isPaused = false,
                waveformLevel = 0.65f,
                statusNote = "Playing live · ${it.trackTitle ?: trackId}"
            )
        }
        if (!headlessSimulation && audioTrack == null && mediaPlayer == null) {
            val track = SunoCatalog.tracks.firstOrNull { it.id == trackId }
            if (track != null) {
                startSynthStreamLoop(track, current.totalSeconds.coerceAtLeast(15))
            }
        }
    }

    fun stop() {
        stopInternal(resetTrackInfo = true)
    }

    fun release() {
        stopInternal(resetTrackInfo = true)
    }

    private fun stopInternal(resetTrackInfo: Boolean) {
        playbackJob?.cancel()
        playbackJob = null
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
        if (resetTrackInfo) {
            _playbackState.value = LivePlaybackState()
        }
    }
}

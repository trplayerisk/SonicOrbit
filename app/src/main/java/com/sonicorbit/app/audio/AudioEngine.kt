package com.sonicorbit.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process

/** AudioTrack (düşük gecikme modu) üzerinde gerçek zamanlı uzamsal ses çalma. */
class AudioEngine {
    val params = SpatialParams()

    var onEnded: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    @Volatile private var worker: Worker? = null

    /** Son çalan parçanın tampon bilgisi (milisaniye) ve aşağı akış sayacı. */
    @Volatile var bufferMs: Int = 0
        private set
    @Volatile var underruns: Int = 0
        private set
    @Volatile var performanceModeLowLatency: Boolean = false
        private set

    val isActive: Boolean get() = worker != null
    val isPaused: Boolean get() = worker?.paused ?: false
    val positionMs: Long get() = worker?.source?.positionMs ?: 0L
    val durationMs: Long get() = worker?.source?.durationMs ?: -1L
    val seekable: Boolean get() = worker?.source?.seekable ?: false

    @Synchronized
    fun start(source: PcmSource) {
        stopInternal()
        val w = Worker(source)
        worker = w
        w.start()
    }

    fun pause() { worker?.paused = true }
    fun resume() { worker?.paused = false }
    fun seek(ms: Long) { worker?.seekToMs = ms }

    @Synchronized
    fun stop() { stopInternal() }

    private fun stopInternal() {
        val w = worker ?: return
        w.requestStop()
        try { w.join(1500) } catch (_: InterruptedException) {}
        if (worker === w) worker = null
    }

    private inner class Worker(val source: PcmSource) : Thread("SonicOrbit-Ses") {
        @Volatile var paused = false
        @Volatile var seekToMs = -1L
        @Volatile private var stopFlag = false
        private var naturalEnd = false

        fun requestStop() { stopFlag = true }

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            var track: AudioTrack? = null
            try {
                val sr = source.sampleRate
                val chunk = 512
                val minBuf = AudioTrack.getMinBufferSize(
                    sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT
                )
                val bytes = maxOf(minBuf, chunk * 2 * 4 * 4)
                val t = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .build()
                track = t
                bufferMs = (t.bufferSizeInFrames * 1000L / sr).toInt()
                performanceModeLowLatency = t.performanceMode == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY

                val proc = SpatialProcessor(sr, params)
                val inBuf = FloatArray(chunk * 2)
                val outBuf = FloatArray(chunk * 2)
                t.play()
                var wasPaused = false

                while (!stopFlag) {
                    if (paused) {
                        if (!wasPaused) { t.pause(); wasPaused = true }
                        sleep(20)
                        continue
                    }
                    if (wasPaused) { t.play(); wasPaused = false }

                    val s = seekToMs
                    if (s >= 0) {
                        seekToMs = -1L
                        if (source.seekable) { source.seekTo(s); t.flush(); t.play() }
                    }

                    val n = source.read(inBuf, chunk)
                    if (n <= 0) { naturalEnd = true; break }
                    proc.process(inBuf, outBuf, n)
                    val w = t.write(outBuf, 0, n * 2, AudioTrack.WRITE_BLOCKING)
                    if (w < 0) throw IllegalStateException("AudioTrack yazma hatası: $w")
                    underruns = t.underrunCount
                }
                if (naturalEnd && !stopFlag) {
                    t.stop() // akış modunda kalan tamponu çaldıktan sonra durur
                }
            } catch (e: Exception) {
                if (!stopFlag) onError?.invoke(e.message ?: e.javaClass.simpleName)
            } finally {
                try { track?.stop() } catch (_: Exception) {}
                try { track?.release() } catch (_: Exception) {}
                source.close()
                if (worker === this) worker = null
                if (naturalEnd && !stopFlag) onEnded?.invoke()
            }
        }
    }

    companion object {
        fun audioManagerOf(context: android.content.Context): AudioManager =
            context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
    }
}

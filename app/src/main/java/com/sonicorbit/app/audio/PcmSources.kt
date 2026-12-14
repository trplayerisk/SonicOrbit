package com.sonicorbit.app.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Stereo, interleaved, float PCM kaynağı. */
interface PcmSource {
    val sampleRate: Int
    /** -1 = bilinmiyor / sonsuz */
    val durationMs: Long
    val seekable: Boolean
    val positionMs: Long
    /** Ürettiği kare sayısı; 0 = akış sonu. */
    fun read(dst: FloatArray, maxFrames: Int): Int
    fun seekTo(ms: Long)
    fun close()
}

/** MediaExtractor + MediaCodec ile herhangi bir ses dosyasını (MP3, AAC, FLAC, OGG, WAV…) çözer. */
class FileDecoder(context: Context, uri: Uri) : PcmSource {
    private val extractor = MediaExtractor()
    private val codec: MediaCodec
    private val info = MediaCodec.BufferInfo()
    override var sampleRate: Int = 44100
        private set
    override var durationMs: Long = -1L
        private set
    override val seekable: Boolean = true

    private var channels = 2
    private var floatPcm = false
    private var inputDone = false
    private var outputDone = false
    private var buf = FloatArray(8192 * 2)
    private var bufPos = 0
    private var bufLen = 0
    private var bufStartMs = 0L

    override val positionMs: Long
        get() = bufStartMs + (bufPos * 1000L) / max(1, sampleRate)

    init {
        extractor.setDataSource(context, uri, null)
        var track = -1
        var fmt: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) { track = i; fmt = f; break }
        }
        if (track < 0 || fmt == null) {
            extractor.release()
            throw IllegalArgumentException("Dosyada ses kanalı bulunamadı")
        }
        extractor.selectTrack(track)
        sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        channels = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
        if (fmt.containsKey(MediaFormat.KEY_DURATION)) durationMs = fmt.getLong(MediaFormat.KEY_DURATION) / 1000L
        codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(fmt, null, null, 0)
        codec.start()
    }

    override fun read(dst: FloatArray, maxFrames: Int): Int {
        var written = 0
        while (written < maxFrames) {
            if (bufPos >= bufLen) {
                if (!fillBuffer()) break
            }
            val n = min(maxFrames - written, bufLen - bufPos)
            System.arraycopy(buf, bufPos * 2, dst, written * 2, n * 2)
            bufPos += n
            written += n
        }
        return written
    }

    private fun fillBuffer(): Boolean {
        while (!outputDone) {
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(0)
                if (inIdx >= 0) {
                    val ib = codec.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(ib, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx >= 0) {
                var frames = 0
                if (info.size > 0) {
                    val ob = codec.getOutputBuffer(outIdx)!!
                    ob.position(info.offset)
                    ob.limit(info.offset + info.size)
                    ob.order(ByteOrder.nativeOrder())
                    val ch = max(1, channels)
                    if (floatPcm) {
                        val fb = ob.asFloatBuffer()
                        frames = fb.remaining() / ch
                        ensure(frames)
                        for (f in 0 until frames) {
                            val a = fb.get()
                            val b = if (ch >= 2) fb.get() else a
                            for (c in 2 until ch) fb.get()
                            buf[2 * f] = a; buf[2 * f + 1] = b
                        }
                    } else {
                        val sb = ob.asShortBuffer()
                        frames = sb.remaining() / ch
                        ensure(frames)
                        val k = 1f / 32768f
                        for (f in 0 until frames) {
                            val a = sb.get() * k
                            val b = if (ch >= 2) sb.get() * k else a
                            for (c in 2 until ch) sb.get()
                            buf[2 * f] = a; buf[2 * f + 1] = b
                        }
                    }
                }
                bufStartMs = info.presentationTimeUs / 1000L
                bufPos = 0
                bufLen = frames
                codec.releaseOutputBuffer(outIdx, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                if (frames > 0) return true
            } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val of = codec.outputFormat
                if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                floatPcm = of.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    of.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            }
        }
        return false
    }

    private fun ensure(frames: Int) {
        if (buf.size < frames * 2) buf = FloatArray(frames * 2)
    }

    override fun seekTo(ms: Long) {
        val target = max(0L, ms)
        extractor.seekTo(target * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        codec.flush()
        inputDone = false
        outputDone = false
        bufPos = 0
        bufLen = 0
        bufStartMs = target
    }

    override fun close() {
        try { codec.stop() } catch (_: Exception) {}
        try { codec.release() } catch (_: Exception) {}
        try { extractor.release() } catch (_: Exception) {}
    }
}

/**
 * Dosya gerektirmeyen test sinyali: sol/sağ aynı (mono) olan pembe gürültü darbeleri ve
 * 660 Hz tonlar. Ses noktasının hareketini ve profilleri denemek için idealdir.
 */
class TestSignalSource : PcmSource {
    override val sampleRate = 48000
    override val durationMs = -1L
    override val seekable = false
    private var frame = 0L
    override val positionMs: Long get() = frame * 1000L / sampleRate
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f
    private var seed = 22222

    private fun white(): Float {
        seed = seed * 1103515245 + 12345
        return ((seed ushr 8) and 0xFFFF) / 32768f - 1f
    }

    override fun read(dst: FloatArray, maxFrames: Int): Int {
        val beat = sampleRate * 6 / 10          // 0,6 sn
        val len = sampleRate * 15 / 100         // 0,15 sn
        for (i in 0 until maxFrames) {
            val inBeat = (frame % beat).toInt()
            val idx = (frame / beat)
            var s = 0f
            if (inBeat < len) {
                val env = exp(-inBeat / (0.04f * sampleRate))
                s = if (idx % 2L == 0L) {
                    val w = white()
                    b0 = 0.99765f * b0 + w * 0.0990460f
                    b1 = 0.96300f * b1 + w * 0.2965164f
                    b2 = 0.57000f * b2 + w * 1.0526913f
                    (b0 + b1 + b2 + w * 0.1848f) * 0.12f * env
                } else {
                    (sin(2.0 * PI * 660.0 * inBeat / sampleRate).toFloat()) * 0.35f * env
                }
            }
            dst[2 * i] = s
            dst[2 * i + 1] = s
            frame++
        }
        return maxFrames
    }

    override fun seekTo(ms: Long) {}
    override fun close() {}
}

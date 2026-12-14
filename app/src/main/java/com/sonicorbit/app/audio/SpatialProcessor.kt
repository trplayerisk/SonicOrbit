package com.sonicorbit.app.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Stereo giriş -> altı sanal hoparlör -> kulak başına gecikme/filtre -> stereo çıkış.
 *
 * Bu bir yazılım sanallaştırmasıdır (ITD/ILD + tiz kısma + yankı). Android uygulamalarına
 * cihazın fiziksel hoparlör sürücüleri tek tek açılmaz; çıkış her zaman stereo gider.
 */
class SpatialProcessor(private val sr: Int, private val params: SpatialParams) {

    companion object {
        const val N = 6
        const val RADIUS = 0.82f
        private const val RING = 128
        private const val MASK = RING - 1
        val AZ_DEG = doubleArrayOf(-30.0, 30.0, -90.0, 90.0, -150.0, 150.0)
        val NAMES = arrayOf("Ön Sol", "Ön Sağ", "Yan Sol", "Yan Sağ", "Arka Sol", "Arka Sağ")
        val SPK_X = FloatArray(N) { (sin(Math.toRadians(AZ_DEG[it])) * RADIUS).toFloat() }
        val SPK_Y = FloatArray(N) { (cos(Math.toRadians(AZ_DEG[it])) * RADIUS).toFloat() }
    }

    private val sinAz = FloatArray(N) { sin(Math.toRadians(AZ_DEG[it])).toFloat() }
    private val rearAmt = FloatArray(N) { max(0.0, -cos(Math.toRadians(AZ_DEG[it]))).toFloat() / 0.87f }

    private val ring = FloatArray(N * RING)
    private var wp = 0
    private val gs = FloatArray(N)
    private val gt = FloatArray(N)
    private val gp = FloatArray(N)
    private val delay = IntArray(N)
    private val aNear = FloatArray(N) { 1f }
    private val aFar = FloatArray(N) { 1f }
    private val nearGain = FloatArray(N) { 1f }
    private val farGain = FloatArray(N) { 1f }
    private val zNear = FloatArray(N)
    private val zFar = FloatArray(N)
    private val gCoef = (1.0 - exp(-1.0 / (0.02 * sr))).toFloat()
    private var phase = 0.0
    private var first = true
    // Çıkış dengesi: kulak gölgesi kapalıyken bile sol-sağ konumlamanın duyulmasını sağlar.
    private var tBalL = 1f; private var tBalR = 1f
    private var balL = 1f; private var balR = 1f

    // Bas: RBJ alçak raf biquad (120 Hz)
    private var bassApplied = Float.NaN
    private var b0 = 1f; private var b1 = 0f; private var b2 = 0f
    private var a1 = 0f; private var a2 = 0f
    private val x1 = FloatArray(2); private val x2 = FloatArray(2)
    private val y1 = FloatArray(2); private val y2 = FloatArray(2)

    private val revL = ReverbChannel(sr, 0)
    private val revR = ReverbChannel(sr, 23)

    fun process(input: FloatArray, output: FloatArray, frames: Int) {
        val p = params.profile
        updateBlock(p, frames)
        val width = p.width
        val wet = p.reverb * 1.2f
        val outGain = 10f.pow(p.outputDb / 20f)

        for (n in 0 until frames) {
            val l = input[2 * n]
            val r = input[2 * n + 1]
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f * width
            val fL = mid + side
            val fR = mid - side
            var oL = 0f
            var oR = 0f
            val w = wp
            for (i in 0 until N) {
                gs[i] += (gt[i] - gs[i]) * gCoef
                val left = (i and 1) == 0
                val feed = if (left) fL else fR
                val base = i * RING
                ring[base + w] = feed
                val far = ring[base + ((w - delay[i]) and MASK)]
                zNear[i] += aNear[i] * (feed - zNear[i])
                zFar[i] += aFar[i] * (far - zFar[i])
                val g = gs[i]
                val nOut = zNear[i] * nearGain[i] * g
                val fOut = zFar[i] * farGain[i] * g
                if (left) { oL += nOut; oR += fOut } else { oR += nOut; oL += fOut }
            }
            wp = (w + 1) and MASK

            balL += (tBalL - balL) * gCoef
            balR += (tBalR - balR) * gCoef
            val yl = biquad(0, oL * balL)
            val yr = biquad(1, oR * balR)

            var outL = yl
            var outR = yr
            if (wet > 0.001f) {
                val rin = (yl + yr) * 0.05f
                outL += revL.process(rin) * wet
                outR += revR.process(rin) * wet
            }
            output[2 * n] = limit(outL * outGain)
            output[2 * n + 1] = limit(outR * outGain)
        }
    }

    private fun biquad(ch: Int, x: Float): Float {
        val y = b0 * x + b1 * x1[ch] + b2 * x2[ch] - a1 * y1[ch] - a2 * y2[ch]
        x2[ch] = x1[ch]; x1[ch] = x
        y2[ch] = y1[ch]; y1[ch] = y
        return y
    }

    private fun limit(x: Float): Float {
        if (x.isNaN()) return 0f
        val a = abs(x)
        if (a <= 0.8f) return x
        val s = 0.8f + 0.2f * tanh((a - 0.8f) / 0.2f)
        return if (x < 0f) -s else s
    }

    private fun updateBlock(p: Profile, frames: Int) {
        // --- Konum + yörünge ---
        val ux = params.x.toDouble()
        val uy = params.y.toDouble()
        var ex = ux
        var ey = uy
        if (p.orbitSpeed != 0f) {
            phase = (phase + 2.0 * PI * p.orbitSpeed * frames / sr) % (2.0 * PI)
            val r = min(1.0, max(hypot(ux, uy), p.orbitRadius.toDouble()))
            val th = atan2(ux, uy) + phase
            ex = r * sin(th)
            ey = r * cos(th)
        }
        val exf = ex.toFloat()
        val eyf = ey.toFloat()
        params.effX = exf
        params.effY = eyf

        // --- Hoparlör kazançları ---
        val spread = p.spread.coerceIn(0f, 1f)
        val k = 0.8f + 3.2f * spread
        var sum = 0f
        for (i in 0 until N) {
            val dx = exf - SPK_X[i]
            val dy = eyf - SPK_Y[i]
            gp[i] = exp(-(dx * dx + dy * dy) * k)
            sum += gp[i]
        }
        val ang = ((exf.coerceIn(-1f, 1f) + 1f) * (PI / 4.0))
        val panL = cos(ang).toFloat()
        val panR = sin(ang).toFloat()
        val panSum = panL + panR
        for (i in 0 until N) {
            val pos = gp[i] / sum
            val stat = when (i) {
                0 -> panL / panSum
                1 -> panR / panSum
                else -> 0f
            }
            gt[i] = (1f - spread) * stat + spread * pos
            params.gains[i] = gt[i]
        }
        val bs = 1f - 0.85f * spread
        tBalL = 1f + (1.41421f * panL - 1f) * bs
        tBalR = 1f + (1.41421f * panR - 1f) * bs
        if (first) {
            for (i in 0 until N) gs[i] = gt[i]
            balL = tBalL; balR = tBalR
            first = false
        }

        // --- Kulak gecikmesi ve filtreleri ---
        val top = 0.45f * sr
        val hs = p.headShadow.coerceIn(0f, 1f)
        val maxItd = 0.00066f * sr
        for (i in 0 until N) {
            val s = abs(sinAz[i])
            delay[i] = (hs * maxItd * s).roundToInt().coerceIn(0, RING - 1)
            val rearAmount = p.rearDamping.coerceIn(0f, 1f) * rearAmt[i]
            val cutRear = cutoff(rearAmount, 4000f, top)
            val cutHead = cutoff(hs * s, 2200f, top)
            aNear[i] = coef(cutRear, top)
            aFar[i] = coef(min(cutRear, cutHead), top)
            farGain[i] = 1f - 0.4f * hs * s
            nearGain[i] = 1f - 0.2f * rearAmount
        }

        // --- Bas rafı ---
        if (p.bassDb != bassApplied) {
            bassApplied = p.bassDb
            val bigA = 10.0.pow(p.bassDb / 40.0)
            val w0 = 2.0 * PI * 120.0 / sr
            val cw = cos(w0)
            val sw = sin(w0)
            val alpha = sw / 2.0 * sqrt(2.0)
            val sa = 2.0 * sqrt(bigA) * alpha
            val nb0 = bigA * ((bigA + 1) - (bigA - 1) * cw + sa)
            val nb1 = 2 * bigA * ((bigA - 1) - (bigA + 1) * cw)
            val nb2 = bigA * ((bigA + 1) - (bigA - 1) * cw - sa)
            val na0 = (bigA + 1) + (bigA - 1) * cw + sa
            val na1 = -2 * ((bigA - 1) + (bigA + 1) * cw)
            val na2 = (bigA + 1) + (bigA - 1) * cw - sa
            b0 = (nb0 / na0).toFloat(); b1 = (nb1 / na0).toFloat(); b2 = (nb2 / na0).toFloat()
            a1 = (na1 / na0).toFloat(); a2 = (na2 / na0).toFloat()
        }
    }

    private fun cutoff(amount: Float, lowHz: Float, top: Float): Float =
        if (amount <= 0.001f) top else top + (lowHz - top) * amount.coerceIn(0f, 1f)

    private fun coef(fc: Float, top: Float): Float =
        if (fc >= top) 1f else (1.0 - exp(-2.0 * PI * fc / sr)).toFloat()

    // --- Basit Freeverb tarzı yankı ---
    private class Comb(size: Int) {
        private val buf = FloatArray(max(1, size))
        private var i = 0
        private var store = 0f
        fun process(x: Float): Float {
            val out = buf[i]
            store = out * 0.75f + store * 0.25f
            buf[i] = x + store * 0.84f
            if (++i >= buf.size) i = 0
            return out
        }
    }

    private class Allpass(size: Int) {
        private val buf = FloatArray(max(1, size))
        private var i = 0
        fun process(x: Float): Float {
            val b = buf[i]
            val out = -x + b
            buf[i] = x + b * 0.5f
            if (++i >= buf.size) i = 0
            return out
        }
    }

    private class ReverbChannel(sr: Int, extra: Int) {
        private val scale = sr / 44100.0
        private val combs = arrayOf(1116, 1188, 1277, 1356).map { Comb(((it + extra) * scale).toInt()) }.toTypedArray()
        private val aps = arrayOf(556, 441).map { Allpass(((it + extra) * scale).toInt()) }.toTypedArray()
        fun process(x: Float): Float {
            var s = 0f
            for (c in combs) s += c.process(x)
            for (a in aps) s = a.process(s)
            return s
        }
    }
}

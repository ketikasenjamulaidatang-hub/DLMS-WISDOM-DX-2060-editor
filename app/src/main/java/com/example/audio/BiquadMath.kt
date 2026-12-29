package com.example.audio

import com.example.model.FilterFamily
import com.example.model.FilterSettings
import com.example.model.FilterSlope
import com.example.model.PeqBand
import com.example.model.PeqType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Digital biquad frequency response math (48 kHz sample rate) for accurate
 * real-time PEQ + HPF/LPF magnitude (dB) and phase (degrees) curves.
 */
object BiquadMath {
    private const val SAMPLE_RATE = 48000.0

    data class Coeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    )

    data class FreqPoint(
        val freqHz: Float,
        val magDb: Float,
        val phaseDeg: Float
    )

    private fun peakingCoeffs(freqHz: Double, q: Double, gainDb: Double): Coeffs {
        val f = freqHz.coerceIn(15.0, SAMPLE_RATE * 0.48)
        val safeQ = q.coerceIn(0.1, 20.0)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f / SAMPLE_RATE
        val alpha = sin(w0) / (2.0 * safeQ)
        val cosW0 = cos(w0)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        return Coeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun shelfCoeffs(freqHz: Double, q: Double, gainDb: Double, isLow: Boolean): Coeffs {
        val f = freqHz.coerceIn(15.0, SAMPLE_RATE * 0.48)
        val safeQ = q.coerceIn(0.2, 5.0)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f / SAMPLE_RATE
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        if (isLow) {
            b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
            b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
            b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
            a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
            a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
            a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        } else {
            b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
            b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
            b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
            a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
            a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
            a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
        }
        return Coeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun evalMagAndPhase(coeffs: Coeffs, omega: Double): Pair<Double, Double> {
        val c1 = cos(omega)
        val s1 = -sin(omega)
        val c2 = cos(2.0 * omega)
        val s2 = -sin(2.0 * omega)

        val numRe = coeffs.b0 + coeffs.b1 * c1 + coeffs.b2 * c2
        val numIm = coeffs.b1 * s1 + coeffs.b2 * s2
        val denRe = 1.0 + coeffs.a1 * c1 + coeffs.a2 * c2
        val denIm = coeffs.a1 * s1 + coeffs.a2 * s2

        val denMagSq = denRe * denRe + denIm * denIm
        val hRe = (numRe * denRe + numIm * denIm) / denMagSq
        val hIm = (numIm * denRe - numRe * denIm) / denMagSq

        val mag = sqrt(hRe * hRe + hIm * hIm)
        val phase = atan2(hIm, hRe)
        return mag to phase
    }

    private fun analogFilterResponse(
        freqHz: Double,
        cutoffHz: Double,
        slope: FilterSlope,
        isHighPass: Boolean
    ): Pair<Double, Double> {
        val f = freqHz.coerceAtLeast(1.0)
        val fc = cutoffHz.coerceIn(10.0, 22000.0)
        val ratio = if (isHighPass) fc / f else f / fc
        val order = slope.order

        // Smooth magnitude approximation matching Butterworth, Linkwitz-Riley, and Bessel rolloffs
        val magDb: Double = when (slope.family) {
            FilterFamily.BUTTERWORTH -> {
                -10.0 * log10(1.0 + ratio.pow(2.0 * order))
            }
            FilterFamily.LINKWITZ_RILEY -> {
                val halfOrder = order / 2.0
                -20.0 * log10(1.0 + ratio.pow(2.0 * halfOrder))
            }
            FilterFamily.BESSEL -> {
                val softened = ratio.pow(1.85 * order)
                -10.0 * log10(1.0 + softened * 0.85)
            }
        }

        // Smooth phase transition approximation
        val norm = if (isHighPass) fc / f else f / fc
        val sign = if (isHighPass) 1.0 else -1.0
        val phaseRad = sign * order * atan2(norm, 1.0)
        return magDb to phaseRad
    }

    fun computeChannelResponse(
        bands: List<PeqBand>,
        filters: FilterSettings,
        channelGainDb: Float = 0f,
        peqBypassed: Boolean = false,
        includeChannelGain: Boolean = false,
        points: Int = 140
    ): List<FreqPoint> {
        val activeCoeffs = if (peqBypassed) emptyList() else bands
            .filter { !it.bypassed && kotlin.math.abs(it.gainDb) > 0.01f }
            .map { band ->
                when (band.type) {
                    PeqType.PEAK -> peakingCoeffs(band.frequencyHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble())
                    PeqType.LOW_SHELF -> shelfCoeffs(band.frequencyHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble(), isLow = true)
                    PeqType.HIGH_SHELF -> shelfCoeffs(band.frequencyHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble(), isLow = false)
                }
            }

        val logMin = log10(18.0)
        val logMax = log10(22000.0)
        val out = ArrayList<FreqPoint>(points)
        val baseGain = if (includeChannelGain) channelGainDb.toDouble() else 0.0

        for (i in 0 until points) {
            val t = i.toDouble() / (points - 1)
            val freq = 10.0.pow(logMin + t * (logMax - logMin))
            val omega = 2.0 * PI * freq / SAMPLE_RATE

            var totalDb = baseGain
            var totalPhaseRad = 0.0

            for (c in activeCoeffs) {
                val (m, p) = evalMagAndPhase(c, omega)
                if (m > 1e-6) totalDb += 20.0 * log10(m)
                totalPhaseRad += p
            }

            if (!filters.hpfBypassed) {
                val (hDb, hPh) = analogFilterResponse(freq, filters.hpfFreqHz.toDouble(), filters.hpfSlope, isHighPass = true)
                totalDb += hDb
                totalPhaseRad += hPh
            }
            if (!filters.lpfBypassed) {
                val (lDb, lPh) = analogFilterResponse(freq, filters.lpfFreqHz.toDouble(), filters.lpfSlope, isHighPass = false)
                totalDb += lDb
                totalPhaseRad += lPh
            }

            // Wrap phase to [-180, 180]
            var deg = Math.toDegrees(totalPhaseRad)
            while (deg > 180.0) deg -= 360.0
            while (deg < -180.0) deg += 360.0

            out.add(FreqPoint(freq.toFloat(), totalDb.toFloat(), deg.toFloat()))
        }
        return out
    }

    fun freqToX(freqHz: Float, width: Float): Float {
        val logMin = log10(18.0f)
        val logMax = log10(22000.0f)
        val clamped = freqHz.coerceIn(18f, 22000f)
        return ((log10(clamped) - logMin) / (logMax - logMin)) * width
    }

    fun xToFreq(x: Float, width: Float): Float {
        val logMin = log10(18.0f)
        val logMax = log10(22000.0f)
        val t = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return 10.0.pow((logMin + t * (logMax - logMin)).toDouble()).toFloat().coerceIn(20f, 20000f)
    }
}

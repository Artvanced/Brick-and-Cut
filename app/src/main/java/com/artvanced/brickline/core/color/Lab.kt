package com.artvanced.brickline.core.color

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** sRGB (D65) ↔ CIELAB conversion and the CIEDE2000 colour difference. */
object Lab {

    private val srgbToLinearTable = DoubleArray(256) { i ->
        val c = i / 255.0
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private const val XN = 0.95047
    private const val YN = 1.0
    private const val ZN = 1.08883
    private const val EPS = 216.0 / 24389.0
    private const val KAPPA = 24389.0 / 27.0

    private fun f(t: Double): Double = if (t > EPS) cbrt(t) else (KAPPA * t + 16.0) / 116.0

    /** Converts 8-bit sRGB to Lab and writes L, a, b into [out] at [offset]. */
    fun fromRgb(r: Int, g: Int, b: Int, out: FloatArray, offset: Int = 0) {
        val rl = srgbToLinearTable[r]
        val gl = srgbToLinearTable[g]
        val bl = srgbToLinearTable[b]
        val x = (0.4124564 * rl + 0.3575761 * gl + 0.1804375 * bl) / XN
        val y = (0.2126729 * rl + 0.7151522 * gl + 0.0721750 * bl) / YN
        val z = (0.0193339 * rl + 0.1191920 * gl + 0.9503041 * bl) / ZN
        val fx = f(x)
        val fy = f(y)
        val fz = f(z)
        out[offset] = (116.0 * fy - 16.0).toFloat()
        out[offset + 1] = (500.0 * (fx - fy)).toFloat()
        out[offset + 2] = (200.0 * (fy - fz)).toFloat()
    }

    fun fromRgb(rgb: Int): FloatArray = FloatArray(3).also {
        fromRgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF, it)
    }

    /** Squared Euclidean distance in Lab (ΔE76²) – cheap pre-filter. */
    fun deltaE76Sq(l1: Float, a1: Float, b1: Float, l2: Float, a2: Float, b2: Float): Float {
        val dl = l1 - l2
        val da = a1 - a2
        val db = b1 - b2
        return dl * dl + da * da + db * db
    }

    private const val POW25_7 = 6103515625.0 // 25^7
    private const val DEG = PI / 180.0

    /**
     * CIEDE2000 colour difference (kL = kC = kH = 1), after Sharma, Wu & Dalal (2005).
     */
    fun deltaE2000(l1: Double, a1: Double, b1: Double, l2: Double, a2: Double, b2: Double): Double {
        val c1 = sqrt(a1 * a1 + b1 * b1)
        val c2 = sqrt(a2 * a2 + b2 * b2)
        val cBar = (c1 + c2) / 2.0
        val cBar7 = pow7(cBar)
        val g = 0.5 * (1.0 - sqrt(cBar7 / (cBar7 + POW25_7)))
        val a1p = (1.0 + g) * a1
        val a2p = (1.0 + g) * a2
        val c1p = sqrt(a1p * a1p + b1 * b1)
        val c2p = sqrt(a2p * a2p + b2 * b2)
        val h1p = hueAngle(b1, a1p)
        val h2p = hueAngle(b2, a2p)

        val dLp = l2 - l1
        val dCp = c2p - c1p
        val dhp = when {
            c1p * c2p == 0.0 -> 0.0
            abs(h2p - h1p) <= 180.0 -> h2p - h1p
            h2p - h1p > 180.0 -> h2p - h1p - 360.0
            else -> h2p - h1p + 360.0
        }
        val dHp = 2.0 * sqrt(c1p * c2p) * sin(dhp / 2.0 * DEG)

        val lBarP = (l1 + l2) / 2.0
        val cBarP = (c1p + c2p) / 2.0
        val hBarP = when {
            c1p * c2p == 0.0 -> h1p + h2p
            abs(h1p - h2p) <= 180.0 -> (h1p + h2p) / 2.0
            h1p + h2p < 360.0 -> (h1p + h2p + 360.0) / 2.0
            else -> (h1p + h2p - 360.0) / 2.0
        }
        val t = 1.0 - 0.17 * cos((hBarP - 30.0) * DEG) + 0.24 * cos((2.0 * hBarP) * DEG) +
            0.32 * cos((3.0 * hBarP + 6.0) * DEG) - 0.20 * cos((4.0 * hBarP - 63.0) * DEG)
        val hq = (hBarP - 275.0) / 25.0
        val dTheta = 30.0 * exp(-hq * hq)
        val cBarP7 = pow7(cBarP)
        val rc = 2.0 * sqrt(cBarP7 / (cBarP7 + POW25_7))
        val lBarM50Sq = (lBarP - 50.0) * (lBarP - 50.0)
        val sl = 1.0 + (0.015 * lBarM50Sq) / sqrt(20.0 + lBarM50Sq)
        val sc = 1.0 + 0.045 * cBarP
        val sh = 1.0 + 0.015 * cBarP * t
        val rt = -sin(2.0 * dTheta * DEG) * rc

        val tl = dLp / sl
        val tc = dCp / sc
        val th = dHp / sh
        return sqrt(tl * tl + tc * tc + th * th + rt * tc * th)
    }

    fun deltaE2000(lab1: FloatArray, o1: Int, lab2: FloatArray, o2: Int): Double = deltaE2000(
        lab1[o1].toDouble(), lab1[o1 + 1].toDouble(), lab1[o1 + 2].toDouble(),
        lab2[o2].toDouble(), lab2[o2 + 1].toDouble(), lab2[o2 + 2].toDouble(),
    )

    private fun pow7(x: Double): Double {
        val x2 = x * x
        val x3 = x2 * x
        return x3 * x3 * x
    }

    private fun hueAngle(b: Double, ap: Double): Double {
        if (b == 0.0 && ap == 0.0) return 0.0
        val h = atan2(b, ap) / DEG
        return if (h < 0) h + 360.0 else h
    }
}

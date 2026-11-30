package app.onda.eq

import kotlin.math.abs

class EqState(
    var enabled: Boolean = false,
    var gains: FloatArray = FloatArray(10),
    var bass: Float = 0f,
    var limiter: Boolean = true,
    var keepGlobal: Boolean = true
) {
    /** Ganancias finales por banda: ajuste manual + curva de graves suave. */
    fun finalGains(): FloatArray {
        val out = FloatArray(10)
        for (i in 0 until 10) {
            out[i] = (gains[i] + bass * BASS_CURVE[i]).coerceIn(-15f, 15f)
        }
        return out
    }

    /** Reduce la ganancia de entrada para dejar margen y evitar distorsión. */
    fun inputGain(final: FloatArray): Float {
        val peak = final.maxOrNull() ?: 0f
        return if (peak > 0f) -peak * 0.6f else 0f
    }

    companion object {
        // Máximo +6 dB alrededor de 62 Hz: graves con cuerpo sin exagerar
        val BASS_CURVE = floatArrayOf(4.5f, 6f, 4.5f, 2f, 0.5f, 0f, 0f, 0f, 0f, 0f)
    }
}

class Preset(val name: String, val gains: FloatArray, val bass: Float) {
    fun matches(s: EqState): Boolean =
        abs(bass - s.bass) < 0.001f && gains.indices.all { abs(gains[it] - s.gains[it]) < 0.01f }

    companion object {
        val FLAT = Preset("Plano", FloatArray(10), 0f)
        val ALL = listOf(
            FLAT,
            Preset("Graves suaves", FloatArray(10), 0.45f),
            Preset("Equilibrado", floatArrayOf(1f, 1f, 0.5f, 0f, -0.5f, 0f, 0.5f, 1f, 1.5f, 1f), 0.2f),
            Preset("Voz", floatArrayOf(-2f, -1.5f, -1f, 0f, 1.5f, 2.5f, 2.5f, 1.5f, 0f, -1f), 0f),
            Preset("Rock", floatArrayOf(3f, 2.5f, 1.5f, 0.5f, -0.5f, -0.5f, 1f, 2f, 2.5f, 2.5f), 0f),
            Preset("Pop", floatArrayOf(-1f, 0f, 1.5f, 2.5f, 2.5f, 1.5f, 0f, -0.5f, -1f, -1f), 0.15f),
            Preset("Claridad", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0.5f, 1.5f, 2.5f, 3f, 3f), 0f)
        )
    }
}

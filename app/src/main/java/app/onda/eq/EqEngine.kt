package app.onda.eq

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import kotlin.math.ln

/** Efectos de audio sobre una sesión. Usa DynamicsProcessing (10 bandas + limitador)
 *  y, si el dispositivo no lo soporta, el Equalizer clásico como alternativa. */
class SessionFx private constructor(
    val id: Int,
    private val dp: DynamicsProcessing?,
    private val eq: Equalizer?
) {
    val mode: String get() = if (dp != null) "10 bandas" else "ecualizador del sistema"

    fun apply(s: EqState) {
        val g = s.finalGains()
        try {
            dp?.let { d ->
                for (b in 0 until 10) {
                    d.setPreEqBandAllChannelsTo(b, DynamicsProcessing.EqBand(true, EqEngine.FREQS[b], g[b]))
                }
                d.setInputGainAllChannelsTo(s.inputGain(g))
                d.setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(true, s.limiter, 0, 1f, 60f, 10f, -1f, 0f)
                )
                d.setEnabled(s.enabled)
            }
            eq?.let { e ->
                val n = e.numberOfBands.toInt()
                val range = e.bandLevelRange
                for (i in 0 until n) {
                    val hz = e.getCenterFreq(i.toShort()) / 1000f
                    val mb = (gainAt(g, hz) * 100f).toInt()
                        .coerceIn(range[0].toInt(), range[1].toInt())
                    e.setBandLevel(i.toShort(), mb.toShort())
                }
                e.setEnabled(s.enabled)
            }
        } catch (_: Throwable) {
        }
    }

    /** ¿Seguimos teniendo control del efecto? */
    fun alive(): Boolean = try {
        (dp?.hasControl() ?: eq?.hasControl()) == true
    } catch (_: Throwable) {
        false
    }

    fun release() {
        try { dp?.release() } catch (_: Throwable) {}
        try { eq?.release() } catch (_: Throwable) {}
    }

    private fun gainAt(g: FloatArray, hz: Float): Float {
        val pos = (ln(hz / 31.25f) / ln(2f)).coerceIn(0f, 9f)
        val lo = pos.toInt().coerceAtMost(8)
        val t = pos - lo
        return g[lo] * (1f - t) + g[lo + 1] * t
    }

    companion object {
        fun create(id: Int): SessionFx? {
            val dp = try { buildDp(id) } catch (_: Throwable) { null }
            if (dp != null) return SessionFx(id, dp, null)
            val eq = try { Equalizer(0, id) } catch (_: Throwable) { null }
            return if (eq != null) SessionFx(id, null, eq) else null
        }

        private fun buildDp(id: Int): DynamicsProcessing {
            val cfg = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                true, 10,   // EQ previo: 10 bandas
                false, 0,   // sin compresor multibanda
                false, 0,   // sin EQ posterior
                true        // limitador
            ).build()
            val d = DynamicsProcessing(0, id, cfg)
            if (!d.hasControl()) {
                d.release()
                throw IllegalStateException("sin control")
            }
            return d
        }
    }
}

object EqEngine {
    val FREQS = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

    val state = EqState()
    private var loaded = false
    private lateinit var prefs: SharedPreferences
    private val sessions = HashMap<Int, SessionFx>()

    @Synchronized
    fun init(ctx: Context) {
        if (loaded) return
        prefs = ctx.applicationContext.getSharedPreferences("onda_eq", Context.MODE_PRIVATE)
        state.enabled = prefs.getBoolean("enabled", false)
        state.bass = prefs.getFloat("bass", 0f)
        state.limiter = prefs.getBoolean("limiter", true)
        state.keepGlobal = prefs.getBoolean("keepGlobal", true)
        prefs.getString("gains", null)
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.let { if (it.size == 10) state.gains = it.toFloatArray() }
        loaded = true
    }

    @Synchronized
    private fun save() {
        prefs.edit()
            .putBoolean("enabled", state.enabled)
            .putFloat("bass", state.bass)
            .putBoolean("limiter", state.limiter)
            .putBoolean("keepGlobal", state.keepGlobal)
            .putString("gains", state.gains.joinToString(","))
            .apply()
    }

    @Synchronized
    fun update(block: EqState.() -> Unit) {
        state.block()
        save()
        for (fx in sessions.values) fx.apply(state)
    }

    @Synchronized
    fun openSession(id: Int) {
        if (id <= 0 || sessions.containsKey(id)) return
        SessionFx.create(id)?.let {
            sessions[id] = it
            it.apply(state)
        }
    }

    @Synchronized
    fun closeSession(id: Int) {
        sessions.remove(id)?.release()
    }

    /** Intenta enganchar la mezcla global de salida (sesión 0). Depende del dispositivo. */
    @Synchronized
    fun ensureGlobal() {
        if (!state.keepGlobal || sessions.containsKey(0)) return
        SessionFx.create(0)?.let {
            sessions[0] = it
            it.apply(state)
        }
    }

    @Synchronized
    fun releaseGlobal() {
        sessions.remove(0)?.release()
    }

    /** Reconecta (o reaplica) el efecto global cuando cambia la reproducción. */
    @Synchronized
    fun refreshGlobal() {
        if (!state.keepGlobal) return
        val fx = sessions[0]
        if (fx != null && fx.alive()) {
            fx.apply(state)
            return
        }
        sessions.remove(0)?.release()
        SessionFx.create(0)?.let {
            sessions[0] = it
            it.apply(state)
        }
    }

    @Synchronized
    fun statusText(): String {
        if (sessions.isEmpty()) return "Esperando audio: abre un reproductor y reproduce algo."
        val modes = sessions.values.map { it.mode }.distinct().joinToString(", ")
        val global = if (sessions.containsKey(0)) "mezcla global + " else ""
        return "Conectado: ${global}${sessions.size} fuente(s) de audio ($modes)"
    }
}

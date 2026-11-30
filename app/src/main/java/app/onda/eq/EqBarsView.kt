package app.onda.eq

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import com.google.android.material.color.MaterialColors
import java.util.Locale
import kotlin.math.min
import kotlin.math.abs

/** Diez barras verticales táctiles (31 Hz a 16 kHz). Los colores salen del tema (Material You). */
class EqBarsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        val LABELS = arrayOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
        const val MAX_DB = 12f
    }

    private val gains = FloatArray(10)
    var onGainChanged: ((Int, Float) -> Unit)? = null

    private val dp = resources.displayMetrics.density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val zeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f * dp }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    fun setAll(values: FloatArray) {
        for (i in 0 until 10) gains[i] = values[i]
        invalidate()
    }

    private fun sp(v: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private fun col(attr: Int) = MaterialColors.getColor(this, attr)

    private fun topY() = 30f * dp
    private fun bottomY() = height - 26f * dp

    override fun onDraw(canvas: Canvas) {
        val colW = width / 10f
        val top = topY()
        val bottom = bottomY()
        val bw = min(colW * 0.56f, 22f * dp)

        val cTrack = col(com.google.android.material.R.attr.colorSecondaryContainer)
        val cFill = col(com.google.android.material.R.attr.colorPrimary)
        val cOn = col(com.google.android.material.R.attr.colorOnSurface)
        val cVar = col(com.google.android.material.R.attr.colorOnSurfaceVariant)

        for (i in 0 until 10) {
            val cx = colW * (i + 0.5f)

            trackPaint.color = cTrack
            canvas.drawRoundRect(cx - bw / 2, top, cx + bw / 2, bottom, bw / 2, bw / 2, trackPaint)

            val f = (gains[i] + MAX_DB) / (2 * MAX_DB)
            val fillTop = bottom - f * (bottom - top)
            val fh = bottom - fillTop
            if (fh > 1f) {
                fillPaint.color = cFill
                val r = min(bw / 2, fh / 2)
                canvas.drawRoundRect(cx - bw / 2, fillTop, cx + bw / 2, bottom, r, r, fillPaint)
            }

            // marca del cero
            val y0 = bottom - 0.5f * (bottom - top)
            zeroPaint.color = cOn
            zeroPaint.alpha = 90
            canvas.drawLine(cx - bw / 2 + 3 * dp, y0, cx + bw / 2 - 3 * dp, y0, zeroPaint)

            textPaint.color = cOn
            textPaint.textSize = sp(12f)
            canvas.drawText(String.format(Locale.US, "%.1f", gains[i]), cx, top - 10f * dp, textPaint)

            textPaint.color = cVar
            textPaint.textSize = sp(11f)
            canvas.drawText(LABELS[i], cx, height - 6f * dp, textPaint)
        }
    }

    private fun setFromTouch(x: Float, y: Float) {
        val colW = width / 10f
        val band = (x / colW).toInt().coerceIn(0, 9)
        val top = topY()
        val bottom = bottomY()
        val f = (1f - (y - top) / (bottom - top)).coerceIn(0f, 1f)
        var g = f * 2 * MAX_DB - MAX_DB
        g = Math.round(g * 2f) / 2f           // pasos de 0,5 dB
        if (abs(g) < 0.4f) g = 0f
        if (g != gains[band]) {
            gains[band] = g
            invalidate()
            onGainChanged?.invoke(band, g)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                for (p in 0 until e.pointerCount) setFromTouch(e.getX(p), e.getY(p))
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}

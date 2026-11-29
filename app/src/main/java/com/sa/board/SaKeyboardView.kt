package com.sa.board

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context.INPUT_METHOD_SERVICE
import kotlin.math.min

class SaKeyboardView(context: Context) : View(context) {
    private var service: SaInputMethodService? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shifted = false
    private var symbols = false
    private var downKey = ""
    private val prefs = context.getSharedPreferences("saboard", Context.MODE_PRIVATE)
    fun setService(s: SaInputMethodService) { service = s }
    private fun light() = prefs.getString("theme", "dark") == "light"
    private fun bg() = if (light()) 0xFFF4F4F4.toInt() else 0xFF090909.toInt()
    private fun bar() = if (light()) 0xFFE2E2E2.toInt() else 0xFF252525.toInt()
    private fun key() = if (light()) 0xFFFFFFFF.toInt() else 0xFF2C2C2C.toInt()
    private fun ink() = if (light()) 0xFF171717.toInt() else 0xFFF5F5F5.toInt()
    private fun font(): Typeface {
        val file = java.io.File(context.filesDir, "keyboard-font.ttf")
        return try { if (file.exists()) Typeface.createFromFile(file) else Typeface.create("sans-serif", Typeface.NORMAL) }
        catch (_: Exception) { Typeface.DEFAULT }
    }
    private val rows = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("Й","Ц","У","К","Е","Н","Г","Ш","Щ","З","Х"),
        listOf("Ф","Ы","В","А","П","Р","О","Л","Д","Ж","Э"),
        listOf("⇧","Я","Ч","С","М","И","Т","Ь","Б","Ю","⌫"),
        listOf("!#1","◎",",","Русский",".","↵")
    )
    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        val height = (resources.displayMetrics.density * 294).toInt()
        setMeasuredDimension(width, height)
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val d = resources.displayMetrics.density
        val W = width.toFloat(); val H = height.toFloat()
        c.drawColor(bg())
        p.color = bar(); c.drawRect(0f, 0f, W, 88f*d, p)
        val centers = floatArrayOf(W*.11f, W*.33f, W*.55f, W*.77f, W*.94f)
        val glyphs = listOf("☻","▢","▦","⚙","⋮")
        for (i in centers.indices) {
            if (i < 4) { p.color = if (light()) 0xFFCCCCCC.toInt() else 0xFF505050.toInt(); c.drawCircle(centers[i], 44f*d, 32f*d, p) }
            p.color = ink(); p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT
            p.textSize = if (i == 4) 32f*d else 30f*d
            c.drawText(glyphs[i], centers[i], 54f*d, p)
        }
        val top = 103f*d
        val gapY = 22f*d
        val rowH = 64f*d
        val side = 16f*d
        for (ri in 0..4) {
            val y = top + ri*(rowH+gapY)
            val labels = rows[ri]
            val gap = if (ri == 4) 10f*d else 10f*d
            val widths = when (ri) {
                0 -> List(10) { (W-2*side-9*gap)/10 }
                1,2 -> List(11) { (W-2*side-10*gap)/11 }
                3 -> listOf(56f*d) + List(9) { (W-2*side-56f*d-56f*d-9*gap)/9 } + listOf(56f*d)
                else -> listOf(94f*d,60f*d,58f*d,(W-2*side-94f*d-60f*d-58f*d-58f*d-94f*d-5*gap),58f*d,94f*d)
            }
            var x = side
            for (i in labels.indices) {
                val ww = widths[i]
                val rr = RectF(x,y,x+ww,y+rowH)
                p.color = when {
                    ri == 3 && (i == 0 || i == 10) -> if (light()) 0xFFEAEAEA.toInt() else 0xFF191919.toInt()
                    ri == 4 && (i == 0 || i == 5) -> if (light()) 0xFFEAEAEA.toInt() else 0xFF191919.toInt()
                    else -> key()
                }
                c.drawRoundRect(rr, 11f*d, 11f*d, p)
                p.color = if (ri == 3 && i == 0) 0xFF3995FF.toInt() else ink()
                p.textAlign = Paint.Align.CENTER
                p.typeface = if (ri == 4 && i == 3) Typeface.DEFAULT else font()
                p.textSize = when { ri == 4 && i == 3 -> 22f*d; ri == 4 -> 28f*d; else -> 38f*d }
                val label = when {
                    ri == 3 && i == 0 -> "⇧"
                    ri == 3 && i == 10 -> "⌫"
                    ri == 4 && i == 0 -> "!#1"
                    ri == 4 && i == 1 -> "◎"
                    ri == 4 && i == 3 -> "Русский"
                    else -> if (shifted && ri in 1..3) labels[i].uppercase() else labels[i]
                }
                c.drawText(label, rr.centerX(), rr.centerY() - (p.ascent()+p.descent())/2, p)
                if (ri == 1 && i == 4) { p.textSize=13f*d; p.color=0xFF999999.toInt(); c.drawText("Ё",rr.right-8*d,rr.top+17*d,p) }
                if (ri == 3 && i == 7) { p.textSize=13f*d; p.color=0xFF999999.toInt(); c.drawText("Ь",rr.right-8*d,rr.top+17*d,p) }
                x += ww+gap
            }
        }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_UP) return true
        val d = resources.displayMetrics.density
        val y = e.y / d
        if (y < 88) {
            if (e.x > width*.86f) (context.getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
            invalidate(); return true
        }
        val top = 103f
        val rowH = 64f
        val gapY = 22f
        val ri = ((y-top)/(rowH+gapY)).toInt().coerceIn(0,4)
        val labels = rows[ri]
        val gap = 10f*d
        val side = 16f*d
        val widths = when(ri) {
            0 -> List(10) { (width-2*side-9*gap)/10 }
            1,2 -> List(11) { (width-2*side-10*gap)/11 }
            3 -> listOf(56f*d)+List(9){(width-2*side-56f*d-56f*d-9*gap)/9}+listOf(56f*d)
            else -> listOf(94f*d,60f*d,58f*d,(width-2*side-94f*d-60f*d-58f*d-58f*d-94f*d-5*gap),58f*d,94f*d)
        }
        var x = side
        for(i in labels.indices) {
            if(e.x >= x && e.x <= x+widths[i]) {
                when {
                    ri == 3 && i == 0 -> shifted = !shifted
                    ri == 3 && i == 10 -> service?.delete()
                    ri == 4 && i == 0 -> symbols = !symbols
                    ri == 4 && i == 1 -> (context.getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
                    ri == 4 && i == 3 -> service?.type(" ")
                    ri == 4 && i == 5 -> service?.enter()
                    ri == 4 && i == 2 -> service?.type(",")
                    ri == 4 && i == 4 -> service?.type(".")
                    else -> service?.type(if(shifted) labels[i].uppercase() else labels[i].lowercase())
                }
                invalidate(); return true
            }
            x += widths[i]+gap
        }
        return true
    }
}

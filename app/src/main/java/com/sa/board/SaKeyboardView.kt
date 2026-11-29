package com.sa.board

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager

class SaKeyboardView(context: Context) : View(context) {
    private var service: SaInputMethodService? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shifted = false
    private val prefs = context.getSharedPreferences("saboard", Context.MODE_PRIVATE)
    private val rows = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("Й","Ц","У","К","Е","Н","Г","Ш","Щ","З","Х"),
        listOf("Ф","Ы","В","А","П","Р","О","Л","Д","Ж","Э"),
        listOf("⇧","Я","Ч","С","М","И","Т","Ь","Б","Ю","⌫"),
        listOf("!#1","◎",",","Русский",".","↵")
    )
    private val rowTops = floatArrayOf(60f,103f,153f,203f,252f)
    fun setService(s: SaInputMethodService) { service = s }
    private fun light(): Boolean {
        return when(prefs.getString("theme","dark")) {
            "light" -> true
            "system" -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
            else -> false
        }
    }
    private fun bg() = if (light()) 0xFFF7F7F7.toInt() else 0xFF090909.toInt()
    private fun bar() = if (light()) 0xFFE5E5E5.toInt() else 0xFF252525.toInt()
    private fun key() = if (light()) 0xFFFFFFFF.toInt() else 0xFF2C2C2C.toInt()
    private fun ink() = if (light()) 0xFF171717.toInt() else 0xFFF5F5F5.toInt()
    private fun font(): Typeface {
        val file = java.io.File(context.filesDir, "keyboard-font.ttf")
        return try { if (file.exists()) Typeface.createFromFile(file) else Typeface.create("sans-serif", Typeface.NORMAL) }
        catch (_: Exception) { Typeface.DEFAULT }
    }
    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (resources.displayMetrics.density*294f).toInt())
    }
    private fun widths(row:Int, w:Float, d:Float):List<Float> {
        val side=8f*d; val gap=5f*d
        return when(row) {
            0 -> List(10){(w-2*side-9*gap)/10}
            1,2 -> List(11){(w-2*side-10*gap)/11}
            3 -> listOf(28f*d)+List(9){(w-2*side-56f*d-9*gap)/9}+listOf(28f*d)
            else -> listOf(47f*d,30f*d,29f*d,w-2*side-47f*d-30f*d-29f*d-29f*d-47f*d-5*gap,29f*d,47f*d)
        }
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val d=resources.displayMetrics.density
        val w=width.toFloat()
        c.drawColor(bg())
        p.color=bar(); c.drawRect(0f,0f,w,44f*d,p)
        val centers=floatArrayOf(w*.11f,w*.33f,w*.55f,w*.77f,w*.94f)
        for(i in 0..4) {
            if(i<4) { p.color=if(light()) 0xFFCCCCCC.toInt() else 0xFF505050.toInt(); c.drawCircle(centers[i],22f*d,16f*d,p) }
            p.color=ink(); p.textAlign=Paint.Align.CENTER; p.typeface=Typeface.DEFAULT
            p.textSize=if(i==4) 27f*d else 24f*d
            c.drawText(listOf("☻","▢","▦","⚙","⋮")[i],centers[i],28f*d,p)
        }
        for(ri in 0..4) {
            val top=rowTops[ri]*d; val h=32f*d; val gap=5f*d; val side=8f*d
            val ws=widths(ri,w,d); var x=side
            for(i in rows[ri].indices) {
                val r=RectF(x,top,x+ws[i],top+h)
                val special=(ri==3&&(i==0||i==10))||(ri==4&&(i==0||i==5))
                p.color=if(special) { if(light()) 0xFFEAEAEA.toInt() else 0xFF191919.toInt() } else key()
                c.drawRoundRect(r,6f*d,6f*d,p)
                p.color=if(ri==3&&i==0) 0xFF3995FF.toInt() else ink()
                p.textAlign=Paint.Align.CENTER
                p.typeface=if(ri==4&&i==3) Typeface.DEFAULT else font()
                p.textSize=when { ri==4&&i==3 -> 14f*d; ri==4 -> 19f*d; else -> 21f*d }
                val label=when {
                    ri==3&&i==0 -> "⇧"
                    ri==3&&i==10 -> "⌫"
                    ri==4&&i==0 -> "!#1"
                    ri==4&&i==1 -> "◎"
                    ri==4&&i==3 -> "Русский"
                    else -> if(shifted&&ri in 1..3) rows[ri][i].uppercase() else rows[ri][i]
                }
                c.drawText(label,r.centerX(),r.centerY()-(p.ascent()+p.descent())/2,p)
                if(ri==1&&i==4) { p.textSize=9f*d; p.color=0xFF999999.toInt(); c.drawText("Ё",r.right-4*d,r.top+9*d,p) }
                if(ri==3&&i==7) { p.textSize=9f*d; p.color=0xFF999999.toInt(); c.drawText("Ь",r.right-4*d,r.top+9*d,p) }
                x+=ws[i]+gap
            }
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        if(e.action!=MotionEvent.ACTION_UP) return true
        val d=resources.displayMetrics.density
        if(e.y<44f*d) {
            if(e.x>width*.86f) (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
            return true
        }
        val row=(0..4).minByOrNull { kotlin.math.abs(e.y/d-(rowTops[it]+16f)) } ?: 0
        val ws=widths(row,width.toFloat(),d); var x=8f*d
        for(i in rows[row].indices) {
            if(e.x>=x&&e.x<=x+ws[i]) {
                when {
                    row==3&&i==0 -> shifted=!shifted
                    row==3&&i==10 -> service?.delete()
                    row==4&&i==0 -> service?.type("?123")
                    row==4&&i==1 -> (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
                    row==4&&i==2 -> service?.type(",")
                    row==4&&i==3 -> service?.type(" ")
                    row==4&&i==4 -> service?.type(".")
                    row==4&&i==5 -> service?.enter()
                    else -> service?.type(if(shifted) rows[row][i].uppercase() else rows[row][i].lowercase())
                }
                if(shifted&&row in 1..3) shifted=false
                invalidate(); return true
            }
            x+=ws[i]+5f*d
        }
        return true
    }
}

package com.sa.board

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import kotlin.math.max
import kotlin.math.min

class SaKeyboardView(context: Context) : View(context) {
    private val prefs = context.getSharedPreferences("saboard", Context.MODE_PRIVATE)
    private var service: SaInputMethodService? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 22)
    private var shifted = false
    private var symbols = false
    private var activeKey = -1
    private var activeRow = -1
    private var popupScale = 0f
    private var popupAnimator: ValueAnimator? = null
    private var popupLabel = ""
    private var popupRect = RectF()
    private var lastTap = 0L

    private val letters = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("Й","Ц","У","К","Е","Н","Г","Ш","Щ","З","Х"),
        listOf("Ф","Ы","В","А","П","Р","О","Л","Д","Ж","Э"),
        listOf("⇧","Я","Ч","С","М","И","Т","Ь","Б","Ю","⌫"),
        listOf("!#1","◎",",","Русский",".","↵")
    )
    private val symbolRows = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("@","#","$","%","&","-","+","(",")","/","*"),
        listOf("*","\"","'",":",";","!","?","~","_","=","<"),
        listOf("⇧","[","]","{","}","\\","|","^","`",",","⌫"),
        listOf("ABC","◎",",","Русский",".","↵")
    )
    private val keyRects = Array(5) { mutableListOf<RectF>() }

    fun setService(value: SaInputMethodService) { service = value }

    private fun isLight(): Boolean = when (prefs.getString("theme", "dark")) {
        "light" -> true
        "system" -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
        else -> false
    }
    private fun colorBg() = if (isLight()) 0xFFF3F4F7.toInt() else 0xFF090A0C.toInt()
    private fun colorBar() = if (isLight()) 0xFFE4E6EB.toInt() else 0xFF242528.toInt()
    private fun colorKey() = if (isLight()) 0xFFFFFFFF.toInt() else 0xFF2C2D30.toInt()
    private fun colorSpecial() = if (isLight()) 0xFFE5E7EB.toInt() else 0xFF191A1D.toInt()
    private fun colorText() = if (isLight()) 0xFF191B20.toInt() else 0xFFF5F5F6.toInt()
    private fun font(): Typeface {
        val file = java.io.File(context.filesDir, "keyboard-font.ttf")
        return try { if (file.exists()) Typeface.createFromFile(file) else Typeface.create("sans-serif", Typeface.NORMAL) }
        catch (_: Exception) { Typeface.DEFAULT }
    }
    private fun rows() = if (symbols) symbolRows else letters
    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun keyboardWidth(): Float = (prefs.getInt("width", 100).coerceIn(80,100) / 100f) * width
    private fun keyboardHeightDp() = prefs.getInt("height", 294).coerceIn(230,360)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = dp(keyboardHeightDp().toFloat()).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    private fun makeRects(): Float {
        val d = resources.displayMetrics.density
        val w = keyboardWidth()
        val left = (width - w) / 2f
        val topBar = dp(44f)
        val bottomPad = dp(5f)
        val gapX = dp(5f)
        val gapY = dp(9f)
        val rowCount = 5
        val keyHeight = ((height - topBar - bottomPad - gapY * 4 - dp(14f)) / rowCount).coerceAtLeast(dp(29f))
        val rowWidths = listOf(
            List(10) { 1f },
            List(11) { 1f },
            List(11) { 1f },
            listOf(0.9f) + List(9) { 1f } + listOf(0.9f),
            listOf(1.42f,0.82f,0.82f,4.35f,0.82f,1.42f)
        )
        for (r in 0 until rowCount) {
            keyRects[r].clear()
            val weights = rowWidths[r]
            val total = weights.sum()
            val available = w - dp(16f) - gapX * (weights.size - 1)
            var x = left + dp(8f)
            val y = topBar + dp(8f) + r * (keyHeight + gapY)
            for (weight in weights) {
                val kw = available * weight / total
                keyRects[r].add(RectF(x, y, x + kw, y + keyHeight))
                x += kw + gapX
            }
        }
        return keyHeight
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(colorBg())
        val d = resources.displayMetrics.density
        val w = keyboardWidth()
        val left = (width - w) / 2f
        paint.color = colorBar()
        canvas.drawRoundRect(RectF(left, 0f, left + w, dp(44f)), dp(0f), dp(0f), paint)
        drawToolbar(canvas, left, w)
        makeRects()
        val active = rows()
        val textFace = font()
        for (r in 0..4) {
            for (i in active[r].indices) {
                val rect = keyRects[r][i]
                val isSpecial = (r == 3 && (i == 0 || i == 10)) || (r == 4 && (i == 0 || i == 5))
                paint.color = if (isSpecial) colorSpecial() else colorKey()
                canvas.drawRoundRect(rect, dp(7f), dp(7f), paint)
                if (r == activeRow && i == activeKey) {
                    paint.color = if (isLight()) 0xFFD8E9FF.toInt() else 0xFF41464F.toInt()
                    canvas.drawRoundRect(rect, dp(7f), dp(7f), paint)
                }
                val label = when {
                    r == 3 && i == 0 -> "⇧"
                    r == 3 && i == 10 -> ""
                    r == 4 && i == 0 -> if (symbols) "ABC" else "!#1"
                    r == 4 && i == 1 -> ""
                    r == 4 && i == 3 -> "Русский"
                    r == 4 && i == 5 -> ""
                    else -> if (shifted && r in 1..3) active[r][i].uppercase() else active[r][i]
                }
                paint.color = if (r == 3 && i == 0) 0xFF3995FF.toInt() else colorText()
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = if (r == 4 && i == 3) Typeface.create("sans-serif", Typeface.NORMAL) else textFace
                paint.textSize = dp(when {
                    r == 0 -> 26f
                    r == 4 && i == 3 -> 18f
                    r == 4 -> 22f
                    else -> 27f
                })
                if (label.isNotEmpty()) canvas.drawText(label, rect.centerX(), rect.centerY() - (paint.ascent() + paint.descent()) / 2f, paint)
                if (r == 1 && i == 4 && !symbols) {
                    paint.textSize = dp(10f); paint.color = 0xFF9A9DA3.toInt()
                    canvas.drawText("Ё", rect.right - dp(7f), rect.top + dp(12f), paint)
                }
                if (r == 3 && i == 7 && !symbols) {
                    paint.textSize = dp(10f); paint.color = 0xFF9A9DA3.toInt()
                    canvas.drawText("Ь", rect.right - dp(7f), rect.top + dp(12f), paint)
                }
                if (r == 3 && i == 10) drawBackspace(canvas, rect)
                if (r == 4 && i == 1) drawGlobe(canvas, rect)
                if (r == 4 && i == 5) drawEnter(canvas, rect)
            }
        }
        if (popupScale > 0f && popupLabel.isNotEmpty()) drawPopup(canvas, d)
    }

    private fun drawToolbar(c: Canvas, left: Float, w: Float) {
        val d = resources.displayMetrics.density
        val centers = floatArrayOf(left+w*.11f,left+w*.33f,left+w*.55f,left+w*.77f,left+w*.94f)
        for (i in 0..3) {
            paint.color = if (isLight()) 0xFFCBCDD2.toInt() else 0xFF505155.toInt()
            c.drawCircle(centers[i], dp(22f), dp(16f), paint)
            paint.color = colorText()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            val path = Path()
            when(i) {
                0 -> { c.drawCircle(centers[i],dp(22f),dp(8f),paint); c.drawCircle(centers[i]-dp(3f),dp(20f),dp(1f),paint); c.drawCircle(centers[i]+dp(3f),dp(20f),dp(1f),paint); path.moveTo(centers[i]-dp(4f),dp(25f)); path.quadTo(centers[i],dp(29f),centers[i]+dp(4f),dp(25f)); c.drawPath(path,paint) }
                1 -> { val r=RectF(centers[i]-dp(7f),dp(14f),centers[i]+dp(7f),dp(30f)); c.drawRoundRect(r,dp(2f),dp(2f),paint) }
                2 -> { for(a in 0..3) for(b in 0..3) c.drawRect(centers[i]-dp(8f)+a*dp(5f),dp(14f)+b*dp(5f),centers[i]-dp(5f)+a*dp(5f),dp(17f)+b*dp(5f),paint) }
                3 -> { c.drawCircle(centers[i],dp(22f),dp(7f),paint); for(a in 0..7) { val ang=Math.PI*a/4; val x=centers[i]+kotlin.math.cos(ang).toFloat()*dp(11f); val y=dp(22f)+kotlin.math.sin(ang).toFloat()*dp(11f); c.drawLine(centers[i]+kotlin.math.cos(ang).toFloat()*dp(8f),dp(22f)+kotlin.math.sin(ang).toFloat()*dp(8f),x,y,paint) } }
            }
            c.drawPath(path,paint)
            paint.style = Paint.Style.FILL
        }
        paint.color = colorText()
        for (i in -1..1) c.drawCircle(centers[4],dp(22f)+i*dp(7f),dp(1.7f),paint)
    }

    private fun drawBackspace(c:Canvas,r:RectF) {
        paint.color=colorText(); paint.style=Paint.Style.STROKE; paint.strokeWidth=dp(2f); paint.strokeJoin=Paint.Join.ROUND
        val p=Path().apply { moveTo(r.centerX()+dp(9f),r.centerY()-dp(8f)); lineTo(r.centerX()-dp(1f),r.centerY()-dp(8f)); lineTo(r.centerX()-dp(10f),r.centerY()); lineTo(r.centerX()-dp(1f),r.centerY()+dp(8f)); lineTo(r.centerX()+dp(9f),r.centerY()+dp(8f)); close() }
        c.drawPath(p,paint); c.drawLine(r.centerX()-dp(1f),r.centerY()-dp(3f),r.centerX()+dp(5f),r.centerY()+dp(3f),paint); c.drawLine(r.centerX()+dp(5f),r.centerY()-dp(3f),r.centerX()-dp(1f),r.centerY()+dp(3f),paint); paint.style=Paint.Style.FILL
    }
    private fun drawGlobe(c:Canvas,r:RectF) {
        paint.color=colorText(); paint.style=Paint.Style.STROKE; paint.strokeWidth=dp(1.8f)
        c.drawCircle(r.centerX(),r.centerY(),dp(9f),paint)
        c.drawOval(RectF(r.centerX()-dp(4f),r.centerY()-dp(9f),r.centerX()+dp(4f),r.centerY()+dp(9f)),paint)
        c.drawLine(r.centerX()-dp(8f),r.centerY(),r.centerX()+dp(8f),r.centerY(),paint)
        paint.style=Paint.Style.FILL
    }
    private fun drawEnter(c:Canvas,r:RectF) {
        paint.color=colorText(); paint.style=Paint.Style.STROKE; paint.strokeWidth=dp(2f); paint.strokeCap=Paint.Cap.ROUND
        val p=Path().apply { moveTo(r.centerX()+dp(7f),r.centerY()-dp(7f)); lineTo(r.centerX()+dp(7f),r.centerY()+dp(4f)); lineTo(r.centerX()-dp(7f),r.centerY()+dp(4f)); moveTo(r.centerX()-dp(2f),r.centerY()-dp(1f)); lineTo(r.centerX()-dp(7f),r.centerY()+dp(4f)); lineTo(r.centerX()-dp(2f),r.centerY()+dp(9f)) }
        c.drawPath(p,paint); paint.style=Paint.Style.FILL
    }
    private fun drawPopup(c:Canvas,d:Float) {
        val r=RectF(popupRect.left+dp(2f),popupRect.top-dp(42f),popupRect.right-dp(2f),popupRect.top+dp(3f))
        val cx=r.centerX(); val cy=r.centerY()
        c.save(); c.scale(popupScale,popupScale,cx,cy)
        paint.color=if(isLight()) 0xFFFFFFFF.toInt() else 0xFF45474C.toInt()
        c.drawRoundRect(r,dp(12f),dp(12f),paint)
        paint.color=colorText(); paint.textAlign=Paint.Align.CENTER; paint.typeface=font(); paint.textSize=dp(28f)
        c.drawText(popupLabel,cx,cy-(paint.ascent()+paint.descent())/2f,paint)
        c.restore()
    }
    private fun showPopup(row:Int,index:Int) {
        if(row !in 0..3 || index !in rows()[row].indices) return
        popupLabel=if(shifted) rows()[row][index].uppercase() else rows()[row][index]
        popupRect=keyRects[row][index]
        popupAnimator?.cancel()
        popupAnimator=ValueAnimator.ofFloat(0f,1f).apply { duration=105; addUpdateListener { popupScale=it.animatedValue as Float; invalidate() }; start() }
    }
    private fun playClick() {
        if (!prefs.getBoolean("sound",true)) return
        val now=SystemClock.elapsedRealtime()
        if(now-lastTap<25) return
        lastTap=now
        try { tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 28) } catch (_:Exception) {}
    }
    override fun onTouchEvent(event:MotionEvent):Boolean {
        val x=event.x; val y=event.y
        when(event.action) {
            MotionEvent.ACTION_DOWN -> {
                makeRects()
                if(y>dp(44f)) {
                    for(r in 0..4) for(i in keyRects[r].indices) if(keyRects[r][i].contains(x,y)) {
                        activeRow=r; activeKey=i; showPopup(r,i); playClick(); invalidate(); return true
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val r=activeRow; val i=activeKey
                activeRow=-1; activeKey=-1; popupScale=0f
                if(r>=0&&i>=0&&r in 0..4&&i in keyRects[r].indices&&keyRects[r][i].contains(x,y)) handleKey(r,i)
                else if(y<dp(44f)) handleToolbar(x)
                invalidate(); return true
            }
            MotionEvent.ACTION_CANCEL -> { activeRow=-1; activeKey=-1; popupScale=0f; invalidate(); return true }
        }
        return true
    }
    private fun handleToolbar(x:Float) {
        val left=(width-keyboardWidth())/2f; val rel=(x-left)/keyboardWidth()
        when {
            rel>.86f -> (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
            rel>.65f -> context.startActivity(Intent(context,SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            rel>.43f -> { val ic=service?.currentInputConnection; ic?.performContextMenuAction(android.R.id.paste) }
            rel>.21f -> service?.requestShowSelf(0)
            else -> service?.type("☺")
        }
    }
    private fun handleKey(r:Int,i:Int) {
        val list=rows()
        when {
            r==3&&i==0 -> shifted=!shifted
            r==3&&i==10 -> service?.delete()
            r==4&&i==0 -> symbols=!symbols
            r==4&&i==1 -> (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
            r==4&&i==2 -> service?.type(",")
            r==4&&i==3 -> service?.type(" ")
            r==4&&i==4 -> service?.type(".")
            r==4&&i==5 -> service?.enter()
            else -> service?.type(if(shifted) list[r][i].uppercase() else list[r][i].lowercase())
        }
        if(shifted&&r in 1..3) shifted=false
        invalidate()
    }
    override fun onDetachedFromWindow() { popupAnimator?.cancel(); tone.release(); super.onDetachedFromWindow() }
}

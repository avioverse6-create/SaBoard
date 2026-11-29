package com.sa.board

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.slider.Slider
import com.google.android.material.materialswitch.MaterialSwitch
import java.io.File

class SettingsActivity : Activity() {
    private val requestFont = 41
    private lateinit var fontStatus: TextView
    private lateinit var widthValue: TextView
    private lateinit var heightValue: TextView
    private val prefs by lazy { getSharedPreferences("saboard", MODE_PRIVATE) }
    private val accent = Color.rgb(190, 210, 255)
    private val page = Color.rgb(18, 19, 22)
    private val card = Color.rgb(29, 31, 36)
    private val primary = Color.rgb(241, 243, 249)
    private val secondary = Color.rgb(178, 183, 194)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun label(value: String, size: Float, color: Int = primary) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private fun card(title: String, subtitle: String? = null): Pair<MaterialCardView, LinearLayout> {
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(16)) }
        inner.addView(label(title, 17f))
        if (subtitle != null) inner.addView(label(subtitle, 13f, secondary).apply { setPadding(0, dp(4), 0, dp(8)) })
        val c = MaterialCardView(this).apply {
            radius = dp(22).toFloat(); cardElevation = 0f; setCardBackgroundColor(card)
            strokeWidth = dp(1); setStrokeColor(Color.rgb(49, 52, 59))
            addView(inner)
        }
        return c to inner
    }
    private fun addCard(root: LinearLayout, pair: Pair<MaterialCardView, LinearLayout>) {
        root.addView(pair.first, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) })
    }
    private fun button(text: String, onClick: () -> Unit) = MaterialButton(this).apply {
        this.text = text; isAllCaps = false; cornerRadius = dp(18); setOnClickListener { onClick() }
    }
    private fun section(root: LinearLayout, title: String) {
        root.addView(label(title, 13f, secondary).apply { letterSpacing = .08f; setPadding(dp(4), dp(12), 0, dp(10)) })
    }
    private fun settingSlider(container: LinearLayout, title: String, min: Float, max: Float, current: Int, suffix: String, onChange: (Int) -> Unit): Pair<Slider,TextView> {
        val value = label("$current$suffix", 14f, accent)
        val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        line.addView(label(title, 15f), LinearLayout.LayoutParams(0, -2, 1f)); line.addView(value)
        container.addView(line)
        val slider = Slider(this).apply { valueFrom=min; valueTo=max; stepSize=1f; this.value=current.toFloat() }
        slider.addOnChangeListener { _, v, fromUser -> if(fromUser) { value.text = "${v.toInt()}$suffix"; onChange(v.toInt()) } }
        container.addView(slider, LinearLayout.LayoutParams(-1, dp(42)))
        return slider to value
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = page
        window.navigationBarColor = page
        window.decorView.systemUiVisibility = 0
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(20)); setBackgroundColor(page) }
        root.addView(label("SaBoard", 30f).apply { typeface = Typeface.create("sans-serif", Typeface.BOLD) })
        root.addView(label("Настройки клавиатуры", 14f, secondary).apply { setPadding(0, dp(3), 0, dp(20)) })

        section(root, "ВНЕШНИЙ ВИД")
        val themeCard = card("Тема", "Выбери оформление самой клавиатуры")
        listOf("dark" to "Тёмная", "light" to "Светлая", "system" to "Системная").forEach { (key,title) ->
            themeCard.second.addView(button(title) {
                prefs.edit().putString("theme", key).apply()
                Toast.makeText(this, "Тема применится при следующем открытии клавиатуры", Toast.LENGTH_SHORT).show()
            }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) })
        }
        addCard(root, themeCard)

        val sizeCard = card("Размер и ширина", "Подстрой клавиатуру под экран телефона")
        val width = settingSlider(sizeCard.second, "Ширина", 80f, 100f, prefs.getInt("width",100), "%") {
            prefs.edit().putInt("width",it).apply()
        }
        val height = settingSlider(sizeCard.second, "Высота", 230f, 360f, prefs.getInt("height",294), " dp") {
            prefs.edit().putInt("height",it).apply()
        }
        widthValue = width.second; heightValue = height.second
        addCard(root, sizeCard)

        section(root, "ЗВУК И ОТКЛИК")
        val soundCard = card("Звук клавиш", "Тихий оригинальный щелчок при нажатии")
        val soundSwitch = MaterialSwitch(this).apply {
            text = "Звук нажатия"; textSize = 15f; setTextColor(primary)
            isChecked = prefs.getBoolean("sound",true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("sound",checked).apply() }
        }
        soundCard.second.addView(soundSwitch, LinearLayout.LayoutParams(-1, dp(48)))
        addCard(root, soundCard)

        section(root, "ШРИФТ")
        val fontCard = card("Шрифт клавиш", "Импортируй свой файл TTF или OTF")
        fontStatus = label(if(File(filesDir,"keyboard-font.ttf").exists()) "Пользовательский шрифт активен" else "Стандартный шрифт", 13f, secondary)
        fontCard.second.addView(fontStatus)
        fontCard.second.addView(button("Выбрать файл шрифта") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE) }
            startActivityForResult(intent, requestFont)
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })
        fontCard.second.addView(button("Сбросить шрифт") {
            File(filesDir,"keyboard-font.ttf").delete()
            fontStatus.text = "Стандартный шрифт"
            Toast.makeText(this,"Шрифт сброшен",Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(6) })
        addCard(root, fontCard)

        section(root, "НАСТРОЙКА")
        val enableCard = card("Подключение SaBoard", "Включи клавиатуру в настройках Android, затем выбери её способом ввода")
        enableCard.second.addView(button("Открыть настройки клавиатур") {
            startActivity(Intent("android.settings.INPUT_METHOD_SETTINGS"))
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })
        addCard(root, enableCard)

        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestFont && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.openInputStream(uri)?.use { input ->
                    File(filesDir,"keyboard-font.ttf").outputStream().use { output -> input.copyTo(output) }
                }
                fontStatus.text = "Пользовательский шрифт активен"
                Toast.makeText(this,"Шрифт импортирован",Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this,"Не удалось открыть этот файл",Toast.LENGTH_LONG).show()
            }
        }
    }
}

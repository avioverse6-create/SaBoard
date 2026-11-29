package com.sa.board

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

class SettingsActivity : Activity() {
    private val requestFont = 41
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("saboard", MODE_PRIVATE) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,32,24,24); setBackgroundColor(0xFF101010.toInt()) }
        fun text(s:String, size:Float=18f) = TextView(this).apply { text=s; textSize=size; setTextColor(0xFFFFFFFF.toInt()); setPadding(0,12,0,12) }
        root.addView(text("SaBoard",28f))
        root.addView(text("Внешний вид",20f))
        root.addView(text("Тема"))
        listOf("dark" to "Тёмная","light" to "Светлая","system" to "Как в системе").forEach { (v,label) ->
            root.addView(Button(this).apply { this.text=label; setOnClickListener { prefs.edit().putString("theme",v).apply(); Toast.makeText(this@SettingsActivity,"Тема сохранена",Toast.LENGTH_SHORT).show() } })
        }
        root.addView(text("Шрифт клавиатуры",20f))
        status = text(if(File(filesDir,"keyboard-font.ttf").exists()) "Загружен пользовательский шрифт" else "Используется системный шрифт",14f)
        root.addView(status)
        root.addView(Button(this).apply { this.text="Импортировать TTF / OTF"; setOnClickListener {
            val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="font/*"; addCategory(Intent.CATEGORY_OPENABLE) }
            startActivityForResult(i,requestFont)
        } })
        root.addView(Button(this).apply { this.text="Сбросить шрифт"; setOnClickListener { File(filesDir,"keyboard-font.ttf").delete(); status.text="Используется системный шрифт" } })
        root.addView(text("Подключение клавиатуры",20f))
        root.addView(Button(this).apply { this.text="Выбрать SaBoard"; setOnClickListener { startActivity(Intent("android.settings.INPUT_METHOD_SETTINGS")) } })
        root.addView(text("После выбора SaBoard переключи на неё через системный выбор клавиатуры. Изменения темы и шрифта применяются при следующем открытии клавиатуры.",14f))
        setContentView(root)
    }
    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==requestFont && resultCode==RESULT_OK) {
            val uri:Uri=data?.data ?: return
            try {
                contentResolver.openInputStream(uri)?.use { input -> File(filesDir,"keyboard-font.ttf").outputStream().use { input.copyTo(it) } }
                status.text="Пользовательский шрифт загружен"
                Toast.makeText(this,"Шрифт импортирован",Toast.LENGTH_SHORT).show()
            } catch(e:Exception) { Toast.makeText(this,"Не удалось открыть файл шрифта",Toast.LENGTH_LONG).show() }
        }
    }
}

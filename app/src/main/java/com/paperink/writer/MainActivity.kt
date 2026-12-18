package com.paperink.writer

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private data class NoteEntry(val id: Long, var text: String, var updatedAt: Long)
private data class PaperPalette(val name: String, val paper: Int, val ink: Int, val accent: Int)

class MainActivity : Activity() {
    private val palettes = listOf(
        PaperPalette("Ivory", Color.rgb(246, 241, 224), Color.rgb(56, 52, 43), Color.rgb(132, 143, 122)),
        PaperPalette("Sky", Color.rgb(226, 239, 243), Color.rgb(44, 56, 61), Color.rgb(89, 139, 166)),
        PaperPalette("Sage", Color.rgb(232, 235, 218), Color.rgb(53, 61, 48), Color.rgb(115, 137, 105)),
        PaperPalette("Night", Color.rgb(42, 42, 39), Color.rgb(236, 229, 211), Color.rgb(178, 158, 117))
    )
    private val capsuleColors = listOf(
        Color.rgb(93, 135, 139), Color.rgb(123, 151, 132), Color.rgb(145, 112, 126),
        Color.rgb(165, 125, 83), Color.rgb(63, 67, 69)
    )
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var root: LinearLayout
    private lateinit var editor: EditText
    private lateinit var paperSurface: PaperSurface
    private lateinit var railView: TypewriterRail
    private lateinit var counterView: TextView
    private val notes = mutableListOf<NoteEntry>()
    private var currentNoteId = 0L
    private var paletteIndex = 0
    private var capsuleIndex = 0
    private var lampOn = false
    private var soundOn = true
    private var lastClickAt = 0L
    private var tone: ToneGenerator? = null
    private var restoringText = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(238, 232, 218)
        window.navigationBarColor = Color.rgb(238, 232, 218)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        prefs = getSharedPreferences("paper_ink_notes", Context.MODE_PRIVATE)
        loadNotes()
        buildScreen()
        if (notes.isEmpty()) createNote() else openNote(notes.maxByOrNull { it.updatedAt } ?: notes.first())
        tone = try { ToneGenerator(AudioManager.STREAM_SYSTEM, 15) } catch (_: Exception) { null }
        applyPalette()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.rgb(238, 232, 218))
        }
        setContentView(root)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundColor(Color.rgb(238, 232, 218))
        }
        header.addView(makePill("الملاحظات") { showNotes() }, LinearLayout.LayoutParams(dp(92), dp(38)))
        val brand = TextView(this).apply {
            text = "PAPER  /  INK"
            textSize = 18f
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(Color.rgb(43, 43, 38))
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(makePill("Studio") { showStudio() }, LinearLayout.LayoutParams(dp(86), dp(38)))
        root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))

        val topLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
        }
        val boxLabel = TextView(this).apply {
            text = "▣  Box"
            textSize = 13f
            setTextColor(Color.rgb(91, 91, 82))
        }
        topLine.addView(boxLabel, LinearLayout.LayoutParams(0, dp(36), 1f))
        counterView = TextView(this).apply {
            text = "0 / 3 000"
            textSize = 11f
            letterSpacing = 0.04f
            setTextColor(Color.rgb(105, 105, 96))
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        }
        topLine.addView(counterView)
        root.addView(topLine, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)))

        val stage = FrameLayout(this)
        root.addView(stage, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        paperSurface = PaperSurface(this)
        stage.addView(paperSurface, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        editor = EditText(this).apply {
            textSize = 19f
            typeface = Typeface.create("serif", Typeface.NORMAL)
            gravity = Gravity.START or Gravity.BOTTOM
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            setTextColor(palettes[paletteIndex].ink)
            setHintTextColor(Color.argb(115, 85, 83, 72))
            hint = "اكتب رسالتك هنا...\n\nDear June,\nA little room for wonder.\nSlow down. Find your next sentence."
            setPadding(dp(26), dp(30), dp(26), dp(132))
            setBackgroundColor(Color.TRANSPARENT)
            filters = arrayOf(InputFilter.LengthFilter(3000))
            isVerticalScrollBarEnabled = false
            includeFontPadding = true
        }
        stage.addView(editor, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        railView = TypewriterRail(this)
        val railParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(126), Gravity.BOTTOM)
        railParams.bottomMargin = dp(2)
        stage.addView(railView, railParams)

        val footerScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.rgb(238, 232, 218))
        }
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
        }
        footer.addView(makePill("الورق") { showPaperPicker() })
        footer.addView(space(6))
        footer.addView(makePill("الكبسولة") { showCapsulePicker() })
        footer.addView(space(6))
        footer.addView(makePill("الحبر") { showInkPicker() })
        footer.addView(space(6))
        footer.addView(makePill("المصباح") { toggleLamp() })
        footer.addView(space(6))
        footer.addView(makePill("مشاركة") { shareNote() })
        footer.addView(space(6))
        footer.addView(makePill("جديد +") { createNote() })
        footerScroll.addView(footer)
        root.addView(footerScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)))

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!restoringText) saveCurrentNote(s?.toString().orEmpty())
                updateCounter(s?.length ?: 0)
                railView.progress = ((s?.length ?: 0) % 120) / 120f
                railView.invalidate()
                if (soundOn && count > 0 && s != null) playKeyClick()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        updateCounter(0)
    }

    private fun space(width: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(width), 1)
    }

    private fun makePill(label: String, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(54, 55, 49))
            setPadding(dp(12), 0, dp(12), 0)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.rgb(248, 245, 235))
                setStroke(dp(1), Color.rgb(218, 212, 198))
            }
            setOnClickListener { action() }
        }
    }

    private fun updateCounter(length: Int) {
        if (::counterView.isInitialized) counterView.text = "$length / 3 000"
    }

    private fun loadNotes() {
        notes.clear()
        val raw = prefs.getString("notes_json", "[]") ?: "[]"
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                notes.add(NoteEntry(
                    obj.optLong("id", System.currentTimeMillis() + i),
                    obj.optString("text", ""),
                    obj.optLong("updatedAt", System.currentTimeMillis())
                ))
            }
        } catch (_: Exception) { notes.clear() }
    }

    private fun persistNotes() {
        val array = JSONArray()
        notes.forEach { note ->
            array.put(JSONObject().apply {
                put("id", note.id)
                put("text", note.text)
                put("updatedAt", note.updatedAt)
            })
        }
        prefs.edit().putString("notes_json", array.toString()).apply()
    }

    private fun saveCurrentNote(text: String) {
        val note = notes.firstOrNull { it.id == currentNoteId } ?: return
        note.text = text
        note.updatedAt = System.currentTimeMillis()
        persistNotes()
    }

    private fun createNote() {
        val entry = NoteEntry(System.currentTimeMillis(), "", System.currentTimeMillis())
        notes.add(entry)
        currentNoteId = entry.id
        restoringText = true
        if (::editor.isInitialized) editor.setText("")
        restoringText = false
        updateCounter(0)
        persistNotes()
    }

    private fun openNote(note: NoteEntry) {
        currentNoteId = note.id
        restoringText = true
        editor.setText(note.text)
        editor.setSelection(editor.text.length)
        restoringText = false
        updateCounter(note.text.length)
        railView.progress = (note.text.length % 120) / 120f
        railView.invalidate()
    }

    private fun showNotes() {
        if (notes.isEmpty()) createNote()
        val ordered = notes.sortedByDescending { it.updatedAt }
        val labels = ordered.mapIndexed { index, note ->
            val title = note.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(30) ?: "ملاحظة بلا عنوان"
            val date = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(Date(note.updatedAt))
            "${index + 1}.  $title\n$date"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("دفتر الملاحظات")
            .setItems(labels) { _, which -> openNote(ordered[which]) }
            .setPositiveButton("ملاحظة جديدة") { _, _ -> createNote() }
            .setNeutralButton("حذف الحالية") { _, _ ->
                notes.removeAll { it.id == currentNoteId }
                persistNotes()
                if (notes.isEmpty()) createNote() else openNote(notes.maxByOrNull { it.updatedAt }!!)
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun showStudio() {
        val choices = arrayOf("اختيار الورق", "شكل الكبسولة", "لون الحبر", "المصباح", "صوت المفاتيح")
        AlertDialog.Builder(this).setTitle("Studio  ·  التخصيص")
            .setItems(choices) { _, which ->
                when (which) {
                    0 -> showPaperPicker()
                    1 -> showCapsulePicker()
                    2 -> showInkPicker()
                    3 -> toggleLamp()
                    4 -> {
                        soundOn = !soundOn
                        toast(if (soundOn) "تم تشغيل صوت المفاتيح" else "تم كتم صوت المفاتيح")
                    }
                }
            }.setNegativeButton("تم", null).show()
    }

    private fun showPaperPicker() {
        AlertDialog.Builder(this).setTitle("نوع الورق")
            .setSingleChoiceItems(palettes.map { it.name }.toTypedArray(), paletteIndex) { dialog, which ->
                paletteIndex = which
                applyPalette()
                dialog.dismiss()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun showInkPicker() {
        val options = arrayOf("حبر داكن", "حبر أزرق", "حبر بني", "حبر أخضر")
        val values = intArrayOf(
            Color.rgb(56, 52, 43), Color.rgb(52, 79, 119),
            Color.rgb(111, 73, 48), Color.rgb(67, 91, 68)
        )
        AlertDialog.Builder(this).setTitle("لون الحبر").setItems(options) { _, which ->
            editor.setTextColor(values[which])
            paperSurface.inkColor = values[which]
            paperSurface.invalidate()
        }.setNegativeButton("إلغاء", null).show()
    }

    private fun showCapsulePicker() {
        val names = arrayOf("Sea glass", "Sage", "Rose", "Leather", "Meteor")
        AlertDialog.Builder(this).setTitle("الكبسولة")
            .setSingleChoiceItems(names, capsuleIndex) { dialog, which ->
                capsuleIndex = which
                railView.capsuleColor = capsuleColors[which]
                railView.invalidate()
                dialog.dismiss()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun applyPalette() {
        if (!::paperSurface.isInitialized || !::editor.isInitialized) return
        val selected = palettes[paletteIndex]
        paperSurface.paperColor = selected.paper
        paperSurface.inkColor = selected.ink
        paperSurface.accentColor = selected.accent
        editor.setTextColor(selected.ink)
        root.setBackgroundColor(if (paletteIndex == 3) Color.rgb(35, 35, 33) else Color.rgb(238, 232, 218))
        paperSurface.invalidate()
        railView.invalidate()
        val dark = paletteIndex == 3
        window.statusBarColor = if (dark) Color.rgb(35, 35, 33) else Color.rgb(238, 232, 218)
        window.navigationBarColor = if (dark) Color.rgb(35, 35, 33) else Color.rgb(238, 232, 218)
        window.decorView.systemUiVisibility = if (dark) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    private fun toggleLamp() {
        lampOn = !lampOn
        railView.lampOn = lampOn
        railView.invalidate()
        toast(if (lampOn) "المصباح يعمل" else "تم إطفاء المصباح")
    }

    private fun playKeyClick() {
        val now = System.currentTimeMillis()
        if (now - lastClickAt < 65L) return
        lastClickAt = now
        try { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 18) } catch (_: Exception) { }
    }

    private fun shareNote() {
        val body = editor.text?.toString().orEmpty()
        if (body.isBlank()) {
            toast("اكتب شيئاً قبل المشاركة")
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Paper & Ink")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        startActivity(Intent.createChooser(send, "مشاركة الملاحظة"))
    }

    private fun toast(message: String) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun onPause() {
        if (::editor.isInitialized) saveCurrentNote(editor.text?.toString().orEmpty())
        super.onPause()
    }

    override fun onDestroy() {
        try { tone?.release() } catch (_: Exception) { }
        tone = null
        super.onDestroy()
    }
}

private class PaperSurface(context: Context) : View(context) {
    var paperColor: Int = Color.rgb(246, 241, 224)
    var inkColor: Int = Color.rgb(56, 52, 43)
    var accentColor: Int = Color.rgb(132, 143, 122)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val speckles = (0 until 180).map { i ->
        Pair(((i * 73) % 997) / 997f, ((i * 191 + 47) % 991) / 991f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, w, h, lighten(paperColor, 0.035f), paperColor, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        paint.color = Color.argb(22, 110, 96, 67)
        speckles.forEachIndexed { index, point ->
            val radius = if (index % 5 == 0) 1.35f else 0.65f
            canvas.drawCircle(point.first * w, point.second * h, radius, paint)
        }

        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, dp(28).toFloat(), 0f,
                Color.argb(45, 78, 68, 49), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, dp(28).toFloat(), h, edge)
        edge.shader = LinearGradient(w, 0f, w - dp(28), 0f,
            Color.argb(36, 78, 68, 49), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(w - dp(28), 0f, w, h, edge)

        paint.color = Color.argb(24, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1).toFloat()
        canvas.drawRect(dp(10).toFloat(), dp(10).toFloat(), w - dp(10), h - dp(10), paint)
        paint.style = Paint.Style.FILL
    }

    private fun lighten(color: Int, amount: Float): Int = Color.rgb(
        min(255, (Color.red(color) + (255 - Color.red(color)) * amount).toInt()),
        min(255, (Color.green(color) + (255 - Color.green(color)) * amount).toInt()),
        min(255, (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt())
    )
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

private class TypewriterRail(context: Context) : View(context) {
    var progress = 0f
    var capsuleColor = Color.rgb(93, 135, 139)
    var lampOn = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val y = h * 0.70f
        val capsuleX = w * 0.5f + (progress - 0.5f) * min(w * 0.18f, 100f * d)
        val railHeight = 8f * d

        if (lampOn) {
            paint.shader = RadialGradient(capsuleX, y - 36f * d, 155f * d,
                intArrayOf(Color.argb(105, 255, 224, 157), Color.argb(30, 255, 224, 157), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(capsuleX, y - 36f * d, 155f * d, paint)
            paint.shader = null
            val beam = Path().apply {
                moveTo(capsuleX - 5f * d, y - 5f * d)
                lineTo(capsuleX - 105f * d, y - 124f * d)
                lineTo(capsuleX + 105f * d, y - 124f * d)
                close()
            }
            paint.color = Color.argb(15, 255, 236, 190)
            canvas.drawPath(beam, paint)
        }

        paint.shader = LinearGradient(0f, y, w, y,
            intArrayOf(Color.rgb(45, 48, 46), Color.rgb(172, 174, 163),
                Color.rgb(61, 64, 61), Color.rgb(32, 35, 34)), null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, y - railHeight / 2, w, y + railHeight / 2),
            railHeight / 2, railHeight / 2, paint)
        paint.shader = null
        paint.color = Color.rgb(36, 40, 39)
        canvas.drawRoundRect(RectF(0f, y - 12f * d, 8f * d, y + 12f * d), 3f * d, 3f * d, paint)
        canvas.drawRoundRect(RectF(w - 8f * d, y - 12f * d, w, y + 12f * d), 3f * d, 3f * d, paint)

        val capsule = RectF(capsuleX - 43f * d, y - 17f * d, capsuleX + 43f * d, y + 17f * d)
        paint.setShadowLayer(5f * d, 0f, 3f * d, Color.argb(90, 0, 0, 0))
        paint.color = Color.rgb(34, 43, 42)
        canvas.drawRoundRect(RectF(capsule.left - 3f * d, capsule.top - 3f * d,
            capsule.right + 3f * d, capsule.bottom + 3f * d), 18f * d, 18f * d, paint)
        paint.clearShadowLayer()
        paint.shader = LinearGradient(capsule.left, capsule.top, capsule.right, capsule.bottom,
            intArrayOf(lighten(capsuleColor, 0.25f), capsuleColor, darken(capsuleColor, 0.22f)),
            null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(capsule, 17f * d, 17f * d, paint)
        paint.shader = null
        paint.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(RectF(capsule.left + 10f * d, capsule.top + 4f * d,
            capsule.right - 12f * d, capsule.top + 9f * d), 4f * d, 4f * d, paint)

        val leds = intArrayOf(Color.rgb(107, 190, 117), Color.rgb(225, 178, 90), Color.rgb(107, 121, 116))
        for (i in 0..2) {
            paint.color = leds[i]
            canvas.drawCircle(capsule.left + (15 + i * 12) * d, y + 1f * d, 2.5f * d, paint)
        }
        paint.color = Color.rgb(48, 51, 49)
        canvas.drawRoundRect(RectF(capsuleX - 3f * d, y - 31f * d, capsuleX + 3f * d, y - 18f * d),
            2f * d, 2f * d, paint)
        canvas.drawRoundRect(RectF(capsuleX - 9f * d, y - 34f * d, capsuleX + 9f * d, y - 30f * d),
            2f * d, 2f * d, paint)
    }

    private fun lighten(c: Int, v: Float) = Color.rgb(
        min(255, (Color.red(c) + (255 - Color.red(c)) * v).toInt()),
        min(255, (Color.green(c) + (255 - Color.green(c)) * v).toInt()),
        min(255, (Color.blue(c) + (255 - Color.blue(c)) * v).toInt())
    )
    private fun darken(c: Int, v: Float) = Color.rgb(
        max(0, (Color.red(c) * (1f - v)).toInt()),
        max(0, (Color.green(c) * (1f - v)).toInt()),
        max(0, (Color.blue(c) * (1f - v)).toInt())
    )
}

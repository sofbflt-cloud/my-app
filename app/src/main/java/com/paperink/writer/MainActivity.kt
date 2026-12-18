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
import android.graphics.pdf.PdfDocument
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextPaint
import android.text.TextWatcher
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private data class PaperStyle(val name: String, val color: Int, val ink: Int, val accent: Int)
private data class NoteRecord(
    val id: Long, var text: String, val createdAt: Long, var updatedAt: Long,
    var divider: String = "Inbox", var deletedAt: Long = 0L
)

class MainActivity : Activity() {
    private val papers = listOf(
        PaperStyle("Ivory", Color.rgb(247,242,227), Color.rgb(57,53,44), Color.rgb(128,143,123)),
        PaperStyle("Sky", Color.rgb(225,239,245), Color.rgb(48,58,62), Color.rgb(95,143,166)),
        PaperStyle("Sage", Color.rgb(233,237,221), Color.rgb(54,62,49), Color.rgb(123,143,109)),
        PaperStyle("Linen", Color.rgb(231,219,199), Color.rgb(63,53,43), Color.rgb(157,126,91)),
        PaperStyle("Night", Color.rgb(42,42,40), Color.rgb(236,229,211), Color.rgb(188,158,111))
    )
    private val capsuleNames = listOf("Sea glass","Sage","Rose","Leather","Meteor","Glacier","Moss")
    private val capsuleColors = intArrayOf(
        Color.rgb(91,137,143), Color.rgb(123,151,132), Color.rgb(145,112,126),
        Color.rgb(165,125,83), Color.rgb(63,67,69), Color.rgb(119,153,174), Color.rgb(91,108,83)
    )
    private val railNames = listOf("Polished steel","Dark graphite","Warm brass")
    private val railColors = intArrayOf(Color.rgb(145,153,151),Color.rgb(54,57,55),Color.rgb(166,135,87))
    private val inkNames = listOf("Fresh","Seasoned","Worn","Clean")
    private val inkColors = intArrayOf(
        Color.rgb(48,48,43),Color.rgb(79,73,62),Color.rgb(125,113,91),Color.rgb(39,43,43)
    )

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var root: LinearLayout
    private lateinit var editor: EditText
    private lateinit var paperView: PaperView
    private lateinit var railView: TypewriterView
    private lateinit var counter: TextView
    private lateinit var statusText: TextView
    private var boxDialog: AlertDialog? = null
    private val notes = mutableListOf<NoteRecord>()
    private val dividers = mutableListOf("Inbox","Letters","Ideas")
    private var activeId = 0L
    private var selectedPaper = 0
    private var selectedCapsule = 0
    private var selectedRail = 0
    private var selectedInk = 0
    private var inkDarkness = 88
    private var fontSize = 19
    private var marginSize = 26
    private var lampOn = false
    private var lampWarmth = 72
    private var lampIntensity = 62
    private var soundOn = true
    private var curvedPaper = false
    private var ruledPaper = false
    private var embossedMark = false
    private var showCharm = true
    private var restoringText = false
    private var pendingDeletedText = ""
    private var pendingDeleteStart = 0
    private var correctionCrossOut = false
    private var lastSoundAt = 0L
    private var tone: ToneGenerator? = null
    private var currentDividerFilter = ""
    private var pdfSizeIndex = 0
    private var overrideInk: Int? = null
    private val saveHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingSave: Runnable? = null

    private val reqBackupOut = 8101
    private val reqBackupIn = 8102
    private val reqTextOut = 8103
    private val reqPdfOut = 8104

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        prefs = getSharedPreferences("paper_ink_notes", Context.MODE_PRIVATE)
        loadAll()
        loadSettings()
        buildScreen()
        val latest = notes.filter { it.deletedAt == 0L }.maxByOrNull { it.updatedAt }
        if (latest == null) createNote() else openNote(latest)
        tone = try { ToneGenerator(AudioManager.STREAM_SYSTEM, 18) } catch (_: Exception) { null }
        applyAppearance()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun now() = System.currentTimeMillis()

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(239,234,222))
        }
        setContentView(root)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14),dp(7),dp(14),dp(7))
            setBackgroundColor(Color.rgb(239,234,222))
        }
        header.addView(pill("▣  Box") { showBox() }, LinearLayout.LayoutParams(dp(78),dp(36)))
        val center = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        center.addView(label("P A P E R  /  I N K",10f,Color.rgb(105,99,85),true))
        header.addView(center,LinearLayout.LayoutParams(0,dp(42),1f))
        counter = label("0 / 3 000",10f,Color.rgb(105,99,85),true)
        header.addView(counter,LinearLayout.LayoutParams(dp(65),dp(36)))
        header.addView(pill("↗") { shareNote() },LinearLayout.LayoutParams(dp(38),dp(36)))
        header.addView(space(5))
        header.addView(pill("◉ Studio") { showStudio() },LinearLayout.LayoutParams(dp(82),dp(36)))
        root.addView(header,LinearLayout.LayoutParams(-1,dp(58)))

        val meta = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(19),0,dp(19),0)
            setBackgroundColor(Color.rgb(239,234,222))
        }
        statusText = label("A little room for wonder.",12f,Color.rgb(104,101,91))
        meta.addView(statusText,LinearLayout.LayoutParams(0,dp(34),1f))
        meta.addView(pillSmall("···") { showNoteActions() })
        root.addView(meta,LinearLayout.LayoutParams(-1,dp(36)))

        val stage = FrameLayout(this)
        root.addView(stage,LinearLayout.LayoutParams(-1,0,1f))
        paperView = PaperView(this)
        stage.addView(paperView,FrameLayout.LayoutParams(-1,-1))
        editor = EditText(this).apply {
            textSize = fontSize.toFloat()
            typeface = Typeface.create("serif",Typeface.NORMAL)
            gravity = Gravity.START or Gravity.BOTTOM
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
            isSingleLine = false
            setLineSpacing(dp(3).toFloat(),1.04f)
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            setTextColor(papers[selectedPaper].ink)
            setHintTextColor(Color.argb(115,85,83,72))
            hint = "Dear June,\n\nA little room for wonder.\n\nSlow down.\nFind your next sentence."
            setPadding(dp(marginSize),dp(30),dp(marginSize),dp(145))
            setBackgroundColor(Color.TRANSPARENT)
            filters = arrayOf(InputFilter.LengthFilter(3000))
            isVerticalScrollBarEnabled = false
            includeFontPadding = true
        }
        stage.addView(editor,FrameLayout.LayoutParams(-1,-1))
        railView = TypewriterView(this)
        val railParams = FrameLayout.LayoutParams(-1,dp(130),Gravity.BOTTOM)
        railParams.bottomMargin = dp(5)
        stage.addView(railView,railParams)
        railView.setOnLongClickListener {
            lampOn = !lampOn; applyAppearance()
            toast(if (lampOn) "Night writing is on" else "Night writing is off")
            true
        }
        railView.setOnClickListener { showLampStudio() }

        val barScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.rgb(239,234,222))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12),dp(8),dp(12),dp(8))
        }
        bar.addView(pill("☺ Emoji") { showEmojiPicker() }); bar.addView(space(6))
        bar.addView(pill("❝ Quote") { insertQuote() }); bar.addView(space(6))
        bar.addView(pill("◷ Date") { insertAtCursor(SimpleDateFormat("d MMM yyyy · HH:mm",Locale.getDefault()).format(Date(now()))) }); bar.addView(space(6))
        bar.addView(pill("⌕ Find") { showFindInLetter() }); bar.addView(space(6))
        bar.addView(pill("Paper") { showPaperStudio() }); bar.addView(space(6))
        bar.addView(pill("Ink") { showRibbonStudio() }); bar.addView(space(6))
        bar.addView(pill("Lamp") { showLampStudio() }); bar.addView(space(6))
        bar.addView(pill("File") { fileCurrentNote() }); bar.addView(space(6))
        bar.addView(pill("+ New") { createNote() })
        barScroll.addView(bar)
        root.addView(barScroll,LinearLayout.LayoutParams(-1,dp(58)))

        editor.addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s: CharSequence?,start:Int,count:Int,after:Int) {
                pendingDeletedText = if (correctionCrossOut && count > 0 && after == 0) s?.subSequence(start,start+count)?.toString().orEmpty() else ""
                pendingDeleteStart = start
            }
            override fun onTextChanged(s: CharSequence?,start:Int,before:Int,count:Int) {
                if (!restoringText) {
                    if (pendingDeletedText.isNotEmpty() && before > 0 && count == 0) {
                        val marked = pendingDeletedText.map { ch -> if (ch.isWhitespace()) ch.toString() else ch.toString() + "\u0336" }.joinToString("")
                        val insertionPoint = pendingDeleteStart
                        pendingDeletedText = ""
                        restoringText = true
                        editor.text?.insert(insertionPoint.coerceIn(0, editor.length()), marked)
                        restoringText = false
                        val revised = editor.text.toString()
                        saveActive(revised)
                        updateCounter(revised.length)
                        railView.invalidate()
                        return
                    }
                    saveActive(s?.toString().orEmpty())
                    updateCounter(s?.length ?: 0)
                    val layout = editor.layout
                    val selection = editor.selectionStart.coerceAtLeast(0)
                    if (layout != null && selection <= (s?.length ?: 0)) {
                        val x = layout.getPrimaryHorizontal(selection)-editor.scrollX
                        railView.progress = (x/max(1,editor.width-editor.paddingLeft-editor.paddingRight)).coerceIn(0f,1f)
                    }
                    railView.invalidate()
                    if (soundOn && count > 0) playKey()
                }
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        applyAppearance()
    }

    private fun label(text:String,size:Float,color:Int,mono:Boolean=false) = TextView(this).apply {
        this.text=text; textSize=size; setTextColor(color); gravity=Gravity.CENTER
        typeface=if(mono) Typeface.create("monospace",Typeface.NORMAL) else Typeface.create("serif",Typeface.NORMAL)
    }
    private fun space(width:Int)=View(this).apply { layoutParams=LinearLayout.LayoutParams(dp(width),1) }
    private fun pill(text:String,action:()->Unit)=TextView(this).apply {
        this.text=text; textSize=12f; gravity=Gravity.CENTER
        setTextColor(Color.rgb(60,59,52)); setPadding(dp(11),0,dp(11),0)
        background=android.graphics.drawable.GradientDrawable().apply {
            cornerRadius=dp(20).toFloat(); setColor(Color.rgb(249,247,240))
            setStroke(dp(1),Color.rgb(220,215,203))
        }
        setOnClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
    }
    private fun pillSmall(text:String,action:()->Unit)=pill(text,action).apply {
        textSize=15f; setPadding(dp(9),0,dp(9),0)
    }
    private fun section(text:String)=TextView(this).apply {
        this.text=text; textSize=11f; letterSpacing=.12f; typeface=Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(118,109,91)); setPadding(0,dp(12),0,dp(5))
    }
    private fun updateCounter(count:Int) { if (::counter.isInitialized) counter.text="$count  /  3 000" }
    private fun rounded(fill:Int,stroke:Int)=android.graphics.drawable.GradientDrawable().apply {
        cornerRadius=dp(12).toFloat(); setColor(fill); setStroke(dp(1),stroke)
    }

    private fun insertAtCursor(value:String) {
        if (!::editor.isInitialized || value.isEmpty()) return
        val a = editor.selectionStart.coerceIn(0,editor.length())
        val b = editor.selectionEnd.coerceIn(0,editor.length())
        val start = min(a,b)
        val end = max(a,b)
        editor.text?.replace(start,end,value)
        editor.setSelection((start+value.length).coerceIn(0,editor.length()))
        editor.requestFocus()
    }

    private fun insertQuote() {
        val a = editor.selectionStart.coerceIn(0,editor.length())
        val b = editor.selectionEnd.coerceIn(0,editor.length())
        val start = min(a,b)
        val end = max(a,b)
        val selected = editor.text?.subSequence(start,end)?.toString().orEmpty()
        val quoted = "“" + selected + "”"
        editor.text?.replace(start,end,quoted)
        if (selected.isEmpty()) editor.setSelection(start+1)
        else editor.setSelection(start,start+quoted.length)
        editor.requestFocus()
    }

    private fun showFindInLetter() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18),dp(8),dp(18),dp(8))
        }
        val input = EditText(this).apply {
            hint = "Find a word or phrase"
            setSingleLine(true)
            textSize = 14f
            background = rounded(Color.rgb(247,244,235),Color.rgb(222,216,204))
            setPadding(dp(12),0,dp(12),0)
        }
        val status = TextView(this).apply {
            text = "Search this letter"
            textSize = 11f
            setTextColor(Color.rgb(125,117,101))
            setPadding(0,dp(9),0,dp(8))
        }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        lateinit var dialog: AlertDialog
        fun moveToMatch(backwards:Boolean) {
            val query = input.text.toString()
            val content = editor.text.toString()
            if (query.isBlank()) {
                status.text = "Enter something to search for"
                return
            }
            val anchor = if (backwards) (editor.selectionStart-query.length-1).coerceAtLeast(0)
                else editor.selectionEnd.coerceAtLeast(0)
            var index = if (backwards) content.lastIndexOf(query,anchor,true)
                else content.indexOf(query,anchor,true)
            if (index < 0) index = if (backwards) content.lastIndexOf(query,ignoreCase=true)
                else content.indexOf(query,ignoreCase=true)
            if (index < 0) {
                status.text = "No matches in this letter"
                return
            }
            editor.requestFocus()
            editor.setSelection(index,index+query.length)
            status.text = "Found at character " + (index+1)
        }
        actions.addView(pill("← Previous") { moveToMatch(true) },LinearLayout.LayoutParams(0,dp(38),1f))
        actions.addView(space(8))
        actions.addView(pill("Next →") { moveToMatch(false) },LinearLayout.LayoutParams(0,dp(38),1f))
        panel.addView(input,LinearLayout.LayoutParams(-1,dp(46)))
        panel.addView(status)
        panel.addView(actions,LinearLayout.LayoutParams(-1,dp(42)))
        dialog = AlertDialog.Builder(this).setTitle("Find in letter").setView(panel)
            .setNegativeButton("Done",null).create()
        dialog.show()
    }

    private fun showEmojiPicker() {
        val emojiItems = listOf(
            Triple("😀","grinning face","Faces"), Triple("😃","smiling face","Faces"),
            Triple("😄","smile","Faces"), Triple("😁","beaming face","Faces"),
            Triple("😆","laughing","Faces"), Triple("😅","smile sweat","Faces"),
            Triple("😂","tears of joy","Faces"), Triple("🤣","rolling laugh","Faces"),
            Triple("🥹","holding back tears","Faces"), Triple("😊","blush","Faces"),
            Triple("😇","halo","Faces"), Triple("🙂","slight smile","Faces"),
            Triple("🙃","upside down","Faces"), Triple("😉","wink","Faces"),
            Triple("😍","heart eyes","Faces"), Triple("🥰","hearts","Faces"),
            Triple("😘","kiss","Faces"), Triple("😋","tasty","Faces"),
            Triple("😎","cool","Faces"), Triple("🤩","star struck","Faces"),
            Triple("🥳","party","Faces"), Triple("😭","crying","Faces"),
            Triple("😴","sleep","Faces"), Triple("🤔","thinking","Faces"),
            Triple("❤️","red heart","Hearts"), Triple("🧡","orange heart","Hearts"),
            Triple("💛","yellow heart","Hearts"), Triple("💚","green heart","Hearts"),
            Triple("💙","blue heart","Hearts"), Triple("💜","purple heart","Hearts"),
            Triple("🖤","black heart","Hearts"), Triple("🤍","white heart","Hearts"),
            Triple("💗","growing heart","Hearts"), Triple("💞","revolving hearts","Hearts"),
            Triple("💕","two hearts","Hearts"), Triple("💘","arrow heart","Hearts"),
            Triple("🌷","tulip","Nature"), Triple("🌹","rose","Nature"),
            Triple("🌻","sunflower","Nature"), Triple("🌿","herb","Nature"),
            Triple("🍀","four leaf clover","Nature"), Triple("🌙","moon","Nature"),
            Triple("⭐","star","Nature"), Triple("✨","sparkles","Nature"),
            Triple("☀️","sun","Nature"), Triple("🌈","rainbow","Nature"),
            Triple("☕","coffee","Food"), Triple("🍵","tea","Food"),
            Triple("🍓","strawberry","Food"), Triple("🍒","cherries","Food"),
            Triple("🍰","cake","Food"), Triple("🍫","chocolate","Food"),
            Triple("🍕","pizza","Food"), Triple("🍯","honey","Food"),
            Triple("📖","book","Objects"), Triple("📚","books","Objects"),
            Triple("✉️","envelope","Objects"), Triple("📝","memo","Objects"),
            Triple("🖋️","fountain pen","Objects"), Triple("🕯️","candle","Objects"),
            Triple("🎧","headphones","Objects"), Triple("🎁","gift","Objects"),
            Triple("✅","check","Symbols"), Triple("❣️","heart exclamation","Symbols"),
            Triple("❔","question","Symbols"), Triple("💬","speech bubble","Symbols"),
            Triple("→","right arrow","Symbols"), Triple("∞","infinity","Symbols")
        )
        val categories = listOf("All","Faces","Hearts","Nature","Food","Objects","Symbols")
        var selectedCategory = "All"
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14),dp(6),dp(14),dp(8))
        }
        val search = EditText(this).apply {
            hint = "Search emoji"
            setSingleLine(true)
            textSize = 14f
            background = rounded(Color.rgb(247,244,235),Color.rgb(222,216,204))
            setPadding(dp(12),0,dp(12),0)
        }
        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val categoryBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        categoryScroll.addView(categoryBar)
        val scroll = ScrollView(this)
        val grid = android.widget.GridLayout(this).apply {
            columnCount = 8
            useDefaultMargins = false
            setPadding(0,dp(8),0,dp(8))
        }
        scroll.addView(grid)
        panel.addView(search,LinearLayout.LayoutParams(-1,dp(44)))
        panel.addView(categoryScroll,LinearLayout.LayoutParams(-1,dp(48)))
        panel.addView(scroll,LinearLayout.LayoutParams(-1,dp(340)))
        lateinit var dialog: AlertDialog
        fun render() {
            grid.removeAllViews()
            val query = search.text.toString().trim()
            val filtered = emojiItems.filter {
                (selectedCategory == "All" || it.third == selectedCategory) &&
                    (query.isEmpty() || it.second.contains(query,true) || it.first.contains(query))
            }
            filtered.forEach { item ->
                val cell = TextView(this).apply {
                    text = item.first
                    textSize = 25f
                    gravity = Gravity.CENTER
                    contentDescription = item.second
                    background = rounded(Color.rgb(249,247,240),Color.rgb(235,230,219))
                    setOnClickListener {
                        insertAtCursor(item.first)
                        dialog.dismiss()
                    }
                }
                val params = android.widget.GridLayout.LayoutParams().apply {
                    width = dp(39)
                    height = dp(43)
                    setMargins(dp(1),dp(1),dp(1),dp(1))
                }
                grid.addView(cell,params)
            }
            if (filtered.isEmpty()) {
                val empty = TextView(this).apply {
                    text = "No emoji found"
                    textSize = 12f
                    setTextColor(Color.GRAY)
                    setPadding(dp(8),dp(12),dp(8),dp(12))
                }
                grid.addView(empty)
            }
        }
        categories.forEach { category ->
            categoryBar.addView(pill(category) {
                selectedCategory = category
                render()
            },LinearLayout.LayoutParams(-2,dp(34)).apply {
                rightMargin = dp(6)
            })
        }
        search.addTextChangedListener(watcher { render() })
        render()
        dialog = AlertDialog.Builder(this).setTitle("Emoji studio").setView(panel)
            .setNegativeButton("Done",null).create()
        dialog.show()
        dialog.window?.setLayout(-1,dp(470))
        dialog.window?.setGravity(Gravity.BOTTOM)
    }

    private fun loadAll() {
        notes.clear()
        try {
            val a=JSONArray(prefs.getString("notes_json","[]") ?: "[]")
            for(i in 0 until a.length()) {
                val o=a.optJSONObject(i) ?: continue
                notes.add(NoteRecord(o.optLong("id",now()+i),o.optString("text",""),
                    o.optLong("createdAt",now()),o.optLong("updatedAt",now()),
                    o.optString("divider","Inbox"),o.optLong("deletedAt",0L)))
            }
            val d=JSONArray(prefs.getString("dividers_json","[]") ?: "[]")
            for(i in 0 until d.length()) {
                val n=d.optString(i); if(n.isNotBlank() && !dividers.contains(n)) dividers.add(n)
            }
        } catch (_:Exception) { }
    }
    private fun persistNotes() {
        val a=JSONArray()
        notes.forEach { n -> a.put(JSONObject().apply {
            put("id",n.id); put("text",n.text); put("createdAt",n.createdAt)
            put("updatedAt",n.updatedAt); put("divider",n.divider); put("deletedAt",n.deletedAt)
        }) }
        prefs.edit().putString("notes_json",a.toString())
            .putString("dividers_json",JSONArray(dividers).toString()).apply()
    }
    private fun loadSettings() {
        selectedPaper=prefs.getInt("paper",0).coerceIn(papers.indices)
        selectedCapsule=prefs.getInt("capsule",0).coerceIn(capsuleColors.indices)
        selectedRail=prefs.getInt("rail",0).coerceIn(railColors.indices)
        selectedInk=prefs.getInt("ink",0).coerceIn(inkNames.indices)
        inkDarkness=prefs.getInt("darkness",88).coerceIn(20,100)
        fontSize=prefs.getInt("fontSize",19).coerceIn(14,30)
        marginSize=prefs.getInt("margin",26).coerceIn(14,50)
        lampOn=prefs.getBoolean("lampOn",false)
        lampWarmth=prefs.getInt("warmth",72).coerceIn(0,100)
        lampIntensity=prefs.getInt("intensity",62).coerceIn(0,100)
        soundOn=prefs.getBoolean("sound",true)
        correctionCrossOut=prefs.getBoolean("crossOut",false)
        curvedPaper=prefs.getBoolean("curved",false)
        ruledPaper=prefs.getBoolean("ruled",false)
        embossedMark=prefs.getBoolean("embossed",false)
        showCharm=prefs.getBoolean("charm",true)
        overrideInk=if(prefs.contains("customInk")) prefs.getInt("customInk",Color.BLACK) else null
    }
    private fun persistSettings() {
        val e=prefs.edit().putInt("paper",selectedPaper).putInt("capsule",selectedCapsule)
            .putInt("rail",selectedRail).putInt("ink",selectedInk).putInt("darkness",inkDarkness)
            .putInt("fontSize",fontSize).putInt("margin",marginSize).putBoolean("lampOn",lampOn)
            .putInt("warmth",lampWarmth).putInt("intensity",lampIntensity).putBoolean("sound",soundOn)
            .putBoolean("curved",curvedPaper).putBoolean("ruled",ruledPaper)
            .putBoolean("embossed",embossedMark).putBoolean("charm",showCharm).putBoolean("crossOut",correctionCrossOut)
        if (overrideInk!=null) e.putInt("customInk",overrideInk!!) else e.remove("customInk")
        e.apply()
    }
    private fun activeNote()=notes.firstOrNull { it.id==activeId && it.deletedAt==0L }
    private fun createNote() {
        val n=NoteRecord(now(),"",now(),now())
        notes.add(n); activeId=n.id
        restoringText=true
        if(::editor.isInitialized) editor.setText("")
        restoringText=false
        persistNotes(); updateCounter(0); updateNoteMeta()
    }
    private fun openNote(n:NoteRecord) {
        activeId=n.id; restoringText=true
        editor.setText(n.text); editor.setSelection(editor.text.length)
        restoringText=false; updateCounter(n.text.length); updateNoteMeta()
        railView.progress=.5f; railView.invalidate()
    }
    private fun saveActive(text:String) {
        val n=activeNote() ?: return
        n.text=text
        n.updatedAt=now()
        updateNoteMeta()
        pendingSave?.let { saveHandler.removeCallbacks(it) }
        val task = Runnable {
            persistNotes()
            pendingSave = null
        }
        pendingSave = task
        saveHandler.postDelayed(task,280L)
    }
    private fun noteTitle(n:NoteRecord)=n.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(42) ?: "Untitled letter"
    private fun updateNoteMeta() {
        val n=activeNote() ?: return
        if(::statusText.isInitialized) statusText.text=n.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(22) ?: "A little room for wonder."
    }

    private fun showBox() {
        val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(8),dp(16),dp(6)) }
        val search=EditText(this).apply { hint="Search notes"; setSingleLine(true); textSize=14f; background=rounded(Color.rgb(247,244,235),Color.rgb(222,216,204)) }
        panel.addView(search,LinearLayout.LayoutParams(-1,dp(44)))
        val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER }
        actions.addView(pill("New note +") { createNote(); boxDialog?.dismiss() },LinearLayout.LayoutParams(0,dp(40),1f))
        actions.addView(space(6))
        actions.addView(pill("Dividers") { boxDialog?.dismiss(); showDividers() },LinearLayout.LayoutParams(0,dp(40),1f))
        actions.addView(space(6))
        actions.addView(pill("Trash") { boxDialog?.dismiss(); showTrash() },LinearLayout.LayoutParams(0,dp(40),1f))
        panel.addView(actions,LinearLayout.LayoutParams(-1,dp(48)))
        val scroll=ScrollView(this)
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        scroll.addView(list)
        panel.addView(scroll,LinearLayout.LayoutParams(-1,dp(330)))
        fun render(q:String) {
            list.removeAllViews()
            val filtered=notes.filter { it.deletedAt==0L && (it.text.contains(q,true) || it.divider.contains(q,true)) &&
                (currentDividerFilter.isEmpty() || it.divider==currentDividerFilter) }.sortedByDescending { it.updatedAt }
            if(filtered.isEmpty()) list.addView(label("No letters found.",14f,Color.GRAY))
            filtered.groupBy { SimpleDateFormat("MMMM yyyy",Locale.getDefault()).format(Date(it.updatedAt)) }
                .forEach { (month,items) ->
                    list.addView(section(month))
                    items.forEach { n ->
                        val row=LinearLayout(this).apply {
                            orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(8),dp(12),dp(8))
                            background=rounded(Color.rgb(249,247,240),Color.rgb(225,219,207))
                            setOnClickListener { currentDividerFilter=""; openNote(n); boxDialog?.dismiss() }
                        }
                        row.addView(TextView(this).apply {
                            text=noteTitle(n); textSize=15f; typeface=Typeface.create("serif",Typeface.BOLD)
                            setTextColor(Color.rgb(59,56,48))
                        })
                        row.addView(TextView(this).apply {
                            text=SimpleDateFormat("MMM d · HH:mm",Locale.getDefault()).format(Date(n.updatedAt))+
                                "   ·   "+n.divider+"   ·   "+n.text.length+" chars"
                            textSize=10f; setTextColor(Color.rgb(135,127,111))
                        })
                        list.addView(row,LinearLayout.LayoutParams(-1,dp(62)).apply { bottomMargin=dp(6) })
                    }
                }
        }
        currentDividerFilter = currentDividerFilter
        render("")
        search.addTextChangedListener(watcher { render(it) })
        boxDialog=AlertDialog.Builder(this).setTitle("Box  /  Your writing").setView(panel)
            .setNegativeButton("Done",null).create()
        boxDialog?.show()
    }

    private fun showDividers() {
        AlertDialog.Builder(this).setTitle("File dividers").setItems(dividers.toTypedArray()) { _,i ->
            currentDividerFilter=dividers[i]; showBox()
        }.setPositiveButton("Create divider") { _,_ ->
            prompt("Divider name") { name ->
                if(name.isNotBlank() && !dividers.contains(name)) { dividers.add(name); persistNotes(); toast("Divider created") }
            }
        }.setNeutralButton("All notes") { _,_ -> currentDividerFilter=""; showBox() }
            .setNegativeButton("Done",null).show()
    }
    private fun fileCurrentNote() {
        val choices=(dividers+"＋  New divider").toTypedArray()
        AlertDialog.Builder(this).setTitle("File this letter").setItems(choices) { _,i ->
            if(i==choices.lastIndex) prompt("New divider") { name ->
                if(name.isNotBlank()) { if(!dividers.contains(name)) dividers.add(name); activeNote()?.divider=name; persistNotes() }
            } else { activeNote()?.divider=choices[i]; persistNotes(); toast("Filed in "+choices[i]) }
        }.setNegativeButton("Cancel",null).show()
    }
    private fun showTrash() {
        val deleted=notes.filter { it.deletedAt!=0L }.sortedByDescending { it.deletedAt }
        if(deleted.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Recently Deleted").setMessage("Nothing in the trash.")
                .setPositiveButton("OK",null).show(); return
        }
        AlertDialog.Builder(this).setTitle("Recently Deleted").setItems(deleted.map { noteTitle(it) }.toTypedArray()) { _,i ->
            val n=deleted[i]
            AlertDialog.Builder(this).setTitle(noteTitle(n)).setMessage("Restore this note or permanently delete it?")
                .setPositiveButton("Restore") { _,_ -> n.deletedAt=0L; n.updatedAt=now(); persistNotes(); toast("Note restored") }
                .setNegativeButton("Delete forever") { _,_ -> notes.removeAll { it.id==n.id }; persistNotes() }
                .setNeutralButton("Cancel",null).show()
        }.setNegativeButton("Done",null).show()
    }

    private fun showNoteActions() {
        val items=arrayOf("Rename / title","File in a divider","Export as TXT","Export as PDF","Move to Recently Deleted")
        AlertDialog.Builder(this).setTitle("Letter actions").setItems(items) { _,i ->
            when(i) {
                0 -> prompt("Letter title") { title ->
                    val lines=editor.text.toString().lines().toMutableList()
                    if(lines.isEmpty()) lines.add(title) else lines[0]=title
                    editor.setText(lines.joinToString("\n")); editor.setSelection(editor.text.length)
                }
                1 -> fileCurrentNote()
                2 -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type="text/plain"; putExtra(Intent.EXTRA_TITLE,"letter.txt")
                },reqTextOut)
                3 -> choosePdfSize()
                4 -> { activeNote()?.deletedAt=now(); persistNotes(); createNote(); toast("Moved to Recently Deleted") }
            }
        }.setNegativeButton("Cancel",null).show()
    }

    private fun showStudio() {
        val items=arrayOf("Paper & page layout","Ribbon & imperfect ink","Capsule & rail","Lamp & night writing","Sound & typing","Marks & charms","Backup & restore","Find a setting")
        AlertDialog.Builder(this).setTitle("Studio").setItems(items) { _,i ->
            when(i) { 0->showPaperStudio(); 1->showRibbonStudio(); 2->showCapsuleStudio(); 3->showLampStudio()
                4->showSoundStudio(); 5->showDecorStudio(); 6->showBackupMenu(); 7->showSettingsSearch() }
        }.setNegativeButton("Done",null).show()
    }
    private fun studioPanel()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(4),dp(16),dp(8)) }
    private fun choiceRow(text:String,selected:Boolean,action:()->Unit)=TextView(this).apply {
        this.text=(if(selected) "✓   " else "○   ")+text; textSize=13f; gravity=Gravity.CENTER_VERTICAL
        setTextColor(Color.rgb(59,57,50)); setPadding(dp(10),0,dp(10),0); setOnClickListener { action() }
        layoutParams=LinearLayout.LayoutParams(-1,dp(40))
    }
    private fun toggleRow(title:String,value:Boolean,action:(Boolean)->Unit)=LinearLayout(this).apply {
        orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
        addView(TextView(this@MainActivity).apply { text=title; textSize=13f; setTextColor(Color.rgb(65,62,54)) },
            LinearLayout.LayoutParams(0,dp(42),1f))
        addView(pill(if(value) "ON" else "OFF") { action(!value) },LinearLayout.LayoutParams(dp(66),dp(34)))
    }
    private fun seekRow(title:String,minV:Int,maxV:Int,value:Int,onChange:(Int)->Unit)=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL
        val cap=TextView(this@MainActivity).apply { text=title+" · "+value; textSize=11f; setTextColor(Color.rgb(110,104,91)) }
        addView(cap)
        addView(SeekBar(this@MainActivity).apply {
            max=maxV-minV; progress=value-minV
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean) { cap.text=title+" · "+(p+minV); if(user) onChange(p+minV) }
                override fun onStartTrackingTouch(s:SeekBar?)=Unit
                override fun onStopTrackingTouch(s:SeekBar?)=Unit
            })
        })
    }
    private fun showPanel(title:String,panel:LinearLayout) {
        val sc=ScrollView(this); sc.addView(panel)
        AlertDialog.Builder(this).setTitle(title).setView(sc).setNegativeButton("Done",null).show()
    }
    private fun showPaperStudio() {
        val p=studioPanel()
        p.addView(section("PAPER COLLECTION"))
        papers.forEachIndexed { i,item ->
            p.addView(choiceRow(item.name,i==selectedPaper) { selectedPaper=i; applyAppearance() })
        }
        p.addView(section("PAGE FINISH"))
        p.addView(toggleRow("Curved paper",curvedPaper) { curvedPaper=it; applyAppearance() })
        p.addView(toggleRow("Ruled paper",ruledPaper) { ruledPaper=it; applyAppearance() })
        p.addView(toggleRow("Embossed paper mark",embossedMark) { embossedMark=it; applyAppearance() })
        p.addView(section("TYPE SIZE"))
        p.addView(seekRow("Type size",14,30,fontSize) { fontSize=it; editor.textSize=it.toFloat(); persistSettings() })
        p.addView(section("MARGINS"))
        p.addView(seekRow("Writing margin",14,50,marginSize) { marginSize=it; editor.setPadding(dp(it),dp(30),dp(it),dp(145)); persistSettings() })
        showPanel("Paper & page",p)
    }
    private fun showRibbonStudio() {
        val p=studioPanel(); p.addView(section("RIBBON CHARACTER"))
        inkNames.forEachIndexed { i,n -> p.addView(choiceRow(n,i==selectedInk) { selectedInk=i; overrideInk=null; applyAppearance() }) }
        p.addView(section("INK DARKNESS"))
        p.addView(seekRow("Darkness",20,100,inkDarkness) { inkDarkness=it; applyAppearance() })
        p.addView(section("INK COLOUR"))
        val colors=listOf("Carbon" to Color.rgb(48,48,43),"Blue-black" to Color.rgb(44,65,91),
            "Sepia" to Color.rgb(111,73,48),"Forest" to Color.rgb(67,91,68))
        colors.forEach { (name,color)-> p.addView(choiceRow(name,overrideInk==color) {
            overrideInk=color; editor.setTextColor(darken(color,inkDarkness)); paperView.inkColor=color; paperView.invalidate(); persistSettings()
        }) }
        showPanel("Ribbon & ink",p)
    }
    private fun showCapsuleStudio() {
        val p=studioPanel(); p.addView(section("CAPSULE"))
        capsuleNames.forEachIndexed { i,n -> p.addView(choiceRow(n,i==selectedCapsule) { selectedCapsule=i; applyAppearance() }) }
        p.addView(section("RAIL FINISH"))
        railNames.forEachIndexed { i,n -> p.addView(choiceRow(n,i==selectedRail) { selectedRail=i; applyAppearance() }) }
        p.addView(toggleRow("Hang a little charm",showCharm) { showCharm=it; applyAppearance() })
        showPanel("Capsule & rail",p)
    }
    private fun showLampStudio() {
        val p=studioPanel(); p.addView(section("NIGHT WRITING"))
        p.addView(toggleRow("Lamp on",lampOn) { lampOn=it; applyAppearance() })
        p.addView(section("WARMTH"))
        p.addView(seekRow("Warm / cool",0,100,lampWarmth) { lampWarmth=it; applyAppearance() })
        p.addView(section("INTENSITY"))
        p.addView(seekRow("Beam strength",0,100,lampIntensity) { lampIntensity=it; applyAppearance() })
        p.addView(label("Long-press the capsule on the page to toggle night writing.",11f,Color.GRAY))
        showPanel("Lamp & night writing",p)
    }
    private fun showSoundStudio() {
        val p=studioPanel()
        p.addView(toggleRow("Mechanical key sounds",soundOn) { soundOn=it; persistSettings() })
        p.addView(label("Soft key sounds accompany your typing. System volume still applies.",12f,Color.GRAY))
        p.addView(section("CORRECTIONS"))
        p.addView(toggleRow("Cross out deleted letters instead of erasing",correctionCrossOut) {
            correctionCrossOut=it; pendingDeletedText=""; persistSettings()
        })
        showPanel("Sound & typing",p)
    }
    private fun showDecorStudio() {
        val p=studioPanel()
        p.addView(toggleRow("Emboss a small paper mark",embossedMark) { embossedMark=it; applyAppearance() })
        p.addView(toggleRow("Show rail charm",showCharm) { showCharm=it; applyAppearance() })
        showPanel("Marks & charms",p)
    }
    private fun showSettingsSearch() {
        val p=studioPanel()
        val input=EditText(this).apply { hint="Search settings"; setSingleLine(true); textSize=14f }
        p.addView(input)
        val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        p.addView(results)
        val all=listOf("Paper & margins","Ribbon & ink","Capsule & rail","Lamp warmth and intensity","Mechanical sounds","Backup and restore")
        val actions=listOf<()->Unit>({showPaperStudio()},{showRibbonStudio()},{showCapsuleStudio()},{showLampStudio()},{showSoundStudio()},{showBackupMenu()})
        fun render(q:String) {
            results.removeAllViews()
            all.forEachIndexed { i,name -> if(name.contains(q,true)) results.addView(choiceRow(name,false) { actions[i]() }) }
        }
        render("")
        input.addTextChangedListener(watcher { render(it) })
        showPanel("Find a setting",p)
    }

    private fun applyAppearance() {
        if(!::root.isInitialized || !::editor.isInitialized) return
        val paper=papers[selectedPaper]
        val base=if(selectedPaper==papers.lastIndex) Color.rgb(33,33,31) else Color.rgb(239,234,222)
        root.setBackgroundColor(base)
        paperView.paperColor=paper.color; paperView.accentColor=paper.accent
        paperView.curved=curvedPaper; paperView.ruled=ruledPaper; paperView.embossed=embossedMark
        paperView.lampOn=lampOn; paperView.lampWarmth=lampWarmth; paperView.lampIntensity=lampIntensity
        val ink=overrideInk ?: inkColors[selectedInk]
        paperView.inkColor=ink
        editor.setTextColor(darken(ink,inkDarkness))
        editor.textSize=fontSize.toFloat()
        editor.setPadding(dp(marginSize),dp(30),dp(marginSize),dp(145))
        railView.capsuleColor=capsuleColors[selectedCapsule]
        railView.railColor=railColors[selectedRail]; railView.lampOn=lampOn; railView.charm=showCharm
        paperView.invalidate(); railView.invalidate()
        window.statusBarColor=base; window.navigationBarColor=base
        window.decorView.systemUiVisibility=if(selectedPaper==papers.lastIndex) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        persistSettings()
    }
    private fun darken(c:Int,v:Int)=Color.rgb((Color.red(c)*v/100f).toInt(),(Color.green(c)*v/100f).toInt(),(Color.blue(c)*v/100f).toInt())

    private fun playKey() {
        val t=now(); if(t-lastSoundAt<48L) return; lastSoundAt=t
        try { tone?.startTone(ToneGenerator.TONE_PROP_BEEP,16) } catch (_:Exception) { }
    }
    private fun shareNote() {
        val body=editor.text.toString()
        if(body.isBlank()) { toast("Write something first"); return }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type="text/plain"; putExtra(Intent.EXTRA_SUBJECT,"Paper & Ink"); putExtra(Intent.EXTRA_TEXT,body)
        },"Share your letter"))
    }
    private fun showBackupMenu() {
        val items=arrayOf("Export full backup (JSON)","Restore from backup (JSON)","Export this letter as TXT","Print-ready PDF")
        AlertDialog.Builder(this).setTitle("Backup & export").setItems(items) { _,i ->
            when(i) {
                0 -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type="application/json"; putExtra(Intent.EXTRA_TITLE,"paper-ink-backup.json")
                },reqBackupOut)
                1 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type="application/json"
                },reqBackupIn)
                2 -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type="text/plain"; putExtra(Intent.EXTRA_TITLE,"letter.txt")
                },reqTextOut)
                3 -> choosePdfSize()
            }
        }.setNegativeButton("Cancel",null).show()
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=Activity.RESULT_OK) return
        val uri=data?.data ?: return
        try {
            when(requestCode) {
                reqBackupOut -> contentResolver.openOutputStream(uri)?.use { out ->
                    val backup=JSONObject().apply {
                        put("format","paper-ink-backup-v1"); put("exportedAt",now())
                        put("dividers",JSONArray(dividers))
                        val savedSettings=JSONObject()
                        prefs.all.forEach { (key,value) ->
                            if(key!="notes_json" && key!="dividers_json" && value!=null) savedSettings.put(key,value)
                        }
                        put("settings",savedSettings)
                        val a=JSONArray()
                        notes.forEach { n -> a.put(JSONObject().apply {
                            put("id",n.id); put("text",n.text); put("createdAt",n.createdAt)
                            put("updatedAt",n.updatedAt); put("divider",n.divider); put("deletedAt",n.deletedAt)
                        }) }
                        put("notes",a)
                    }
                    out.write(backup.toString(2).toByteArray(Charsets.UTF_8)); toast("Backup exported")
                }
                reqBackupIn -> contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    val obj=JSONObject(reader.readText()); val a=obj.optJSONArray("notes") ?: JSONArray()
                    val imported=mutableListOf<NoteRecord>()
                    for(i in 0 until a.length()) {
                        val n=a.optJSONObject(i) ?: continue
                        imported.add(NoteRecord(n.optLong("id",now()+i),n.optString("text",""),
                            n.optLong("createdAt",now()),n.optLong("updatedAt",now()),
                            n.optString("divider","Inbox"),n.optLong("deletedAt",0L)))
                    }
                    val existing=notes.map { it.id }.toSet()
                    notes.addAll(imported.filter { !existing.contains(it.id) })
                    val d=obj.optJSONArray("dividers")
                    if(d!=null) for(i in 0 until d.length()) { val name=d.optString(i); if(name.isNotBlank() && !dividers.contains(name)) dividers.add(name) }
                    persistNotes()
                    val savedSettings=obj.optJSONObject("settings")
                    if(savedSettings!=null) {
                        val edit=prefs.edit()
                        val keys=savedSettings.keys()
                        while(keys.hasNext()) {
                            val key=keys.next()
                            when(val value=savedSettings.get(key)) {
                                is Boolean -> edit.putBoolean(key,value)
                                is Number -> edit.putInt(key,value.toInt())
                                is String -> edit.putString(key,value)
                            }
                        }
                        edit.apply()
                        loadSettings()
                        applyAppearance()
                    }
                    toast("Restored "+imported.size+" notes")
                }
                reqTextOut -> contentResolver.openOutputStream(uri)?.use {
                    it.write(editor.text.toString().toByteArray(Charsets.UTF_8)); toast("Letter exported")
                }
                reqPdfOut -> exportPdf(uri)
            }
        } catch(e:Exception) { toast("Export or restore failed: "+(e.message ?: "unknown error")) }
    }
    private fun choosePdfSize() {
        val sizes=arrayOf("A4  ·  210 × 297 mm","US Letter  ·  8.5 × 11 in","A5  ·  148 × 210 mm")
        AlertDialog.Builder(this).setTitle("Print-ready page size")
            .setSingleChoiceItems(sizes,pdfSizeIndex) { dialog,which ->
                pdfSizeIndex=which
                dialog.dismiss()
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type="application/pdf"
                    putExtra(Intent.EXTRA_TITLE,"paper-ink-letter.pdf")
                },reqPdfOut)
            }.setNegativeButton("Cancel",null).show()
    }

    private fun exportPdf(uri:Uri) {
        val pageWidth=when(pdfSizeIndex) { 1 -> 612; 2 -> 420; else -> 595 }
        val pageHeight=when(pdfSizeIndex) { 1 -> 792; 2 -> 595; else -> 842 }
        val margin=if(pdfSizeIndex==2) 35 else 50
        val printableHeight=pageHeight-(margin*2)-62
        val pdf=PdfDocument()
        val page=pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth,pageHeight,1).create())
        page.canvas.drawColor(papers[selectedPaper].color)
        val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color=papers[selectedPaper].ink; textSize=15f; typeface=Typeface.create("serif",Typeface.NORMAL)
        }
        val content=editor.text.toString()
        val layout=StaticLayout.Builder.obtain(content,0,content.length,paint,pageWidth-(margin*2))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL).setIncludePad(true).build()
        val pageCount=max(1,(layout.height+printableHeight-1)/printableHeight)
        page.canvas.save()
        page.canvas.translate(margin.toFloat(),(margin+8).toFloat())
        layout.draw(page.canvas)
        page.canvas.restore()
        pdf.finishPage(page)
        for(pageNumber in 1 until pageCount) {
            val next=pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth,pageHeight,pageNumber+1).create())
            next.canvas.drawColor(papers[selectedPaper].color)
            next.canvas.save()
            next.canvas.translate(margin.toFloat(),(margin+8-(pageNumber*printableHeight)).toFloat())
            layout.draw(next.canvas)
            next.canvas.restore()
            pdf.finishPage(next)
        }
        contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) }
        pdf.close()
        toast("PDF exported")
    }
    private fun prompt(title:String,done:(String)->Unit) {
        val input=EditText(this).apply { hint=title; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle(title).setView(input)
            .setPositiveButton("Save") { _,_ -> done(input.text.toString().trim()) }
            .setNegativeButton("Cancel",null).show()
    }
    private fun watcher(callback:(String)->Unit)=object:TextWatcher {
        override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int)=Unit
        override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { callback(s?.toString().orEmpty()) }
        override fun afterTextChanged(s:Editable?)=Unit
    }
    private fun toast(s:String)=android.widget.Toast.makeText(this,s,android.widget.Toast.LENGTH_SHORT).show()

    override fun onPause() {
        pendingSave?.let { saveHandler.removeCallbacks(it) }
        pendingSave = null
        activeNote()?.let { it.text=editor.text.toString(); it.updatedAt=now() }
        persistNotes(); persistSettings(); super.onPause()
    }
    override fun onDestroy() {
        pendingSave?.let { saveHandler.removeCallbacks(it) }
        pendingSave = null
        try { tone?.release() } catch (_:Exception) { }
        tone=null; super.onDestroy()
    }
}

private class PaperView(context:Context):View(context) {
    var paperColor=Color.rgb(247,242,227)
    var inkColor=Color.rgb(57,53,44)
    var accentColor=Color.rgb(128,143,123)
    var curved=false
    var ruled=false
    var embossed=false
    var lampOn=false
    var lampWarmth=72
    var lampIntensity=62
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val fibers=(0 until 620).map { i ->
        Triple(((i*73+19)%997)/997f,((i*191+47)%991)/991f,if(i%7==0)1.1f else .45f)
    }
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat(); val h=height.toFloat()
        paint.shader=LinearGradient(0f,0f,w,h,lighten(paperColor,.045f),paperColor,Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w,h,paint); paint.shader=null
        fibers.forEachIndexed { i,p ->
            paint.color=if(i%3==0) Color.argb(18,109,92,65) else Color.argb(11,109,92,65)
            canvas.drawCircle(p.first*w,p.second*h,p.third,paint)
        }
        paint.shader=RadialGradient(w*.48f,h*.48f,max(w,h)*.8f,
            intArrayOf(Color.argb(18,255,255,255),Color.TRANSPARENT,Color.argb(24,76,61,38)),
            floatArrayOf(0f,.68f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w,h,paint); paint.shader=null
        paint.shader=LinearGradient(0f,0f,dp(34).toFloat(),0f,Color.argb(44,68,57,39),Color.TRANSPARENT,Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,dp(34).toFloat(),h,paint)
        paint.shader=LinearGradient(w,0f,w-dp(38),0f,Color.argb(55,68,57,39),Color.TRANSPARENT,Shader.TileMode.CLAMP)
        canvas.drawRect(w-dp(38),0f,w,h,paint); paint.shader=null
        if(curved) {
            paint.shader=LinearGradient(w-dp(62).toFloat(),0f,w,0f,
                intArrayOf(Color.TRANSPARENT,Color.argb(32,60,50,35),Color.argb(90,60,50,35)),null,Shader.TileMode.CLAMP)
            canvas.drawRect(w-dp(62),0f,w,h,paint); paint.shader=null
        }
        if(ruled) {
            paint.color=Color.argb(28,Color.red(accentColor),Color.green(accentColor),Color.blue(accentColor))
            paint.strokeWidth=dp(1).toFloat()
            var y=dp(95).toFloat()
            while(y<h-dp(155)) { canvas.drawLine(dp(25).toFloat(),y,w-dp(25),y,paint); y+=dp(30) }
        }
        if(embossed) {
            paint.color=Color.argb(48,Color.red(accentColor),Color.green(accentColor),Color.blue(accentColor))
            paint.textSize=dp(17).toFloat(); paint.typeface=Typeface.create("serif",Typeface.ITALIC)
            canvas.drawText("✳",w-dp(44).toFloat(),dp(45).toFloat(),paint)
        }
        if(lampOn) {
            val warm=(255-lampWarmth*.75f).toInt(); val cool=(lampWarmth*.42f).toInt()
            val alpha=(lampIntensity*1.65f).toInt().coerceIn(0,165)
            paint.shader=RadialGradient(w*.5f,h*.69f,max(w,h)*.72f,
                intArrayOf(Color.argb(alpha,255,warm,cool),Color.argb(alpha/3,255,warm,cool),Color.TRANSPARENT),
                floatArrayOf(0f,.56f,1f),Shader.TileMode.CLAMP)
            canvas.drawRect(0f,0f,w,h,paint); paint.shader=null
        }
    }
    private fun lighten(c:Int,v:Float)=Color.rgb(
        min(255,(Color.red(c)+(255-Color.red(c))*v).toInt()),
        min(255,(Color.green(c)+(255-Color.green(c))*v).toInt()),
        min(255,(Color.blue(c)+(255-Color.blue(c))*v).toInt()))
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}

private class TypewriterView(context:Context):View(context) {
    var progress=.5f
    var capsuleColor=Color.rgb(91,137,143)
    var railColor=Color.rgb(145,153,151)
    var lampOn=false
    var charm=true
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val d=resources.displayMetrics.density; val w=width.toFloat(); val h=height.toFloat()
        val y=h*.70f
        val x=(w*.5f+(progress.coerceIn(0f,1f)-.5f)*w*.62f).coerceIn(52f*d,w-52f*d)
        if(lampOn) {
            paint.shader=RadialGradient(x,y-35f*d,185f*d,
                intArrayOf(Color.argb(112,255,223,160),Color.argb(34,255,219,147),Color.TRANSPARENT),
                floatArrayOf(0f,.54f,1f),Shader.TileMode.CLAMP)
            canvas.drawCircle(x,y-35f*d,185f*d,paint); paint.shader=null
            paint.color=Color.argb(22,255,234,194)
            val beam=Path().apply { moveTo(x,y-12f*d); lineTo(x-105f*d,y-128f*d); lineTo(x+105f*d,y-128f*d); close() }
            canvas.drawPath(beam,paint)
        }
        paint.setShadowLayer(4f*d,0f,3f*d,Color.argb(80,0,0,0))
        paint.shader=LinearGradient(0f,y-5f*d,0f,y+7f*d,
            intArrayOf(Color.rgb(37,40,39),railColor,Color.rgb(45,48,46)),null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f,y-5f*d,w,y+7f*d),6f*d,6f*d,paint)
        paint.clearShadowLayer(); paint.shader=null
        paint.color=Color.rgb(38,42,40)
        canvas.drawRoundRect(RectF(0f,y-13f*d,8f*d,y+14f*d),3f*d,3f*d,paint)
        canvas.drawRoundRect(RectF(w-8f*d,y-13f*d,w,y+14f*d),3f*d,3f*d,paint)
        paint.color=Color.argb(120,255,255,255); canvas.drawLine(8f*d,y-5f*d,w-8f*d,y-5f*d,paint)
        val r=RectF(x-43f*d,y-18f*d,x+43f*d,y+18f*d)
        paint.setShadowLayer(7f*d,0f,4f*d,Color.argb(105,0,0,0))
        paint.color=Color.rgb(29,35,34)
        canvas.drawRoundRect(RectF(r.left-3f*d,r.top-3f*d,r.right+3f*d,r.bottom+3f*d),21f*d,21f*d,paint)
        paint.clearShadowLayer()
        paint.shader=LinearGradient(r.left,r.top,r.right,r.bottom,
            intArrayOf(lighten(capsuleColor,.27f),capsuleColor,darken(capsuleColor,.2f)),null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r,18f*d,18f*d,paint); paint.shader=null
        paint.color=Color.argb(95,255,255,255)
        canvas.drawRoundRect(RectF(r.left+10f*d,r.top+4f*d,r.right-14f*d,r.top+9f*d),4f*d,4f*d,paint)
        val leds=intArrayOf(Color.rgb(112,198,124),Color.rgb(229,179,89),Color.rgb(99,123,119))
        for(i in 0..2) { paint.color=leds[i]; canvas.drawCircle(r.left+(14+i*12)*d,y+1f*d,2.4f*d,paint) }
        paint.color=Color.rgb(48,50,47)
        canvas.drawRoundRect(RectF(x-3f*d,y-32f*d,x+3f*d,y-18f*d),2f*d,2f*d,paint)
        canvas.drawRoundRect(RectF(x-9f*d,y-35f*d,x+9f*d,y-31f*d),2f*d,2f*d,paint)
        if(charm) {
            paint.color=Color.rgb(162,135,96); canvas.drawLine(x+25f*d,y+16f*d,x+31f*d,y+31f*d,paint)
            paint.color=Color.rgb(178,145,107); canvas.drawCircle(x+32f*d,y+34f*d,5f*d,paint)
            paint.color=Color.rgb(239,220,180); canvas.drawCircle(x+30f*d,y+32f*d,1.5f*d,paint)
        }
    }
    private fun lighten(c:Int,v:Float)=Color.rgb(
        min(255,(Color.red(c)+(255-Color.red(c))*v).toInt()),
        min(255,(Color.green(c)+(255-Color.green(c))*v).toInt()),
        min(255,(Color.blue(c)+(255-Color.blue(c))*v).toInt()))
    private fun darken(c:Int,v:Float)=Color.rgb(
        max(0,(Color.red(c)*(1f-v)).toInt()),max(0,(Color.green(c)*(1f-v)).toInt()),max(0,(Color.blue(c)*(1f-v)).toInt()))
}

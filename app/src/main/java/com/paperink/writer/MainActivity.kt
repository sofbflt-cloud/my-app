package com.paperink.writer

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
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
import android.net.Uri
import androidx.core.content.FileProvider
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private data class PaperStyle(val name: String, val color: Int, val ink: Int, val accent: Int)
private data class NoteRecord(
    val id: Long, var text: String, val createdAt: Long, var updatedAt: Long,
    var divider: String = "Inbox", var deletedAt: Long = 0L,
    var photoStampUri: String? = null,
    var stampX: Float = .72f,
    var stampY: Float = .43f,
    var flowerBookmark: Int = -1
)

class MainActivity : Activity() {
    private val papers = listOf(
        PaperStyle("Ivory", Color.rgb(247,244,236), Color.rgb(73,69,61), Color.rgb(128,143,123)),
        PaperStyle("Sky", Color.rgb(237,245,248), Color.rgb(48,58,62), Color.rgb(95,143,166)),
        PaperStyle("Sage", Color.rgb(239,242,232), Color.rgb(54,62,49), Color.rgb(123,143,109)),
        PaperStyle("Linen", Color.rgb(244,236,222), Color.rgb(63,53,43), Color.rgb(157,126,91)),
        PaperStyle("Night", Color.rgb(42,43,45), Color.rgb(236,229,211), Color.rgb(188,158,111))
    )
    private val capsuleNames = listOf(
        "Classic","Sea glass","Sage","Rose","Leather","Meteor","Moss",
        "Snow Globe","Rotary Phone","Candlelight","Evergreen","Frosted Glass",
        "Winter Ribbon","Silver Bell","Plum Velvet","Paper Star",
        "Egypt","Türkiye","Ukraine","Kazakhstan","Mexico"
    )
    private val capsuleColors = intArrayOf(
        Color.rgb(242,239,229),Color.rgb(91,137,143),Color.rgb(123,151,132),
        Color.rgb(145,112,126),Color.rgb(165,125,83),Color.rgb(63,67,69),
        Color.rgb(91,108,83),Color.rgb(133,159,177),Color.rgb(48,88,75),
        Color.rgb(191,155,93),Color.rgb(49,74,59),Color.rgb(195,211,214),
        Color.rgb(155,69,77),Color.rgb(158,166,166),Color.rgb(100,72,107),
        Color.rgb(218,193,136),Color.rgb(166,59,50),Color.rgb(176,60,58),
        Color.rgb(77,131,190),Color.rgb(61,141,151),Color.rgb(67,130,80)
    )
    private val charmNames = listOf(
        "Snowflake","Rotary phone","Winter bell","Snow globe","Paper star",
        "Candle","Pine sprig","Pearl","Rose","Ivy","Antique key","Heart",
        "Moon","Envelope","Fountain pen","Camera","Compass","Clover","Lantern"
    )
    private val charmGlyphs = listOf(
        "❄","☎","♫","◉","✦","♜","♧","◌","✿","❧","⚿","♥","☾","✉","✒","▣","⌖","☘","♢"
    )
    private val paperMarkNames = listOf(
        "Star","Rose","Crescent","Postmark","Leaf","Flower","Quill","Globe","Compass"
    )
    private val paperMarkGlyphs = listOf("✳","❀","☾","✉","❧","✿","✒","◎","⌖")
    private val flowerBookmarkNames = listOf("Rose","Violet","Daisy","Lavender","Poppy","Sage")
    private val flowerBookmarkGlyphs = listOf("✿","✾","❀","❁","✽","❧")
    private val railNames = listOf("Polished steel","Dark graphite","Warm brass")
    private val railColors = intArrayOf(Color.rgb(145,153,151),Color.rgb(54,57,55),Color.rgb(166,135,87))
    private val inkNames = listOf("Fresh","Seasoned","Worn","Clean")
    private val inkColors = intArrayOf(
        Color.rgb(48,48,43),Color.rgb(79,73,62),Color.rgb(125,113,91),Color.rgb(39,43,43)
    )

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var root: LinearLayout
    private lateinit var stage: FrameLayout
    private lateinit var editor: EditText
    private lateinit var paperView: PaperView
    private lateinit var railView: TypewriterView
    private lateinit var counter: TextView
    private lateinit var statusText: TextView
    private var lampDockButton: IconToolButton? = null
    private var boxDialog: android.app.Dialog? = null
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
    private var lampTint = 0
    private var lampWarmth = 72
    private var lampIntensity = 62
    private var soundOn = true
    private var curvedPaper = true
    private var ruledPaper = false
    private var embossedMark = false
    private var showCharm = true
    private var selectedCharm = 0
    private var selectedCharm2 = 8
    private var showSecondCharm = false
    private var showMachine = true
    private var selectedPaperMark = 0
    private var hapticsEnabled = true
    private var hapticStrength = 1
    private var restoringText = false
    private var pendingDeletedText = ""
    private var pendingDeleteStart = 0
    private var correctionCrossOut = false
    private var currentDividerFilter = ""
    private var currentFlowerFilter = -1
    private var pdfSizeIndex = 0
    private var overrideInk: Int? = null
    private var gardenEnabled = false
    private var gardenStyle = 0
    private var lampBeamWidth = 78
    private var selectedSoundProfile = 1
    private var bellEnabled = true
    private var photoStampView: ImageView? = null
    private var soundEngine: TypewriterSoundEngine? = null
    private var railCapsuleWidth = 86
    private var railCapsuleHeight = 36
    private var railThickness = 6
    private var railFollowsCaret = true
    private var paperCurve = 48
    private val saveHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingSave: Runnable? = null
    private val widgetUpdateHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var widgetUpdateTask: Runnable? = null
    private var keyboardVisible = false

    private val reqBackupOut = 8101
    private val reqBackupIn = 8102
    private val reqTextOut = 8103
    private val reqPdfOut = 8104
    private val reqPhotoStamp = 8105
    private val reqRecoveryOut = 8106
    private val reqDividerRecoveryOut = 8107
    private val reqGalleryPermission = 8108

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.navigationBarColor=Color.BLACK
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        prefs = getSharedPreferences("paper_ink_notes", Context.MODE_PRIVATE)
        loadAll()
        loadSettings()
        buildScreen()
        if(notesRecoveryFile().exists()) {
            toast("Some note data was preserved for recovery. Open Studio → Backup & restore.")
        }
        val latest = notes.filter { it.deletedAt == 0L }.maxByOrNull { it.updatedAt }
        if (latest == null) createNote() else openNote(latest)
        soundEngine = try { TypewriterSoundEngine(this) } catch (_: Exception) { null }
        applyAppearance()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun now() = System.currentTimeMillis()

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(35,36,38))
            clipChildren = false
            clipToPadding = false
        }
        setContentView(root)

        stage = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(35,36,38))
            clipChildren = false
            clipToPadding = false
        }
        root.addView(stage,LinearLayout.LayoutParams(-1,0,1f))

        paperView = PaperView(this)
        stage.addView(paperView,FrameLayout.LayoutParams(-1,-1))

        editor = CaretEditText(this) {
            // Selection can change through keyboard navigation, paste, accessibility,
            // or programmatic edits; keep the carriage and spotlight in sync for all.
            if (::stage.isInitialized && ::railView.isInitialized && ::paperView.isInitialized) {
                stage.post { positionMachineAndEditor() }
            }
        }.apply {
            textSize = fontSize.toFloat()
            typeface = Typeface.create("monospace",Typeface.NORMAL)
            letterSpacing = .012f
            gravity = Gravity.START or Gravity.BOTTOM
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                android.view.inputmethod.EditorInfo.IME_ACTION_NONE
            isSingleLine = false
            setLineSpacing(dp(3).toFloat(),1.04f)
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            setTextColor(papers[selectedPaper].ink)
            setHintTextColor(Color.argb(118,75,70,60))
            hint = "Dear June,\n\nA little room for wonder.\n\nSlow down.\nFind your next sentence."
            setPadding(dp(marginSize),dp(26),dp(marginSize),dp(150))
            setBackgroundColor(Color.TRANSPARENT)
            filters = arrayOf(InputFilter.LengthFilter(8000))
            isVerticalScrollBarEnabled = false
            includeFontPadding = true
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setSelectAllOnFocus(false)
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        stage.addView(editor,FrameLayout.LayoutParams(-1,-1))

        counter=label("0 / 8 000",10f,Color.TRANSPARENT,true)



        railView = TypewriterView(this)
        railView.capsuleWidth=railCapsuleWidth
        railView.capsuleHeight=railCapsuleHeight
        railView.railThickness=railThickness
        stage.addView(railView,FrameLayout.LayoutParams(-1,dp(130),Gravity.TOP or Gravity.START))

        var dragStartX=0f
        var startProgress=railView.progress
        var touchStartedAt=0L
        var didDrag=false
        railView.setOnTouchListener { view,event ->
            when(event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    dragStartX=event.rawX
                    startProgress=railView.progress
                    touchStartedAt=event.eventTime
                    didDrag=false
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx=event.rawX-dragStartX
                    if(kotlin.math.abs(dx)>dp(5)) didDrag=true
                    if(didDrag) {
                        railFollowsCaret=false
                        railView.progress=(startProgress+dx/max(1,view.width)*1.65f).coerceIn(0f,1f)
                        paperView.spotlightX=railView.progress
                        railView.invalidate()
                        paperView.invalidate()
                    }
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    if(didDrag) {
                        persistSettings()
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    } else if(event.eventTime-touchStartedAt>=520L) {
                        lampOn=!lampOn
                        applyAppearance()
                    } else toggleKeyboard()
                    true
                }
                android.view.MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }

        buildBottomDock()



        editor.addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {
                pendingDeletedText=if(correctionCrossOut && count>0 && after==0)
                    s?.subSequence(start,start+count)?.toString().orEmpty() else ""
                pendingDeleteStart=start
            }
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {
                if(!restoringText) {
                    if(pendingDeletedText.isNotEmpty() && before>0 && count==0) {
                        val marked=strikeThroughGraphemes(pendingDeletedText)
                        val insertionPoint=pendingDeleteStart
                        pendingDeletedText=""
                        restoringText=true
                        editor.text?.insert(insertionPoint.coerceIn(0,editor.length()),marked)
                        restoringText=false
                        val revised=editor.text.toString()
                        saveActive(revised)
                        updateCounter(revised.length)
                        applyInkCharacterStyles(editor.text)
                        railView.invalidate()
                        return
                    }
                    saveActive(s?.toString().orEmpty())
                    updateCounter(s?.length ?: 0)
                    // Page flex is triggered after the typewriter carriage follows the caret.
                    val layout=editor.layout
                    val selection=editor.selectionStart.coerceAtLeast(0)
                    if(railFollowsCaret && layout!=null && selection<=(s?.length ?: 0)) {
                        val x=layout.getPrimaryHorizontal(selection)-editor.scrollX
                        railView.progress=(x/max(1,editor.width-editor.paddingLeft-editor.paddingRight))
                            .coerceIn(0f,1f)
                    }
                    paperView.spotlightX=railView.progress
                    paperView.invalidate()
                    railView.invalidate()
                    stage.post {
                        positionMachineAndEditor()
                        if(count>0 || before>0) paperView.pulseWriting()
                    }
                    if(count>0) applyInkCharacterStyles(editor.text,start,start+count)
                    if(count>0) {
                        railView.strike(countInsertedGraphemes(s,start,count))
                        performKeyHaptic()
                        if(soundOn) {
                            val typed=s?.getOrNull((start+count-1).coerceAtLeast(start))
                            if(typed=='\n') soundEngine?.playReturn(selectedSoundProfile,bellEnabled)
                            else if(typed==' ') soundEngine?.playSpace()
                            else soundEngine?.playKey(selectedSoundProfile)
                        }
                    }
                    if(before>0 && count==0) {
                        performKeyHaptic()
                        if(soundOn) soundEngine?.playDelete(selectedSoundProfile)
                    }
                }
            }
            override fun afterTextChanged(s:Editable?) = Unit
        })

        editor.setOnTouchListener { _,event ->
            if(event.actionMasked==android.view.MotionEvent.ACTION_UP) {
                editor.post { positionMachineAndEditor() }
            }
            false
        }
        stage.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_ ->
            positionMachineAndEditor()
        }
        root.viewTreeObserver.addOnGlobalLayoutListener {
            val visible=android.graphics.Rect()
            root.getWindowVisibleDisplayFrame(visible)
            val total=root.rootView.height
            keyboardVisible=total-visible.bottom>dp(170)
        }
        stage.post { positionMachineAndEditor() }
        applyAppearance()
    }

    private fun buildBottomDock() {
        // Floating toolbar: it sits on the paper and stays just above the keyboard.
        val frame=FrameLayout(this).apply {
            clipChildren=false
            clipToPadding=false
            setBackgroundColor(Color.TRANSPARENT)
            isClickable=false
        }
        stage.addView(frame,FrameLayout.LayoutParams(-1,-1))

        val dockWidth=min(resources.displayMetrics.widthPixels-dp(24),dp(380)).coerceAtLeast(dp(280))
        val scroll=HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled=false
            isFillViewport=true
            overScrollMode=View.OVER_SCROLL_NEVER
            clipToPadding=false
            setPadding(dp(2),dp(2),dp(2),dp(2))
            setBackgroundColor(Color.TRANSPARENT)
        }
        val bar=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER
            setPadding(dp(7),dp(5),dp(7),dp(5))
            background=android.graphics.drawable.GradientDrawable().apply {
                cornerRadius=dp(29).toFloat()
                setColor(Color.argb(249,250,249,244))
                setStroke(dp(1),Color.rgb(229,226,217))
            }
            elevation=dp(9).toFloat()
        }
        fun addDock(icon:String,description:String,action:()->Unit):IconToolButton {
            val button=IconToolButton(this,icon,description,action).apply {
                background=android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(Color.argb(48,83,91,82)),
                    android.graphics.drawable.GradientDrawable().apply {
                        shape=android.graphics.drawable.GradientDrawable.OVAL
                        setColor(Color.TRANSPARENT)
                    },null
                )
            }
            bar.addView(button,LinearLayout.LayoutParams(0,dp(46),1f).apply {
                leftMargin=dp(1)
                rightMargin=dp(1)
            })
            return button
        }

        // Order follows the reference dock from left to right.
        addDock("share","Share or export page") { shareNote() }
        addDock("save","Save page to Gallery") { savePageImageToGallery() }
        addDock("emoji","Open phone emoji keyboard") { openSystemEmojiKeyboard() }
        lampDockButton=addDock("lamp","Turn the lamp on or off") { toggleLampDirectly() }
        addDock("flower","Capsule and charms") { showCapsuleStudio() }
        addDock("ribbon","Ink and ribbon") { showRibbonStudio() }
        addDock("paper","Paper and page") { showPaperStudio() }
        addDock("box","Open Box") { showBox() }

        scroll.addView(bar,ViewGroup.LayoutParams(-1,dp(56)))
        frame.addView(scroll,FrameLayout.LayoutParams(dockWidth,dp(60),
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin=dp(12)
        })
        updateLampDockState()
    }



    private fun toggleKeyboard() {
        if (!::editor.isInitialized) return
        val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        if (keyboardVisible) {
            manager.hideSoftInputFromWindow(editor.windowToken,0)
        } else {
            editor.requestFocus()
            manager.showSoftInput(editor,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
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
    private fun applyInkCharacterStyles(
        editable:Editable?,
        rangeStart:Int=0,
        rangeEnd:Int=editable?.length ?: 0
    ) {
        if(editable==null || editable.isEmpty()) return
        val start=rangeStart.coerceIn(0,editable.length)
        val end=rangeEnd.coerceIn(start,editable.length)
        if(start>=end) return
        val oldSpans=editable.getSpans(start,end,android.text.style.ForegroundColorSpan::class.java)
        oldSpans.forEach { editable.removeSpan(it) }

        // Each ribbon has its own character: Clean is even, while Fresh,
        // Seasoned and Worn retain increasingly visible ink variation.
        val base=if(lampOn) lampInkColor()
            else darken(overrideInk ?: inkColors[selectedInk],inkDarkness)
        val red=Color.red(base)
        val green=Color.green(base)
        val blue=Color.blue(base)
        val variationRadius=when(selectedInk) {
            0 -> 2
            1 -> 3
            2 -> 5
            else -> 0
        }
        for(index in start until end) {
            val character=editable[index]
            if(character.isWhitespace() || character=='\u0336') continue
            val variation=if(variationRadius==0) 0 else
                ((index*37 + character.code*13)%(variationRadius*2+1))-variationRadius
            val factor=(100+variation)/100f
            val shade=Color.rgb(
                (red*factor).toInt().coerceIn(0,255),
                (green*factor).toInt().coerceIn(0,255),
                (blue*factor).toInt().coerceIn(0,255)
            )
            editable.setSpan(
                android.text.style.ForegroundColorSpan(shade),
                index,index+1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun countInsertedGraphemes(text:CharSequence?,start:Int,count:Int):Int {
        if(text==null || count<=0) return 0
        val safeStart=start.coerceIn(0,text.length)
        val safeEnd=(start+count).coerceIn(safeStart,text.length)
        if(safeStart>=safeEnd) return 0
        return try {
            val iterator=android.icu.text.BreakIterator.getCharacterInstance(Locale.getDefault())
            iterator.setText(text.subSequence(safeStart,safeEnd).toString())
            var total=0
            iterator.first()
            while(iterator.next()!=android.icu.text.BreakIterator.DONE) total++
            total.coerceAtLeast(1)
        } catch (_:Exception) {
            safeEnd-safeStart
        }
    }

    private fun strikeThroughGraphemes(value:String):String {
        if(value.isEmpty()) return value
        return try {
            val iterator=android.icu.text.BreakIterator.getCharacterInstance(Locale.getDefault())
            iterator.setText(value)
            val result=StringBuilder(value.length+value.length/2)
            var start=iterator.first()
            var end=iterator.next()
            while(end!=android.icu.text.BreakIterator.DONE) {
                val cluster=value.substring(start,end)
                result.append(cluster)
                if(cluster.any { !it.isWhitespace() }) result.append('\u0336')
                start=end
                end=iterator.next()
            }
            result.toString()
        } catch (_:Exception) {
            value.map { ch -> if(ch.isWhitespace()) ch.toString() else ch.toString()+"\u0336" }.joinToString("")
        }
    }

    private fun performKeyHaptic() {
        if(!hapticsEnabled || !::editor.isInitialized) return
        val constant=when(hapticStrength) {
            0 -> android.view.HapticFeedbackConstants.CLOCK_TICK
            2 -> android.view.HapticFeedbackConstants.CONTEXT_CLICK
            else -> android.view.HapticFeedbackConstants.KEYBOARD_TAP
        }
        editor.performHapticFeedback(constant)
    }

    private fun updateCounter(count:Int) { if (::counter.isInitialized) counter.text="$count / 8 000" }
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
        openSystemEmojiKeyboard()
    }

    private fun openSystemEmojiKeyboard() {
        if(!::editor.isInitialized) return
        editor.requestFocus()
        val inputMethod=getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        editor.post {
            inputMethod.showSoftInput(editor,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
    }



    private fun loadAll() {
        notes.clear()
        val notesRaw=prefs.getString("notes_json","[]") ?: "[]"
        try {
            val a=JSONArray(notesRaw)
            var skipped=0
            for(i in 0 until a.length()) {
                val o=a.optJSONObject(i)
                if(o==null) {
                    skipped++
                    continue
                }
                try {
                    notes.add(NoteRecord(
                        o.optLong("id",now()+i),o.optString("text",""),
                        o.optLong("createdAt",now()),o.optLong("updatedAt",now()),
                        o.optString("divider","Inbox"),o.optLong("deletedAt",0L),
                        o.optString("photoStampUri","").takeIf { it.isNotBlank() },
                        o.optDouble("stampX",.72).toFloat().coerceIn(.08f,.92f),
                        o.optDouble("stampY",.43).toFloat().coerceIn(.12f,.86f),
                        o.optInt("flowerBookmark",-1).coerceIn(-1,flowerBookmarkNames.lastIndex)
                    ))
                } catch (_:Exception) {
                    skipped++
                }
            }
            if(skipped>0) preserveRecoveryCopy(notesRaw)
        } catch (_:Exception) {
            // Keep the original bytes before any new note can be saved over them.
            preserveRecoveryCopy(notesRaw)
        }

        val dividersRaw=prefs.getString("dividers_json","[]") ?: "[]"
        try {
            val d=JSONArray(dividersRaw)
            for(i in 0 until d.length()) {
                val name=d.optString(i)
                if(name.isNotBlank() && !dividers.contains(name)) dividers.add(name)
            }
        } catch (_:Exception) {
            runCatching {
                val file=File(filesDir,"paper-ink-dividers-recovery-"+now()+".json")
                file.writeText(dividersRaw)
                prefs.edit().putString("dividers_recovery_file",file.name).apply()
            }
        }
    }

    private fun notesRecoveryFile():File {
        val name=prefs.getString("notes_recovery_file","paper-ink-notes-recovery.json")
            ?: "paper-ink-notes-recovery.json"
        return File(filesDir,name)
    }

    private fun dividersRecoveryFile():File {
        val name=prefs.getString("dividers_recovery_file","paper-ink-dividers-recovery.json")
            ?: "paper-ink-dividers-recovery.json"
        return File(filesDir,name)
    }

    private fun preserveRecoveryCopy(raw:String) {
        runCatching {
            val file=File(filesDir,"paper-ink-notes-recovery-"+now()+".json")
            file.writeText(raw)
            prefs.edit().putString("notes_recovery_file",file.name)
                .putBoolean("notes_recovery_available",true).apply()
        }
    }

    private fun persistNotes() {
        val a=JSONArray()
        notes.forEach { n -> a.put(JSONObject().apply {
            put("id",n.id); put("text",n.text); put("createdAt",n.createdAt)
            put("updatedAt",n.updatedAt); put("divider",n.divider); put("deletedAt",n.deletedAt)
            put("photoStampUri",n.photoStampUri ?: "")
            put("stampX",n.stampX.toDouble()); put("stampY",n.stampY.toDouble())
            put("flowerBookmark",n.flowerBookmark)
        }) }
        prefs.edit().putString("notes_json",a.toString())
            .putString("dividers_json",JSONArray(dividers).toString()).apply()
        scheduleWidgetUpdate()
    }

    private fun scheduleWidgetUpdate(delayMs:Long=850L) {
        widgetUpdateTask?.let { widgetUpdateHandler.removeCallbacks(it) }
        val task=Runnable {
            widgetUpdateTask=null
            runCatching { DeskWidgetProvider.updateAll(this) }
        }
        widgetUpdateTask=task
        widgetUpdateHandler.postDelayed(task,delayMs)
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
        lampTint=prefs.getInt("lampTint",0).coerceIn(0,2)
        lampWarmth=prefs.getInt("warmth",72).coerceIn(0,100)
        lampIntensity=prefs.getInt("intensity",62).coerceIn(0,100)
        soundOn=prefs.getBoolean("sound",true)
        correctionCrossOut=prefs.getBoolean("crossOut",false)
        curvedPaper=prefs.getBoolean("curved",true)
        ruledPaper=prefs.getBoolean("ruled",false)
        embossedMark=prefs.getBoolean("embossed",false)
        showCharm=prefs.getBoolean("charm",true)
        gardenEnabled=prefs.getBoolean("gardenEnabled",false)
        gardenStyle=prefs.getInt("gardenStyle",0).coerceIn(0,3)
        lampBeamWidth=prefs.getInt("beamWidth",78).coerceIn(28,100)
        selectedSoundProfile=prefs.getInt("soundProfile",1).coerceIn(0,2)
        bellEnabled=prefs.getBoolean("bellEnabled",true)
        selectedCharm=prefs.getInt("selectedCharm",0).coerceIn(charmNames.indices)
        selectedCharm2=prefs.getInt("selectedCharm2",8).coerceIn(charmNames.indices)
        showSecondCharm=prefs.getBoolean("showSecondCharm",false)
        showMachine=prefs.getBoolean("showMachine",true)
        selectedPaperMark=prefs.getInt("paperMark",0).coerceIn(paperMarkGlyphs.indices)
        hapticsEnabled=prefs.getBoolean("hapticsEnabled",true)
        hapticStrength=prefs.getInt("hapticStrength",1).coerceIn(0,2)
        railFollowsCaret=prefs.getBoolean("railFollowsCaret",true)
        overrideInk=if(prefs.contains("customInk")) prefs.getInt("customInk",Color.BLACK) else null
    }
    private fun persistSettings() {
        val e=prefs.edit().putInt("paper",selectedPaper).putInt("capsule",selectedCapsule)
            .putInt("rail",selectedRail).putInt("ink",selectedInk).putInt("darkness",inkDarkness)
            .putInt("fontSize",fontSize).putInt("margin",marginSize).putBoolean("lampOn",lampOn)
            .putInt("lampTint",lampTint).putInt("warmth",lampWarmth)
            .putInt("intensity",lampIntensity).putBoolean("sound",soundOn)
            .putBoolean("curved",curvedPaper).putBoolean("ruled",ruledPaper)
            .putBoolean("embossed",embossedMark).putBoolean("charm",showCharm).putBoolean("crossOut",correctionCrossOut)
            .putBoolean("gardenEnabled",gardenEnabled).putInt("gardenStyle",gardenStyle)
            .putInt("beamWidth",lampBeamWidth).putInt("soundProfile",selectedSoundProfile)
            .putBoolean("bellEnabled",bellEnabled).putInt("selectedCharm",selectedCharm)
            .putInt("selectedCharm2",selectedCharm2).putBoolean("showSecondCharm",showSecondCharm)
            .putBoolean("showMachine",showMachine)
            .putInt("paperMark",selectedPaperMark).putBoolean("hapticsEnabled",hapticsEnabled)
            .putInt("hapticStrength",hapticStrength).putBoolean("railFollowsCaret",railFollowsCaret)
        if (overrideInk!=null) e.putInt("customInk",overrideInk!!) else e.remove("customInk")
        e.apply()
    }
    private fun activeNote()=notes.firstOrNull { it.id==activeId && it.deletedAt==0L }
    private fun createNote() {
        photoStampView?.let { stage.removeView(it) }
        photoStampView = null
        val n=NoteRecord(now(),"",now(),now())
        notes.add(n); activeId=n.id
        restoringText=true
        if(::editor.isInitialized) editor.setText("")
        restoringText=false
        if(::paperView.isInitialized) paperView.setWritingActive(false)
        persistNotes(); updateCounter(0); updateNoteMeta()
    }
    private fun openNote(n:NoteRecord) {
        activeId=n.id; restoringText=true
        editor.setText(n.text); editor.setSelection(editor.text.length)
        restoringText=false; updateCounter(n.text.length); updateNoteMeta()
        railView.progress=.5f; railView.invalidate()
        stage.post {
            applyPhotoStamp(n)
            paperView.setWritingActive(false)
            positionMachineAndEditor()
        }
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
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18),dp(8),dp(18),dp(12))
        }
        val search = EditText(this).apply {
            hint = "Search your writing"
            setSingleLine(true)
            textSize = 14f
            typeface = Typeface.create("serif",Typeface.NORMAL)
            setTextColor(Color.rgb(57,54,47))
            setHintTextColor(Color.rgb(151,143,128))
            background = rounded(Color.rgb(250,248,242),Color.rgb(226,221,210))
            setPadding(dp(14),0,dp(14),0)
        }
        val tabsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabsScroll.addView(tabs)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val listScroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0,dp(5),0,dp(8))
        }
        listScroll.addView(list)
        var redrawList: (() -> Unit)? = null

        fun renderTabs() {
            tabs.removeAllViews()
            val allFilters = listOf("All") + dividers + flowerBookmarkNames.map { "Flower: $it" }
            allFilters.forEach { name ->
                val flowerIndex=if(name.startsWith("Flower: ")) flowerBookmarkNames.indexOf(name.removePrefix("Flower: ")) else -1
                val selected = when {
                    name=="All" -> currentDividerFilter.isEmpty() && currentFlowerFilter<0
                    flowerIndex>=0 -> currentFlowerFilter==flowerIndex
                    else -> currentDividerFilter==name && currentFlowerFilter<0
                }
                val tab = TextView(this).apply {
                    text = when {
                        name=="All" -> "All"
                        flowerIndex>=0 -> flowerBookmarkGlyphs[flowerIndex]+"  "+flowerBookmarkNames[flowerIndex]
                        else -> "✿  $name"
                    }
                    textSize = 11f
                    gravity = Gravity.CENTER
                    setPadding(dp(13),0,dp(13),0)
                    setTextColor(if(selected) Color.rgb(248,246,239) else Color.rgb(93,88,77))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(if(selected) Color.rgb(91,101,88) else Color.rgb(242,239,230))
                        setStroke(dp(1),if(selected) Color.rgb(91,101,88) else Color.rgb(225,220,209))
                    }
                    setOnClickListener {
                        when {
                            name=="All" -> {
                                currentDividerFilter=""
                                currentFlowerFilter=-1
                            }
                            flowerIndex>=0 -> {
                                currentDividerFilter=""
                                currentFlowerFilter=flowerIndex
                            }
                            else -> {
                                currentDividerFilter=name
                                currentFlowerFilter=-1
                            }
                        }
                        renderTabs()
                        redrawList?.invoke()
                    }
                }
                tabs.addView(tab,LinearLayout.LayoutParams(-2,dp(34)).apply {
                    rightMargin = dp(6)
                })
            }
        }
        fun renderList(query:String) {
            list.removeAllViews()
            val filtered = notes.filter {
                it.deletedAt == 0L &&
                    (it.text.contains(query,true) || it.divider.contains(query,true)) &&
                    (currentDividerFilter.isEmpty() || it.divider == currentDividerFilter) &&
                    (currentFlowerFilter<0 || it.flowerBookmark==currentFlowerFilter)
            }.sortedByDescending { it.updatedAt }
            if (filtered.isEmpty()) {
                list.addView(TextView(this).apply {
                    text = if(query.isBlank()) "Your next letter starts here." else "No letters found."
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(Color.rgb(130,122,108))
                    setPadding(dp(12),dp(35),dp(12),dp(35))
                })
                return
            }
            filtered.groupBy {
                SimpleDateFormat("MMMM yyyy",Locale.getDefault()).format(Date(it.updatedAt))
            }.forEach { (month,items) ->
                list.addView(section(month.uppercase(Locale.getDefault())).apply {
                    setPadding(dp(2),dp(17),0,dp(8))
                })
                items.forEach { note ->
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(15),dp(11),dp(15),dp(11))
                        background = android.graphics.drawable.GradientDrawable().apply {
                            cornerRadius = dp(15).toFloat()
                            setColor(Color.rgb(250,248,242))
                            setStroke(dp(1),Color.rgb(229,224,213))
                        }
                        setOnClickListener {
                            currentDividerFilter = ""
                            currentFlowerFilter = -1
                            openNote(note)
                            boxDialog?.dismiss()
                        }
                    }
                    val title = TextView(this).apply {
                        text = noteTitle(note)
                        textSize = 16f
                        typeface = Typeface.create("serif",Typeface.BOLD)
                        setTextColor(Color.rgb(55,52,45))
                        maxLines = 1
                    }
                    val excerpt = TextView(this).apply {
                        text = note.text.lineSequence().drop(1).firstOrNull { it.isNotBlank() }
                            ?: note.text.take(72).ifBlank { "A blank page, waiting." }
                        textSize = 11f
                        setTextColor(Color.rgb(132,124,109))
                        maxLines = 1
                    }
                    val detail = TextView(this).apply {
                        val flower=if(note.flowerBookmark>=0) "  •  "+flowerBookmarkGlyphs[note.flowerBookmark] else ""
                        text = SimpleDateFormat("MMM d  ·  HH:mm",Locale.getDefault()).format(Date(note.updatedAt)) +
                            "     •     " + note.divider + "     •     " + note.text.length + " chars" + flower
                        textSize = 9f
                        setTextColor(Color.rgb(155,146,130))
                    }
                    card.addView(title)
                    card.addView(excerpt,LinearLayout.LayoutParams(-1,dp(24)))
                    card.addView(detail)
                    list.addView(card,LinearLayout.LayoutParams(-1,-2).apply {
                        bottomMargin = dp(8)
                    })
                }
            }
        }
        redrawList = { renderList(search.text.toString()) }

        actions.addView(pill("+ New letter") {
            currentDividerFilter = ""
            currentFlowerFilter = -1
            createNote()
            boxDialog?.dismiss()
            editor.requestFocus()
            editor.postDelayed({ toggleKeyboard() },140L)
        },LinearLayout.LayoutParams(0,dp(39),1f))
        actions.addView(space(7))
        actions.addView(pill("Dividers") {
            boxDialog?.dismiss()
            showDividers()
        },LinearLayout.LayoutParams(0,dp(39),1f))
        actions.addView(space(7))
        actions.addView(pill("Trash") {
            boxDialog?.dismiss()
            showTrash()
        },LinearLayout.LayoutParams(0,dp(39),1f))

        panel.addView(search,LinearLayout.LayoutParams(-1,dp(46)))
        panel.addView(tabsScroll,LinearLayout.LayoutParams(-1,dp(48)))
        panel.addView(actions,LinearLayout.LayoutParams(-1,dp(45)))
        panel.addView(listScroll,LinearLayout.LayoutParams(-1,0,1f))
        search.addTextChangedListener(watcher { renderList(it) })
        renderTabs()
        renderList("")

        boxDialog = showBottomSheet("Box",panel,.91f)
    }



    private fun showDividers() {
        AlertDialog.Builder(this).setTitle("File dividers").setItems(dividers.toTypedArray()) { _,i ->
            currentDividerFilter=dividers[i]
            currentFlowerFilter=-1
            showBox()
        }.setPositiveButton("Create divider") { _,_ ->
            prompt("Divider name") { name ->
                if(name.isNotBlank() && !dividers.contains(name)) { dividers.add(name); persistNotes(); toast("Divider created") }
            }
        }.setNeutralButton("All notes") { _,_ ->
            currentDividerFilter=""
            currentFlowerFilter=-1
            showBox()
        }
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
        val items=arrayOf("Rename / title","File in a divider","Flower bookmark","Export as TXT","Export as PDF","Move to Recently Deleted")
        AlertDialog.Builder(this).setTitle("Letter actions").setItems(items) { _,i ->
            when(i) {
                0 -> prompt("Letter title") { title ->
                    val lines=editor.text.toString().lines().toMutableList()
                    if(lines.isEmpty()) lines.add(title) else lines[0]=title
                    editor.setText(lines.joinToString("\n")); editor.setSelection(editor.text.length)
                }
                1 -> fileCurrentNote()
                2 -> showFlowerBookmarkPicker()
                3 -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type="text/plain"; putExtra(Intent.EXTRA_TITLE,"letter.txt")
                },reqTextOut)
                4 -> choosePdfSize()
                5 -> { activeNote()?.deletedAt=now(); persistNotes(); createNote(); toast("Moved to Recently Deleted") }
            }
        }.setNegativeButton("Cancel",null).show()
    }

    private val firstLinePrompts = listOf(
        "Dear someone I have not spoken to in years,",
        "I found a small thing that reminded me of you.",
        "There is something I have been meaning to say.",
        "If this day had a title, it would be…",
        "The light looked different this morning.",
        "I want to remember the sound of…",
        "Today I noticed something I usually walk past.",
        "A place I would return to without thinking is…",
        "The kindest thing someone said to me was…",
        "I have changed my mind about…",
        "A little ritual that makes a day better is…",
        "The first thing I remember about home is…",
        "I wish I had asked one more question about…",
        "There is a story behind this ordinary object.",
        "A letter I will keep even if I never send it…",
        "The weather outside matches the way I feel.",
        "I keep a small collection of…",
        "One thing I want to make time for is…",
        "The best part of an unplanned afternoon is…",
        "I still remember the exact moment when…",
        "A sound that takes me somewhere else is…",
        "If I could leave a note for tomorrow, it would say…",
        "The most interesting thing on my desk is…",
        "I felt proud of myself when…",
        "A question I keep returning to is…",
        "Somewhere I have never been but can imagine clearly…",
        "I would describe this season as…",
        "A small promise I can keep today is…",
        "The colour I would give this memory is…",
        "I did not expect to enjoy…",
        "A person who taught me to notice details…",
        "The story began with a folded piece of paper.",
        "At the edge of the town, there was a quiet room.",
        "Nobody noticed the envelope until the rain stopped.",
        "The machine made one last sound, then fell silent.",
        "Every winter, the same flower appeared by the gate.",
        "I opened the old book to a page with no number.",
        "The train was late, and that changed everything.",
        "On the table sat a key that belonged to nobody.",
        "The note was short, but it changed the afternoon.",
        "I keep thinking about the road we did not take.",
        "A perfect day would have room for…",
        "Today I am grateful for the ordinary fact that…",
        "A little piece of beauty I almost missed…",
        "The person I want to thank is…",
        "I feel most like myself when…",
        "A memory worth keeping in a small box…",
        "The next chapter of my life might begin with…",
        "The first page of this notebook smells like…",
        "I heard a voice calling from the other side of the garden.",
        "The old photograph had a date, but no names.",
        "There was a blue door at the end of the corridor.",
        "I kept the ticket because it reminded me of…",
        "The rain arrived just as we finished talking.",
        "A sentence I would like to hear today is…",
        "I never noticed how many shades of green there are.",
        "The quietest place I know is…",
        "I started collecting moments when…",
        "A letter from the future might begin like this…",
        "The window was open, and somewhere a radio played.",
        "The little shop on the corner always smelled of…",
        "If I could keep one hour from today, it would be…",
        "I found a map folded inside a coat pocket.",
        "Someone had left a flower between the pages.",
        "The sky changed colour before anyone noticed.",
        "There is a familiar road I have not walked in years.",
        "A tiny detail that made me smile today…",
        "I would like to learn the history of…",
        "The most comforting sound in my home is…",
        "A meal that tastes like a memory is…",
        "I remember the first time I understood…",
        "A small adventure can begin with…",
        "The lamp made a warm circle on the desk.",
        "I saved this scrap of paper because…",
        "The best conversations begin with…",
        "One thing I would tell my younger self…",
        "A place that feels like a deep breath…",
        "The morning began with an unexpected message.",
        "I wonder what the trees have seen from here.",
        "A kind gesture I still remember…",
        "The object I would rescue from my desk is…",
        "There is a song I associate with this street.",
        "I wish more people knew that…",
        "A moment I would like to photograph in words…",
        "The first thing I noticed when I arrived was…",
        "A tradition I hope never disappears…",
        "I have a soft spot for places that…",
        "The most useful thing I learned this year…",
        "A colour that belongs to a person I know…",
        "The letter sat unopened beside the lamp.",
        "The door clicked shut, but the footsteps continued.",
        "At sunrise, the whole street seemed unfamiliar.",
        "I found a second message written beneath the first.",
        "The clock stopped, yet the room kept changing.",
        "A parcel arrived with no return address.",
        "The garden gate was open for the first time.",
        "The last train carried a single forgotten suitcase.",
        "A stranger left a drawing on the table.",
        "The handwriting looked familiar, but the words did not.",
        "I turned the page and found a pressed leaf.",
        "The tiny bell rang whenever the wind changed.",
        "Behind the curtain was a view I had never seen.",
        "The notebook belonged to someone who loved maps.",
        "A small light appeared in the empty house.",
        "The envelope was sealed with a paper flower.",
        "The path ended at a bench facing the sea.",
        "I found a list of names with one name missing.",
        "The first snowfall covered every footprint.",
        "A postcard arrived many years after it was sent.",
        "The key fitted a drawer nobody remembered.",
        "The typewriter ribbon held a message in faded ink.",
        "I woke to the sound of pages turning.",
        "There was one chair left beside the window.",
        "The photograph showed a place that no longer existed.",
        "A parcel of seeds came with a handwritten note.",
        "The old station clock was five minutes ahead.",
        "I opened the music box and heard a familiar tune.",
        "The village had a rule about leaving lamps lit.",
        "A paper boat drifted into the quiet harbour.",
        "The bookshop owner knew exactly which story I needed.",
        "I found my own handwriting in a book I had never read.",
        "The afternoon light made the dust look like gold.",
        "A path of small stones led to the greenhouse."
    )

    private fun showWritingPrompts() {
        val panel=studioPanel()
        val search=EditText(this).apply {
            hint="Search first lines"
            setSingleLine(true)
            textSize=14f
            background=rounded(Color.rgb(250,248,242),Color.rgb(226,221,210))
            setPadding(dp(12),0,dp(12),0)
        }
        val scroll=ScrollView(this)
        val list=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(0,dp(7),0,dp(10))
        }
        scroll.addView(list)
        panel.addView(search,LinearLayout.LayoutParams(-1,dp(44)))
        panel.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        lateinit var sheet:android.app.Dialog
        fun render(query:String) {
            list.removeAllViews()
            val matches=firstLinePrompts.filter { it.contains(query.trim(),true) }
            if(matches.isEmpty()) {
                list.addView(label("No first lines found.",12f,Color.GRAY))
                return
            }
            matches.forEachIndexed { index,prompt ->
                val row=TextView(this).apply {
                    text=prompt
                    textSize=13f
                    typeface=Typeface.create("serif",Typeface.NORMAL)
                    setTextColor(Color.rgb(70,64,54))
                    gravity=Gravity.CENTER_VERTICAL
                    setPadding(dp(11),dp(6),dp(11),dp(6))
                    background=android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius=dp(10).toFloat()
                        setColor(if(index%2==0) Color.rgb(250,248,242) else Color.rgb(244,240,231))
                    }
                    setOnClickListener {
                        insertAtCursor(prompt)
                        sheet.dismiss()
                        editor.requestFocus()
                        editor.postDelayed({ toggleKeyboard() },100L)
                    }
                }
                list.addView(row,LinearLayout.LayoutParams(-1,dp(52)).apply {
                    bottomMargin=dp(5)
                })
            }
        }
        search.addTextChangedListener(watcher { render(it) })
        render("")
        sheet=showBottomSheet("First lines",panel,.86f)
    }

    private fun showStudio() {
        val p = studioPanel()
        p.addView(section("MAKE THE PAGE YOURS"))
        p.addView(choiceRow("Paper & page layout",false) { showPaperStudio() })
        p.addView(choiceRow("Ribbon & imperfect ink",false) { showRibbonStudio() })
        p.addView(choiceRow("Capsule & rail",false) { showCapsuleStudio() })
        p.addView(choiceRow("Lamp & night writing",false) { showLampStudio() })
        p.addView(choiceRow("Sound & touch",false) { showSoundStudio() })
        p.addView(choiceRow("First lines & writing prompts",false) { showWritingPrompts() })
        p.addView(choiceRow("Marks, flowers & charms",false) { showDecorStudio() })
        p.addView(section("YOUR LETTERS"))
        p.addView(choiceRow("Backup & restore",false) { showBackupMenu() })
        p.addView(choiceRow("Find a setting",false) { showSettingsSearch() })
        p.addView(choiceRow("File this letter",false) { fileCurrentNote() })
        p.addView(choiceRow("Letter actions",false) { showNoteActions() })
        showPanel("Studio",p)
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
        val scroller = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0,0,0,dp(18))
        }
        scroller.addView(panel)
        showBottomSheet(title,scroller,.88f)
    }

    private fun showBottomSheet(
        title:String,
        body:View,
        heightFraction:Float
    ):android.app.Dialog {
        val dialog = android.app.Dialog(this)
        val surface = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18),dp(8),dp(18),dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadii = floatArrayOf(
                    dp(27).toFloat(),dp(27).toFloat(),dp(27).toFloat(),dp(27).toFloat(),
                    0f,0f,0f,0f
                )
                setColor(Color.rgb(247,244,235))
                setStroke(dp(1),Color.rgb(230,224,210))
            }
            elevation = dp(12).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(3),dp(6),dp(2),dp(9))
        }
        val heading = TextView(this).apply {
            text = title
            textSize = 22f
            typeface = Typeface.create("serif",Typeface.BOLD)
            setTextColor(Color.rgb(49,47,41))
        }
        header.addView(heading,LinearLayout.LayoutParams(0,dp(48),1f))
        val done = TextView(this).apply {
            text = "Done"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(77,87,74))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(17).toFloat()
                setColor(Color.rgb(235,232,221))
                setStroke(dp(1),Color.rgb(221,216,203))
            }
            setPadding(dp(15),0,dp(15),0)
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(done,LinearLayout.LayoutParams(-2,dp(34)))
        surface.addView(header,LinearLayout.LayoutParams(-1,dp(57)))
        surface.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        dialog.setContentView(surface)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setDimAmount(.42f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(-1,(this@MainActivity.resources.displayMetrics.heightPixels*heightFraction).toInt())
            setGravity(Gravity.BOTTOM)
        }
        return dialog
    }

    private fun showPaperStudio() {
        val p=studioPanel()
        p.addView(section("PAPER"))
        papers.forEachIndexed { i,item ->
            p.addView(choiceRow(item.name,i==selectedPaper) {
                selectedPaper=i
                applyAppearance()
            })
        }
        p.addView(section("PAGE"))
        p.addView(toggleRow("Curved sheet",curvedPaper) {
            curvedPaper=it
            applyAppearance()
        })
        p.addView(toggleRow("Ruled lines",ruledPaper) {
            ruledPaper=it
            applyAppearance()
        })
        p.addView(toggleRow("Embossed letterhead",embossedMark) {
            embossedMark=it
            applyAppearance()
        })
        p.addView(section("TYPE SIZE"))
        listOf("Small" to 16,"Regular" to 19,"Large" to 22,"Larger" to 26).forEach { (name,size) ->
            p.addView(choiceRow(name,fontSize==size) {
                fontSize=size
                editor.textSize=size.toFloat()
                persistSettings()
            })
        }
        p.addView(section("PAGE MARGINS"))
        p.addView(choiceRow("Wide",marginSize>=28) {
            marginSize=36
            editor.setPadding(dp(marginSize),dp(36),dp(marginSize),editor.paddingBottom)
            persistSettings()
        })
        p.addView(choiceRow("Narrow",marginSize<28) {
            marginSize=18
            editor.setPadding(dp(marginSize),dp(36),dp(marginSize),editor.paddingBottom)
            persistSettings()
        })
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
        val p=studioPanel()
        p.addView(section("CAPSULE COLLECTION"))
        val capsuleScroll=ScrollView(this)
        val capsuleList=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        capsuleNames.forEachIndexed { i,name ->
            capsuleList.addView(choiceRow(name,i==selectedCapsule) {
                selectedCapsule=i
                applyAppearance()
            })
        }
        capsuleScroll.addView(capsuleList)
        p.addView(capsuleScroll,LinearLayout.LayoutParams(-1,dp(220)))
        p.addView(section("RAIL MATERIAL"))
        railNames.forEachIndexed { i,name ->
            p.addView(choiceRow(name,i==selectedRail) {
                selectedRail=i
                applyAppearance()
            })
        }
        p.addView(section("CHARMS & PEGBOARD"))
        p.addView(choiceRow("Open the charm pegboard",false) { showPegboard() })
        p.addView(toggleRow("Show first charm",showCharm) {
            showCharm=it
            applyAppearance()
        })
        p.addView(toggleRow("Hang a second charm",showSecondCharm) {
            showSecondCharm=it
            applyAppearance()
        })
        p.addView(section("MOVEMENT"))
        p.addView(toggleRow("Follow the writing cursor",railFollowsCaret) {
            railFollowsCaret=it
            persistSettings()
        })
        showPanel("Capsule & charms",p)
    }

    private fun showPegboard() {
        val panel=studioPanel()
        var targetSlot=0
        val slots=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER
        }
        val board=android.widget.GridLayout(this).apply {
            columnCount=3
            setPadding(dp(10),dp(10),dp(10),dp(10))
            background=android.graphics.drawable.GradientDrawable().apply {
                cornerRadius=dp(18).toFloat()
                setColor(Color.rgb(229,222,207))
                setStroke(dp(1),Color.rgb(208,198,178))
            }
        }
        fun renderBoard() {
            board.removeAllViews()
            charmNames.forEachIndexed { index,name ->
                val selected=if(targetSlot==0) selectedCharm==index else selectedCharm2==index
                val tile=LinearLayout(this).apply {
                    orientation=LinearLayout.VERTICAL
                    gravity=Gravity.CENTER
                    setPadding(dp(4),dp(7),dp(4),dp(6))
                    background=android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius=dp(12).toFloat()
                        setColor(if(selected) Color.rgb(247,244,233) else Color.rgb(238,232,219))
                        setStroke(dp(if(selected) 2 else 1),
                            if(selected) Color.rgb(113,128,107) else Color.rgb(215,206,190))
                    }
                    val glyph=TextView(this@MainActivity).apply {
                        text=charmGlyphs[index]
                        textSize=27f
                        gravity=Gravity.CENTER
                        setTextColor(Color.rgb(110,91,67))
                    }
                    val caption=TextView(this@MainActivity).apply {
                        text=name
                        textSize=9f
                        gravity=Gravity.CENTER
                        maxLines=2
                        setTextColor(Color.rgb(86,78,65))
                    }
                    addView(glyph,LinearLayout.LayoutParams(-1,dp(35)))
                    addView(caption,LinearLayout.LayoutParams(-1,dp(28)))
                    setOnClickListener {
                        if(targetSlot==0) {
                            selectedCharm=index
                            showCharm=true
                        } else {
                            selectedCharm2=index
                            showSecondCharm=true
                        }
                        applyAppearance()
                        renderBoard()
                    }
                }
                board.addView(tile,android.widget.GridLayout.LayoutParams().apply {
                    width=0
                    height=dp(76)
                    columnSpec=android.widget.GridLayout.spec(index%3,1f)
                    rowSpec=android.widget.GridLayout.spec(index/3)
                    setMargins(dp(3),dp(3),dp(3),dp(3))
                })
            }
        }
        val slotButtons=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER
            addView(pill("Main hook") { targetSlot=0; renderBoard() },
                LinearLayout.LayoutParams(0,dp(39),1f))
            addView(space(8))
            addView(pill("Second hook") { targetSlot=1; renderBoard() },
                LinearLayout.LayoutParams(0,dp(39),1f))
        }
        panel.addView(section("CHOOSE WHERE THE CHARM HANGS"))
        panel.addView(slotButtons,LinearLayout.LayoutParams(-1,dp(43)))
        panel.addView(toggleRow("Show both charms",showSecondCharm) {
            showSecondCharm=it
            applyAppearance()
            renderBoard()
        })
        panel.addView(board,LinearLayout.LayoutParams(-1,-2).apply {
            topMargin=dp(8)
        })
        renderBoard()
        showPanel("Charms & pegboard",panel)
    }

    private fun showLampStudio() {
        val p=studioPanel()
        p.addView(section("NIGHT WRITING"))
        p.addView(toggleRow("Lamp on",lampOn) {
            lampOn=it
            applyAppearance()
        })
        p.addView(toggleRow("Show machine and rail",showMachine) {
            showMachine=it
            applyAppearance()
        })
        p.addView(section("LAMP COLOUR"))
        listOf("Warm ivory","Rose","Sage").forEachIndexed { index,name ->
            p.addView(choiceRow(name,lampTint==index) {
                lampTint=index
                applyAppearance()
            })
        }
        p.addView(section("LIGHT"))
        p.addView(seekRow("Warmth",0,100,lampWarmth) {
            lampWarmth=it
            applyAppearance()
        })
        p.addView(seekRow("Intensity",0,100,lampIntensity) {
            lampIntensity=it
            applyAppearance()
        })
        p.addView(seekRow("Beam width",28,100,lampBeamWidth) {
            lampBeamWidth=it
            applyAppearance()
        })
        p.addView(label("Hold the capsule to switch the lamp on or off.",11f,Color.GRAY))
        showPanel("Night light",p)
    }

    private fun showSoundStudio() {
        val p=studioPanel()
        p.addView(section("TYPEWRITER SOUND"))
        p.addView(toggleRow("Mechanical key sounds",soundOn) {
            soundOn=it
            persistSettings()
        })
        listOf("Soft","Classic","Heavy").forEachIndexed { i,name ->
            p.addView(choiceRow(name,selectedSoundProfile==i) {
                selectedSoundProfile=i
                persistSettings()
                soundEngine?.playKey(selectedSoundProfile,.9f)
            })
        }
        p.addView(choiceRow("Test spacebar",false) {
            soundEngine?.playSpace(.75f)
        })
        p.addView(choiceRow("Test backspace",false) {
            soundEngine?.playDelete(selectedSoundProfile)
        })
        p.addView(choiceRow("Test return and bell",false) {
            soundEngine?.playReturn(selectedSoundProfile,bellEnabled)
        })
        p.addView(toggleRow("Return bell",bellEnabled) {
            bellEnabled=it
            persistSettings()
            if(it) soundEngine?.playReturn(selectedSoundProfile,true)
        })
        p.addView(section("TOUCH FEEDBACK"))
        p.addView(toggleRow("Mechanical haptics",hapticsEnabled) {
            hapticsEnabled=it
            persistSettings()
        })
        listOf("Soft","Normal","Strong").forEachIndexed { i,name ->
            p.addView(choiceRow(name,hapticStrength==i) {
                hapticStrength=i
                persistSettings()
                performKeyHaptic()
            })
        }
        p.addView(choiceRow("No sound? Open Android sound settings",false) {
            try { startActivity(Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)) }
            catch (_:Exception) { toast("Check your phone media volume and silent mode.") }
        })
        p.addView(section("CORRECTIONS"))
        p.addView(toggleRow("Keep deleted letters crossed out",correctionCrossOut) {
            correctionCrossOut=it
            pendingDeletedText=""
            persistSettings()
        })
        showPanel("Sound & touch",p)
    }

    private fun showDecorStudio() {
        val p=studioPanel()
        p.addView(section("PAPER GARDEN"))
        p.addView(toggleRow("Show a garden in the margins",gardenEnabled) {
            gardenEnabled=it
            applyAppearance()
        })
        listOf("Ivy","Violets","Daisies","Wildflowers").forEachIndexed { i,name ->
            p.addView(choiceRow(name,gardenStyle==i) {
                gardenStyle=i
                gardenEnabled=true
                applyAppearance()
            })
        }
        p.addView(section("PAPER MARK COLLECTION"))
        p.addView(toggleRow("Emboss a paper mark",embossedMark) {
            embossedMark=it
            applyAppearance()
        })
        paperMarkNames.forEachIndexed { i,name ->
            p.addView(choiceRow(paperMarkGlyphs[i]+"   "+name,selectedPaperMark==i) {
                selectedPaperMark=i
                embossedMark=true
                applyAppearance()
            })
        }
        p.addView(section("PHOTO STAMP"))
        p.addView(choiceRow("Choose a photo",false) { pickPhotoStamp() })
        p.addView(choiceRow("Remove photo stamp",false) { clearPhotoStamp() })
        showPanel("Garden & keepsakes",p)
    }

    private fun showSettingsSearch() {
        val p=studioPanel()
        val input=EditText(this).apply {
            hint="Search every setting"
            setSingleLine(true)
            textSize=14f
            background=rounded(Color.rgb(250,248,242),Color.rgb(226,221,210))
            setPadding(dp(12),0,dp(12),0)
        }
        val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        p.addView(input,LinearLayout.LayoutParams(-1,dp(44)))
        p.addView(results)
        val entries=listOf(
            "Paper collection and page shape" to { showPaperStudio() },
            "Type size and writing margins" to { showPaperStudio() },
            "Ribbon and ink character" to { showRibbonStudio() },
            "Capsule collection and rail finish" to { showCapsuleStudio() },
            "Charms and pegboard" to { showCapsuleStudio() },
            "Night lamp and beam" to { showLampStudio() },
            "Paper gardens and flowers" to { showDecorStudio() },
            "Embossed paper marks" to { showDecorStudio() },
            "Photo stamps" to { showDecorStudio() },
            "Mechanical key sounds and bell" to { showSoundStudio() },
            "Haptic feedback" to { showSoundStudio() },
            "Corrections and crossed-out letters" to { showSoundStudio() },
            "Find text in this letter" to { showFindInLetter() },
            "Box, monthly groups and dividers" to { showBox() },
            "Recently Deleted" to { showTrash() },
            "Backup and restore" to { showBackupMenu() },
            "Print-ready PDF and page size" to { choosePdfSize() },
            "Emoji picker" to { showEmojiPicker() },
            "First lines and writing prompts" to { showWritingPrompts() },
            "Letter actions" to { showNoteActions() }
        )
        fun render(query:String) {
            results.removeAllViews()
            val filtered=entries.filter { it.first.contains(query.trim(),true) }
            if(filtered.isEmpty()) {
                results.addView(label("No settings found.",12f,Color.GRAY))
            } else {
                filtered.forEach { (name,action) ->
                    results.addView(choiceRow(name,false) { action() })
                }
            }
        }
        input.addTextChangedListener(watcher { render(it) })
        render("")
        showPanel("Find a setting",p)
    }

    private fun lampInkColor():Int = when(lampTint) {
        1 -> Color.rgb(91,59,66)
        2 -> Color.rgb(55,72,48)
        else -> Color.rgb(76,61,42)
    }

    private fun lampGlowColor():Int = when(lampTint) {
        1 -> Color.argb(112,255,188,199)
        2 -> Color.argb(108,190,224,171)
        else -> Color.argb(118,255,218,157)
    }

    private fun toggleLampDirectly() {
        lampOn=!lampOn
        applyAppearance()
        toast(if(lampOn) "Lamp on" else "Lamp off")
    }

    private fun updateLampDockState() {
        lampDockButton?.background=android.graphics.drawable.GradientDrawable().apply {
            shape=android.graphics.drawable.GradientDrawable.OVAL
            setColor(if(lampOn) Color.rgb(225,196,139) else Color.TRANSPARENT)
            setStroke(dp(1),if(lampOn) Color.rgb(194,157,98) else Color.TRANSPARENT)
        }
        lampDockButton?.invalidate()
    }

    private fun applyAppearance() {
        if(!::root.isInitialized || !::editor.isInitialized) return
        val paper = papers[selectedPaper]
        val desk = if(lampOn) Color.rgb(12,12,11) else Color.rgb(32,33,34)
        root.setBackgroundColor(desk)
        stage.setBackgroundColor(desk)
        paperView.paperColor = paper.color
        paperView.deskColor = desk
        paperView.accentColor = paper.accent
        paperView.curved = curvedPaper
        paperView.cornerRadiusDp = paperCurve
        paperView.ruled = ruledPaper
        paperView.embossed = embossedMark
        paperView.lampOn = lampOn
        paperView.lampTint = lampTint
        paperView.lampWarmth = lampWarmth
        paperView.lampIntensity = lampIntensity
        paperView.lampBeamWidth = lampBeamWidth
        paperView.gardenEnabled = gardenEnabled
        paperView.gardenStyle = gardenStyle
        paperView.paperMarkGlyph = paperMarkGlyphs[selectedPaperMark]
        val ink = overrideInk ?: inkColors[selectedInk]
        paperView.inkColor = ink
        editor.setTextColor(if(lampOn) lampInkColor() else darken(ink,inkDarkness))
        if(lampOn) editor.setShadowLayer(dp(5).toFloat(),0f,0f,lampGlowColor())
        else editor.setShadowLayer(0f,0f,0f,Color.TRANSPARENT)
        applyInkCharacterStyles(editor.text)
        editor.textSize = fontSize.toFloat()
        editor.typeface = Typeface.create("monospace",Typeface.NORMAL)
        editor.setLineSpacing(dp(4).toFloat(),1.06f)
        editor.setPadding(dp(marginSize),dp(36),dp(marginSize),editor.paddingBottom)
        railView.capsuleWidth = railCapsuleWidth
        railView.capsuleHeight = railCapsuleHeight
        railView.railThickness = railThickness
        railView.capsuleColor = capsuleColors[selectedCapsule]
        railView.railColor = railColors[selectedRail]
        railView.capsuleStyle = selectedCapsule
        railView.lampOn = lampOn
        railView.lampTint = lampTint
        railView.charm = showCharm
        railView.charmGlyph = charmGlyphs[selectedCharm]
        railView.secondCharm = showSecondCharm
        railView.charmGlyph2 = charmGlyphs[selectedCharm2]
        railView.visibility = if(showMachine) View.VISIBLE else View.GONE
        paperView.invalidate()
        railView.invalidate()
        window.statusBarColor = desk
        window.navigationBarColor = desk
        window.decorView.systemUiVisibility = 0
        positionMachineAndEditor()
        updateLampDockState()
        persistSettings()
    }

    private fun darken(c:Int,v:Int)=Color.rgb((Color.red(c)*v/100f).toInt(),(Color.green(c)*v/100f).toInt(),(Color.blue(c)*v/100f).toInt())

    private fun positionMachineAndEditor() {
        if(!::stage.isInitialized || !::railView.isInitialized ||
            !::paperView.isInitialized || !::editor.isInitialized || stage.height<=0) return
        val layout=editor.layout
        val offset=editor.selectionStart.coerceIn(0,editor.length())
        val line=if(layout!=null) layout.getLineForOffset(offset) else 0
        val cursorBaseline=if(layout!=null && layout.lineCount>0)
            (editor.top+layout.getLineBaseline(line)-editor.scrollY).toFloat()
        else stage.height-dp(150).toFloat()
        val targetY=(cursorBaseline+dp(46))
            .coerceIn(dp(96).toFloat(),(stage.height-dp(64)).toFloat())
        val top=(targetY-dp(91)).toInt()
        val params=railView.layoutParams as? FrameLayout.LayoutParams
        if(params!=null && (params.topMargin!=top || params.gravity!=(Gravity.TOP or Gravity.START))) {
            params.gravity=Gravity.TOP or Gravity.START
            params.topMargin=top
            params.bottomMargin=0
            railView.layoutParams=params
        }
        val bottomPadding=if(showMachine) dp(150) else dp(94)
        if(editor.paddingBottom!=bottomPadding) {
            editor.setPadding(dp(marginSize),dp(26),dp(marginSize),bottomPadding)
        }
        if(layout!=null && offset<=editor.length()) {
            val x=layout.getPrimaryHorizontal(offset)-editor.scrollX
            railView.progress=(x/max(1,editor.width-editor.paddingLeft-editor.paddingRight)).coerceIn(0f,1f)
        }
        paperView.spotlightX=railView.progress
        paperView.spotlightY=targetY
        paperView.invalidate()
        railView.invalidate()
    }



    private fun playKey() {
        soundEngine?.playKey(selectedSoundProfile)
    }
    private fun shareNote() {
        val panel=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(6),dp(6),dp(6),dp(8))
        }
        lateinit var sheet: android.app.Dialog
        panel.addView(pill("Share as text") {
            sheet.dismiss()
            shareTextNote()
        },LinearLayout.LayoutParams(-1,dp(44)).apply { bottomMargin=dp(8) })
        panel.addView(pill("Save page image to Gallery") {
            sheet.dismiss()
            savePageImageToGallery()
        },LinearLayout.LayoutParams(-1,dp(44)).apply { bottomMargin=dp(8) })
        panel.addView(pill("Share the page as an image") {
            sheet.dismiss()
            sharePageImage()
        },LinearLayout.LayoutParams(-1,dp(44)).apply { bottomMargin=dp(8) })
        panel.addView(pill("Centre writing on the page") {
            sheet.dismiss()
            sharePageImage(centerOnPage=true)
        },LinearLayout.LayoutParams(-1,dp(44)).apply { bottomMargin=dp(8) })
        panel.addView(pill("Vertical 9:16 story image") {
            sheet.dismiss()
            sharePageImage(centerOnPage=true,storyFormat=true)
        },LinearLayout.LayoutParams(-1,dp(44)).apply { bottomMargin=dp(8) })
        panel.addView(pill("Export print-ready PDF") {
            sheet.dismiss()
            choosePdfSize()
        },LinearLayout.LayoutParams(-1,dp(44)))
        sheet=showBottomSheet("Share letter",panel,.46f)
    }

    private fun savePageImageToGallery() {
        if(editor.text.isNullOrBlank()) {
            toast("Write something first")
            return
        }
        if(Build.VERSION.SDK_INT<29 &&
            checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE),
                reqGalleryPermission
            )
            return
        }
        sharePageImage(saveToGallery=true)
    }

    private fun safeImageName(value:String):String {
        val cleaned=value
            .replace(Regex("[^A-Za-z0-9 _-]"),"")
            .trim()
            .replace(Regex("\\s+"),"-")
            .take(42)
        return cleaned.ifBlank { "Paper-Ink-Letter" }
    }

    private fun shareTextNote() {
        val body=editor.text.toString()
        if(body.isBlank()) {
            toast("Write something first")
            return
        }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type="text/plain"
            putExtra(Intent.EXTRA_SUBJECT,"Paper & Ink")
            putExtra(Intent.EXTRA_TEXT,body)
        },"Share your letter"))
    }

    private fun decodePhotoForExport(uri:Uri,maxDimension:Int):Bitmap? {
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
        val longest=max(bounds.outWidth,bounds.outHeight).coerceAtLeast(1)
        var sample=1
        while(longest/sample>maxDimension*2) sample*=2
        val options=BitmapFactory.Options().apply { inSampleSize=sample }
        return contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it,null,options)
        }
    }

    private fun drawShareMachine(canvas:Canvas,pageWidth:Int,baseline:Float,caretX:Float) {
        val d=pageWidth/1080f
        val left=42f*d
        val right=pageWidth-42f*d
        val y=baseline.coerceIn(220f*d,1320f*d)
        val x=caretX.coerceIn(138f*d,pageWidth-138f*d)
        val rail=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader=LinearGradient(0f,y-4f*d,0f,y+4f*d,
                intArrayOf(Color.rgb(26,28,29),railColors[selectedRail],Color.rgb(42,45,45)),
                null,Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(left,y-3.6f*d,right,y+3.6f*d),4f*d,4f*d,rail)
        rail.shader=null
        rail.color=Color.rgb(25,27,28)
        canvas.drawRoundRect(RectF(left,y-9f*d,left+10f*d,y+9f*d),3f*d,3f*d,rail)
        canvas.drawRoundRect(RectF(right-10f*d,y-9f*d,right,y+9f*d),3f*d,3f*d,rail)

        val capsuleWidth=92f*d
        val capsuleHeight=34f*d
        val bounds=RectF(
            x-capsuleWidth/2,y-capsuleHeight/2,
            x+capsuleWidth/2,y+capsuleHeight/2
        )
        val body=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader=LinearGradient(bounds.left,bounds.top,bounds.right,bounds.bottom,
                intArrayOf(
                    lightenPaper(capsuleColors[selectedCapsule],.3f),
                    capsuleColors[selectedCapsule],
                    darken(capsuleColors[selectedCapsule],84)
                ),null,Shader.TileMode.CLAMP)
            setShadowLayer(7f*d,0f,3f*d,Color.argb(115,0,0,0))
        }
        canvas.drawRoundRect(bounds,capsuleHeight*.48f,capsuleHeight*.48f,body)
        body.clearShadowLayer()
        body.shader=null
        body.color=Color.argb(115,255,255,255)
        canvas.drawRoundRect(
            RectF(bounds.left+12f*d,bounds.top+5f*d,bounds.right-13f*d,bounds.top+9f*d),
            3f*d,3f*d,body
        )

        body.color=Color.rgb(39,42,41)
        canvas.drawRoundRect(
            RectF(x-2.2f*d,bounds.top-15f*d,x+2.2f*d,bounds.top+1f*d),
            2f*d,2f*d,body
        )
        body.shader=LinearGradient(x-9f*d,bounds.top-19f*d,x+9f*d,bounds.top-14f*d,
            intArrayOf(Color.rgb(46,49,48),Color.rgb(190,185,170),Color.rgb(57,59,57)),
            null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(
            RectF(x-9f*d,bounds.top-19f*d,x+9f*d,bounds.top-14f*d),
            2f*d,2f*d,body
        )
        body.shader=null
        body.color=Color.rgb(121,183,130)
        canvas.drawCircle(bounds.left+15f*d,y,2f*d,body)
        body.color=Color.rgb(224,175,96)
        canvas.drawCircle(bounds.left+27f*d,y,2f*d,body)
        body.color=Color.rgb(116,124,115)
        canvas.drawCircle(bounds.left+39f*d,y,2f*d,body)

        fun drawCharm(anchor:Float,glyph:String,drop:Float) {
            body.color=Color.rgb(155,128,91)
            body.style=Paint.Style.STROKE
            body.strokeWidth=1f*d
            canvas.drawLine(anchor,y+capsuleHeight/2-2f*d,anchor,y+drop-5f*d,body)
            body.style=Paint.Style.FILL
            body.color=Color.rgb(242,235,215)
            body.textSize=16f*d
            body.typeface=Typeface.create("serif",Typeface.BOLD)
            canvas.drawText(glyph,anchor-7f*d,y+drop+5f*d,body)
        }
        if(showCharm) drawCharm(bounds.right-10f*d,charmGlyphs[selectedCharm],18f*d)
        if(showSecondCharm) drawCharm(bounds.left+10f*d,charmGlyphs[selectedCharm2],27f*d)
    }

    private fun sharePageImage(
        centerOnPage:Boolean=false,
        storyFormat:Boolean=false,
        saveToGallery:Boolean=false
    ) {
        val content=editor.text?.toString().orEmpty()
        if(content.isBlank()) {
            toast("Write something first")
            return
        }
        try {
            val pageWidth=1080
            val pageHeight=if(storyFormat) 1920 else 1440
            val margin=104
            val topMargin=if(storyFormat) 190 else 142
            val footer=if(storyFormat) 120 else 90
            val textPaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color=darken(overrideInk ?: inkColors[selectedInk],inkDarkness)
                textSize=30f
                typeface=Typeface.create("monospace",Typeface.NORMAL)
            }
            val richContent:CharSequence=if(lampOn) content else editor.text
            val layout=StaticLayout.Builder.obtain(
                richContent,0,richContent.length,textPaint,pageWidth-margin*2
            ).setAlignment(if(centerOnPage) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setIncludePad(true)
                .setLineSpacing(4f,1.04f)
                .build()
            val printableHeight=pageHeight-topMargin-margin-footer
            val pageCount=max(1,(layout.height+printableHeight-1)/printableHeight)
            val note=activeNote()
            val caretOffset=editor.selectionStart.coerceIn(0,content.length)
            val caretLine=layout.getLineForOffset(caretOffset)
            val caretPage=(layout.getLineTop(caretLine)/printableHeight).coerceIn(0,pageCount-1)
            val caretX=margin+layout.getPrimaryHorizontal(caretOffset)
            val caretY=(topMargin+layout.getLineBaseline(caretLine)-caretPage*printableHeight).toFloat()
            val title=note?.let { noteTitle(it) } ?: "Untitled letter"
            val directory=File(cacheDir,"shared-pages").apply { mkdirs() }
            val uris=ArrayList<Uri>()
            var savedCount=0
            val savedUris=ArrayList<Uri>()
            val imageTitle=safeImageName(title)
            val photo=try {
                note?.photoStampUri?.let { source -> decodePhotoForExport(Uri.parse(source),900) }
            } catch (_:Exception) { null }

            for(pageIndex in 0 until pageCount) {
                val bitmap=Bitmap.createBitmap(pageWidth,pageHeight,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(bitmap)
                val paper=papers[selectedPaper].color
                canvas.drawColor(if(lampOn) Color.BLACK else Color.rgb(35,36,38))
                val pageRect=RectF(26f,24f,(pageWidth-26).toFloat(),(pageHeight-24).toFloat())
                val pagePath=Path().apply {
                    moveTo(pageRect.left,pageRect.top)
                    lineTo(pageRect.right,pageRect.top)
                    lineTo(pageRect.right,pageRect.bottom-40f)
                    quadTo(pageRect.right,pageRect.bottom,pageRect.right-40f,pageRect.bottom)
                    lineTo(pageRect.left+40f,pageRect.bottom)
                    quadTo(pageRect.left,pageRect.bottom,pageRect.left,pageRect.bottom-40f)
                    close()
                }
                val pagePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color=paper
                    setShadowLayer(18f,0f,8f,Color.argb(100,0,0,0))
                }
                canvas.drawPath(pagePath,pagePaint)
                pagePaint.clearShadowLayer()
                canvas.save()
                canvas.clipPath(pagePath)
                pagePaint.shader=LinearGradient(0f,24f,0f,pageHeight.toFloat(),
                    lightenPaper(paper,.055f),paper,Shader.TileMode.CLAMP)
                canvas.drawRect(pageRect,pagePaint)
                pagePaint.shader=null

                for(i in 0 until 280) {
                    val x=34f+((i*73)%1012)
                    val y=34f+((i*191)%1372)
                    pagePaint.color=if(i%4==0) Color.argb(13,97,82,60) else Color.argb(7,97,82,60)
                    canvas.drawCircle(x,y,if(i%5==0) 1.4f else .65f,pagePaint)
                }

                if(embossedMark) {
                    pagePaint.color=Color.argb(90,Color.red(papers[selectedPaper].accent),
                        Color.green(papers[selectedPaper].accent),Color.blue(papers[selectedPaper].accent))
                    pagePaint.typeface=Typeface.create("serif",Typeface.ITALIC)
                    pagePaint.textSize=38f
                    canvas.drawText(paperMarkGlyphs[selectedPaperMark],pageWidth-margin-25f,topMargin-52f,pagePaint)
                }

                if(gardenEnabled) {
                    val foliage=when(gardenStyle) {
                        1 -> Color.rgb(143,116,153)
                        2 -> Color.rgb(120,148,99)
                        3 -> Color.rgb(164,133,98)
                        else -> Color.rgb(91,133,96)
                    }
                    pagePaint.color=Color.argb(165,Color.red(foliage),Color.green(foliage),Color.blue(foliage))
                    pagePaint.style=Paint.Style.STROKE
                    pagePaint.strokeWidth=2f
                    for(side in 0..1) {
                        val base=if(side==0) 43f else pageWidth-43f
                        val sign=if(side==0) 1f else -1f
                        val vine=Path().apply {
                            moveTo(base,topMargin+40f)
                            cubicTo(base+sign*20f,topMargin+230f,base-sign*13f,topMargin+440f,base+sign*7f,pageHeight-180f)
                        }
                        canvas.drawPath(vine,pagePaint)
                        pagePaint.style=Paint.Style.FILL
                        for(i in 0..13) {
                            val y=topMargin+65f+i*82f
                            val x=base+sign*(if(i%2==0) 14f else -3f)
                            canvas.save()
                            canvas.rotate(if(i%2==0) sign*32f else -sign*32f,x,y)
                            canvas.drawOval(RectF(x-5,y-15,x+5,y+15),pagePaint)
                            canvas.restore()
                            pagePaint.color=Color.argb(160,Color.red(foliage),Color.green(foliage),Color.blue(foliage))
                            if(i%4==2) {
                                for(petal in 0..4) {
                                    val angle=petal*Math.PI*2.0/5.0
                                    val px=x+Math.cos(angle).toFloat()*8f
                                    val py=y+Math.sin(angle).toFloat()*8f
                                    canvas.drawCircle(px,py,4f,pagePaint)
                                }
                                pagePaint.color=Color.rgb(214,177,92)
                                canvas.drawCircle(x,y,3f,pagePaint)
                                pagePaint.color=foliage
                            }
                        }
                        pagePaint.style=Paint.Style.STROKE
                    }
                    pagePaint.style=Paint.Style.FILL
                }

                if(pageIndex==0) {
                    pagePaint.color=Color.argb(125,Color.red(papers[selectedPaper].accent),
                        Color.green(papers[selectedPaper].accent),Color.blue(papers[selectedPaper].accent))
                    pagePaint.textSize=22f
                    pagePaint.typeface=Typeface.create("serif",Typeface.BOLD)
                    canvas.drawText(title.take(48),margin.toFloat(),if(storyFormat) 100f else 74f,pagePaint)
                    pagePaint.color=Color.argb(100,Color.red(papers[selectedPaper].ink),
                        Color.green(papers[selectedPaper].ink),Color.blue(papers[selectedPaper].ink))
                    pagePaint.textSize=15f
                    pagePaint.typeface=Typeface.create("sans-serif",Typeface.NORMAL)
                    canvas.drawText(SimpleDateFormat("MMMM d, yyyy",Locale.getDefault()).format(Date(now())),
                        margin.toFloat(),if(storyFormat) 129f else 101f,pagePaint)
                    if(photo!=null) {
                        val stampWidth=160f
                        val stampHeight=180f
                        val centerX=((note?.stampX ?: .72f)*pageWidth)
                            .coerceIn(margin+stampWidth/2,pageWidth-margin-stampWidth/2)
                        val centerY=((note?.stampY ?: .43f)*pageHeight)
                            .coerceIn(topMargin+stampHeight/2,pageHeight-margin-footer-stampHeight/2)
                        val stamp=RectF(
                            centerX-stampWidth/2,centerY-stampHeight/2,
                            centerX+stampWidth/2,centerY+stampHeight/2
                        )
                        pagePaint.color=Color.rgb(247,244,235)
                        pagePaint.setShadowLayer(8f,0f,3f,Color.argb(72,0,0,0))
                        canvas.drawRoundRect(stamp,9f,9f,pagePaint)
                        pagePaint.clearShadowLayer()
                        val inset=RectF(stamp.left+7,stamp.top+7,stamp.right-7,stamp.bottom-7)
                        val save=canvas.save()
                        val stampClip=Path().apply { addRoundRect(inset,4f,4f,Path.Direction.CW) }
                        canvas.clipPath(stampClip)
                        val scale=max(inset.width()/photo.width,inset.height()/photo.height)
                        val dw=photo.width*scale
                        val dh=photo.height*scale
                        canvas.drawBitmap(photo,null,RectF(
                            inset.centerX()-dw/2,inset.centerY()-dh/2,
                            inset.centerX()+dw/2,inset.centerY()+dh/2
                        ),pagePaint)
                        canvas.restoreToCount(save)
                    }
                }

                val centeredTop=if(centerOnPage && pageIndex==0 && layout.height<printableHeight)
                    topMargin+(printableHeight-layout.height)/2f
                else topMargin.toFloat()
                canvas.save()
                val contentClip=RectF(margin.toFloat(),topMargin.toFloat(),
                    (pageWidth-margin).toFloat(),(pageHeight-margin-footer).toFloat())
                canvas.clipRect(contentClip)
                canvas.translate(margin.toFloat(),centeredTop-pageIndex*printableHeight)
                layout.draw(canvas)
                canvas.restore()
                if(showMachine) {
                    if(centerOnPage) {
                        if(pageIndex==0) drawShareMachine(
                            canvas,pageWidth,
                            (topMargin+printableHeight*.58f),
                            pageWidth*.5f
                        )
                    } else if(pageIndex==caretPage) {
                        drawShareMachine(canvas,pageWidth,caretY,caretX)
                    }
                }

                pagePaint.shader=LinearGradient(margin.toFloat(),0f,(pageWidth-margin).toFloat(),0f,
                    Color.TRANSPARENT,Color.argb(35,Color.red(papers[selectedPaper].accent),
                        Color.green(papers[selectedPaper].accent),Color.blue(papers[selectedPaper].accent)),
                    Shader.TileMode.CLAMP)
                canvas.drawRect(margin.toFloat(),pageHeight-margin-footer.toFloat(),
                    (pageWidth-margin).toFloat(),pageHeight-margin-footer+1f,pagePaint)
                pagePaint.shader=null
                pagePaint.color=Color.argb(130,Color.red(papers[selectedPaper].ink),
                    Color.green(papers[selectedPaper].ink),Color.blue(papers[selectedPaper].ink))
                pagePaint.textSize=17f
                pagePaint.typeface=Typeface.create("sans-serif",Typeface.NORMAL)
                val pageLabel="${pageIndex+1} / $pageCount"
                canvas.drawText(pageLabel,pageWidth-margin-pagePaint.measureText(pageLabel),
                    pageHeight-54f,pagePaint)
                canvas.restore()

                val fileName=imageTitle+"-"+(if(storyFormat) "Story-" else "Page-")+
                    SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(Date())+
                    "-"+(pageIndex+1)+".png"
                if(saveToGallery) {
                    val galleryUri=if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) {
                        val values=ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME,fileName)
                            put(MediaStore.Images.Media.MIME_TYPE,"image/png")
                            put(MediaStore.Images.Media.RELATIVE_PATH,
                                Environment.DIRECTORY_PICTURES+"/Paper & Ink")
                            put(MediaStore.Images.Media.IS_PENDING,1)
                        }
                        val destination=contentResolver.insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values
                        ) ?: throw IllegalStateException("Could not create a Gallery image")
                        try {
                            val output=contentResolver.openOutputStream(destination)
                                ?: throw IllegalStateException("Could not open the Gallery image")
                            output.use {
                                if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) {
                                    throw IllegalStateException("PNG encoding failed")
                                }
                            }
                            val complete=ContentValues().apply {
                                put(MediaStore.Images.Media.IS_PENDING,0)
                            }
                            contentResolver.update(destination,complete,null,null)
                        } catch(error:Exception) {
                            contentResolver.delete(destination,null,null)
                            throw error
                        }
                        destination
                    } else {
                        @Suppress("DEPRECATION")
                        val legacy=MediaStore.Images.Media.insertImage(
                            contentResolver,bitmap,fileName,"Paper & Ink page"
                        ) ?: throw IllegalStateException("Gallery could not save the image")
                        Uri.parse(legacy)
                    }
                    savedUris.add(galleryUri)
                    savedCount++
                } else {
                    val file=File(directory,fileName)
                    FileOutputStream(file).use {
                        if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) {
                            throw IllegalStateException("PNG encoding failed")
                        }
                    }
                    uris.add(FileProvider.getUriForFile(this,"$packageName.fileprovider",file))
                }
                bitmap.recycle()
            }
            photo?.recycle()
            if(saveToGallery) {
                toast(if(savedCount==1) "Saved image to Pictures / Paper & Ink"
                    else "Saved $savedCount images to Pictures / Paper & Ink")
                return
            }
            if(uris.isEmpty()) throw IllegalStateException("No page images were created")

            val send=Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type="image/png"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris)
                clipData=ClipData.newUri(contentResolver,"Paper & Ink pages",uris.first()).apply {
                    for(index in 1 until uris.size) addItem(ClipData.Item(uris[index]))
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send,"Share $pageCount pages"))
            toast("Prepared $pageCount print-style pages.")
        } catch(e:Exception) {
            toast("Could not prepare page images: "+(e.message ?: "unknown error"))
        }
    }

    private fun lightenPaper(color:Int,amount:Float):Int = Color.rgb(
        (Color.red(color)+(255-Color.red(color))*amount).toInt().coerceIn(0,255),
        (Color.green(color)+(255-Color.green(color))*amount).toInt().coerceIn(0,255),
        (Color.blue(color)+(255-Color.blue(color))*amount).toInt().coerceIn(0,255)
    )



    private fun pickPhotoStamp() {
        if (activeNote()==null) {
            toast("Open a letter first")
            return
        }
        val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type="image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent,reqPhotoStamp)
    }

    private fun clearPhotoStamp() {
        activeNote()?.photoStampUri=null
        photoStampView?.let { stage.removeView(it) }
        photoStampView=null
        persistNotes()
        toast("Photo stamp removed")
    }

    private fun applyPhotoStamp(note:NoteRecord?) {
        photoStampView?.let { stage.removeView(it) }
        photoStampView=null
        val currentNote=note ?: return
        val source=currentNote.photoStampUri ?: return
        if (!::stage.isInitialized || stage.width<=0 || stage.height<=0) {
            stage.post { applyPhotoStamp(currentNote) }
            return
        }
        try {
            val uri=Uri.parse(source)
            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
            val longest=max(bounds.outWidth,bounds.outHeight).coerceAtLeast(1)
            val sample=generateSequence(1) { it*2 }.takeWhile { it*2<=longest/900 }.lastOrNull() ?: 1
            val options=BitmapFactory.Options().apply { inSampleSize=sample.coerceAtLeast(1) }
            val bitmap=contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it,null,options)
            } ?: return

            val stamp=ImageView(this).apply {
                setImageBitmap(bitmap)
                scaleType=ImageView.ScaleType.CENTER_CROP
                setPadding(dp(5),dp(5),dp(5),dp(5))
                background=android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius=dp(7).toFloat()
                    setColor(Color.rgb(247,244,235))
                    setStroke(dp(1),Color.rgb(219,211,194))
                }
                clipToOutline=true
                elevation=dp(7).toFloat()
                contentDescription="Photo stamp. Drag to move."
            }
            val stampWidth=dp(96)
            val stampHeight=dp(112)
            val params=FrameLayout.LayoutParams(stampWidth,stampHeight).apply {
                leftMargin=(currentNote.stampX*stage.width).toInt()-stampWidth/2
                topMargin=(currentNote.stampY*stage.height).toInt()-stampHeight/2
                leftMargin=leftMargin.coerceIn(dp(10),max(dp(10),stage.width-stampWidth-dp(10)))
                topMargin=topMargin.coerceIn(dp(90),max(dp(90),stage.height-stampHeight-dp(12)))
            }
            stage.addView(stamp,min(2,stage.childCount),params)

            var downX=0f
            var downY=0f
            var originX=0f
            var originY=0f
            stamp.setOnTouchListener { view,event ->
                when(event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        downX=event.rawX
                        downY=event.rawY
                        originX=view.x
                        originY=view.y
                        true
                    }
                    android.view.MotionEvent.ACTION_MOVE -> {
                        val newX=(originX+event.rawX-downX).coerceIn(0f,(stage.width-view.width).toFloat())
                        val newY=(originY+event.rawY-downY).coerceIn(dp(80).toFloat(),(stage.height-view.height).toFloat())
                        view.x=newX
                        view.y=newY
                        true
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        currentNote.stampX=((view.x+view.width/2f)/stage.width).coerceIn(.08f,.92f)
                        currentNote.stampY=((view.y+view.height/2f)/stage.height).coerceIn(.12f,.86f)
                        persistNotes()
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                        true
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> true
                    else -> true
                }
            }
            photoStampView=stamp
        } catch(e:Exception) {
            toast("Could not open that photo")
        }
    }

    private fun showFlowerBookmarkPicker() {
        val choices=arrayOf("No flower") + flowerBookmarkNames.mapIndexed { index,name ->
            flowerBookmarkGlyphs[index]+"  "+name
        }
        AlertDialog.Builder(this)
            .setTitle("Flower bookmark")
            .setSingleChoiceItems(choices,(activeNote()?.flowerBookmark ?: -1)+1) { dialog,which ->
                activeNote()?.flowerBookmark=which-1
                persistNotes()
                dialog.dismiss()
                toast(if(which==0) "Flower bookmark removed" else "Flower bookmark saved")
            }
            .setNegativeButton("Done",null)
            .show()
    }

    private fun showBackupMenu() {
        val recoveryFile=notesRecoveryFile()
        val dividerRecovery=dividersRecoveryFile()
        val items=mutableListOf(
            "Export full backup (JSON)",
            "Restore from backup (JSON)",
            "Export this letter as TXT",
            "Print-ready PDF"
        )
        val noteRecoveryIndex=if(recoveryFile.exists()) {
            items.add("Export preserved note recovery")
            items.lastIndex
        } else -1
        val dividerRecoveryIndex=if(dividerRecovery.exists()) {
            items.add("Export preserved divider recovery")
            items.lastIndex
        } else -1

        AlertDialog.Builder(this).setTitle("Backup & export").setItems(items.toTypedArray()) { _,i ->
            when(i) {
                0 -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type="application/json"
                    putExtra(Intent.EXTRA_TITLE,"paper-ink-backup.json")
                },reqBackupOut)
                1 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type="application/json"
                },reqBackupIn)
                2 -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type="text/plain"
                    putExtra(Intent.EXTRA_TITLE,"letter.txt")
                },reqTextOut)
                3 -> choosePdfSize()
                noteRecoveryIndex -> if(recoveryFile.exists()) {
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type="application/json"
                        putExtra(Intent.EXTRA_TITLE,"paper-ink-notes-recovery.json")
                    },reqRecoveryOut)
                }
                dividerRecoveryIndex -> if(dividerRecovery.exists()) {
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type="application/json"
                        putExtra(Intent.EXTRA_TITLE,"paper-ink-dividers-recovery.json")
                    },reqDividerRecoveryOut)
                }
            }
        }.setNegativeButton("Cancel",null).show()
    }

    override fun onRequestPermissionsResult(
        requestCode:Int,
        permissions:Array<out String>,
        grantResults:IntArray
    ) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==reqGalleryPermission) {
            if(grantResults.isNotEmpty() &&
                grantResults[0]==android.content.pm.PackageManager.PERMISSION_GRANTED) {
                savePageImageToGallery()
            } else {
                toast("Allow photo access to save the PNG to Gallery.")
            }
        }
    }

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=Activity.RESULT_OK) return
        val uri=data?.data ?: return
        try {
            when(requestCode) {
                reqPhotoStamp -> {
                    try {
                        contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_:Exception) { }
                    activeNote()?.let { note ->
                        note.photoStampUri=uri.toString()
                        note.stampX=.72f
                        note.stampY=.43f
                        persistNotes()
                        applyPhotoStamp(note)
                        toast("Photo stamp added. Drag it into place.")
                    }
                }
                reqBackupOut -> contentResolver.openOutputStream(uri)?.use { out ->
                    val backup=JSONObject().apply {
                        put("format","paper-ink-backup-v1"); put("exportedAt",now())
                        put("dividers",JSONArray(dividers))
                        val savedSettings=JSONObject()
                        prefs.all.forEach { (key,value) ->
                            if(key!="notes_json" && key!="dividers_json" &&
                                key!="notes_recovery_file" && key!="notes_recovery_available" &&
                                key!="dividers_recovery_file" && value!=null) savedSettings.put(key,value)
                        }
                        put("settings",savedSettings)
                        val a=JSONArray()
                        notes.forEach { n -> a.put(JSONObject().apply {
                            put("id",n.id); put("text",n.text); put("createdAt",n.createdAt)
                            put("updatedAt",n.updatedAt); put("divider",n.divider); put("deletedAt",n.deletedAt)
                            put("photoStampUri",n.photoStampUri ?: "")
                            put("stampX",n.stampX.toDouble()); put("stampY",n.stampY.toDouble())
                            put("flowerBookmark",n.flowerBookmark)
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
                        imported.add(NoteRecord(
                            n.optLong("id",now()+i),n.optString("text",""),
                            n.optLong("createdAt",now()),n.optLong("updatedAt",now()),
                            n.optString("divider","Inbox"),n.optLong("deletedAt",0L),
                            n.optString("photoStampUri","").takeIf { it.isNotBlank() },
                            n.optDouble("stampX",.72).toFloat().coerceIn(.08f,.92f),
                            n.optDouble("stampY",.43).toFloat().coerceIn(.12f,.86f),
                            n.optInt("flowerBookmark",-1).coerceIn(-1,flowerBookmarkNames.lastIndex)
                        ))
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
                            if(key=="notes_recovery_file" || key=="notes_recovery_available" ||
                                key=="dividers_recovery_file") continue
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
                reqRecoveryOut -> {
                    val recovery=notesRecoveryFile()
                    if(!recovery.exists()) {
                        toast("No recovery copy is available.")
                    } else {
                        contentResolver.openOutputStream(uri)?.use { output ->
                            recovery.inputStream().use { input -> input.copyTo(output) }
                        }
                        toast("Recovery data exported. Keep this file safe.")
                    }
                }
                reqDividerRecoveryOut -> {
                    val recovery=dividersRecoveryFile()
                    if(!recovery.exists()) {
                        toast("No divider recovery copy is available.")
                    } else {
                        contentResolver.openOutputStream(uri)?.use { output ->
                            recovery.inputStream().use { input -> input.copyTo(output) }
                        }
                        toast("Divider recovery data exported.")
                    }
                }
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
        val margin=if(marginSize<28) 38 else 52
        val header=82
        val footer=48
        val printableHeight=pageHeight-margin*2-header-footer
        val content=editor.text.toString()
        if(content.isBlank()) {
            toast("Write something first")
            return
        }

        val richContent:CharSequence=if(lampOn) content else editor.text
        val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color=darken(overrideInk ?: inkColors[selectedInk],inkDarkness)
            textSize=(fontSize*.78f).coerceAtLeast(10f)
            typeface=Typeface.create("monospace",Typeface.NORMAL)
        }
        val layout=StaticLayout.Builder.obtain(
            richContent,0,richContent.length,paint,pageWidth-margin*2
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
            .setIncludePad(true)
            .setLineSpacing(3f,1.04f)
            .build()
        val pageCount=max(1,(layout.height+printableHeight-1)/printableHeight)
        val note=activeNote()
        val photo=try {
            note?.photoStampUri?.let { decodePhotoForExport(Uri.parse(it),850) }
        } catch (_:Exception) { null }
        val pdf=PdfDocument()
        try {
            for(pageNumber in 0 until pageCount) {
                val page=pdf.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth,pageHeight,pageNumber+1).create()
                )
                val canvas=page.canvas
                val paper=papers[selectedPaper].color
                val pagePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader=LinearGradient(
                        0f,0f,0f,pageHeight.toFloat(),
                        lightenPaper(paper,.055f),paper,Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f,0f,pageWidth.toFloat(),pageHeight.toFloat(),pagePaint)
                pagePaint.shader=null

                // Light, repeatable paper grain, without adding large image assets.
                for(i in 0 until 110) {
                    val x=16f+((i*73)%max(1,pageWidth-32))
                    val y=12f+((i*191)%max(1,pageHeight-24))
                    pagePaint.color=if(i%4==0) Color.argb(13,97,82,60) else Color.argb(6,97,82,60)
                    canvas.drawCircle(x,y,if(i%5==0) 1.1f else .55f,pagePaint)
                }

                if(gardenEnabled) {
                    drawPdfGarden(canvas,pageWidth,pageHeight,margin,header,footer)
                }

                val rulePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color=Color.argb(62,Color.red(papers[selectedPaper].accent),
                        Color.green(papers[selectedPaper].accent),Color.blue(papers[selectedPaper].accent))
                    strokeWidth=.7f
                }
                if(ruledPaper) {
                    var y=(margin+header+26).toFloat()
                    val endY=(pageHeight-margin-footer).toFloat()
                    while(y<endY) {
                        canvas.drawLine(margin.toFloat(),y,(pageWidth-margin).toFloat(),y,rulePaint)
                        y+=24f
                    }
                }

                val titlePaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color=Color.argb(210,Color.red(papers[selectedPaper].ink),
                        Color.green(papers[selectedPaper].ink),Color.blue(papers[selectedPaper].ink))
                    textSize=12f
                    typeface=Typeface.create("serif",Typeface.BOLD)
                }
                if(pageNumber==0) {
                    val title=note?.let { noteTitle(it) } ?: "Untitled letter"
                    canvas.drawText(title.take(28),margin.toFloat(),(margin+19).toFloat(),titlePaint)

                    val datePaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color=Color.argb(125,Color.red(papers[selectedPaper].ink),
                            Color.green(papers[selectedPaper].ink),Color.blue(papers[selectedPaper].ink))
                        textSize=8.5f
                        typeface=Typeface.create("sans-serif",Typeface.NORMAL)
                    }
                    canvas.drawText(
                        SimpleDateFormat("MMMM d, yyyy",Locale.getDefault()).format(Date(now())),
                        margin.toFloat(),(margin+37).toFloat(),datePaint
                    )

                    if(embossedMark) {
                        val markPaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color=Color.argb(100,Color.red(papers[selectedPaper].accent),
                                Color.green(papers[selectedPaper].accent),Color.blue(papers[selectedPaper].accent))
                            textSize=25f
                            typeface=Typeface.create("serif",Typeface.ITALIC)
                        }
                        canvas.drawText(paperMarkGlyphs[selectedPaperMark],
                            pageWidth-margin-markPaint.textSize,margin+24f,markPaint)
                    }

                    if(photo!=null) {
                        val stampWidth=if(pdfSizeIndex==2) 68f else 82f
                        val stampHeight=stampWidth*1.12f
                        val centerX=((note?.stampX ?: .72f)*pageWidth)
                            .coerceIn(margin+stampWidth/2,pageWidth-margin-stampWidth/2)
                        val centerY=((note?.stampY ?: .43f)*pageHeight)
                            .coerceIn(margin+header+stampHeight/2,
                                pageHeight-margin-footer-stampHeight/2)
                        val stamp=RectF(
                            centerX-stampWidth/2,centerY-stampHeight/2,
                            centerX+stampWidth/2,centerY+stampHeight/2
                        )
                        pagePaint.color=Color.rgb(247,244,235)
                        pagePaint.setShadowLayer(3f,0f,1.5f,Color.argb(70,0,0,0))
                        canvas.drawRoundRect(stamp,5f,5f,pagePaint)
                        pagePaint.clearShadowLayer()
                        val inset=RectF(stamp.left+4,stamp.top+4,stamp.right-4,stamp.bottom-4)
                        val saved=canvas.save()
                        val clip=Path().apply { addRoundRect(inset,3f,3f,Path.Direction.CW) }
                        canvas.clipPath(clip)
                        val scale=max(inset.width()/photo.width,inset.height()/photo.height)
                        val dw=photo.width*scale
                        val dh=photo.height*scale
                        canvas.drawBitmap(photo,null,RectF(
                            inset.centerX()-dw/2,inset.centerY()-dh/2,
                            inset.centerX()+dw/2,inset.centerY()+dh/2
                        ),pagePaint)
                        canvas.restoreToCount(saved)
                    }
                }

                // Keep the actual Spannable so the ribbon's per-letter colour is retained.
                canvas.save()
                canvas.clipRect(
                    margin.toFloat(),(margin+header).toFloat(),
                    (pageWidth-margin).toFloat(),(pageHeight-margin-footer).toFloat()
                )
                canvas.translate(
                    margin.toFloat(),
                    (margin+header-pageNumber*printableHeight).toFloat()
                )
                layout.draw(canvas)
                canvas.restore()

                canvas.drawLine(margin.toFloat(),(pageHeight-margin-footer).toFloat(),
                    (pageWidth-margin).toFloat(),(pageHeight-margin-footer).toFloat(),rulePaint)
                val footerPaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color=Color.argb(145,Color.red(papers[selectedPaper].ink),
                        Color.green(papers[selectedPaper].ink),Color.blue(papers[selectedPaper].ink))
                    textSize=9f
                    typeface=Typeface.create("sans-serif",Typeface.NORMAL)
                }
                val pageLabel="${pageNumber+1} / ${pageCount}"
                canvas.drawText(pageLabel,pageWidth-margin-footerPaint.measureText(pageLabel),
                    (pageHeight-margin/2f),footerPaint)
                pdf.finishPage(page)
            }
            contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) }
            toast("PDF exported · $pageCount pages")
        } finally {
            photo?.recycle()
            pdf.close()
        }
    }

    private fun drawPdfGarden(
        canvas:Canvas,
        pageWidth:Int,
        pageHeight:Int,
        margin:Int,
        header:Int,
        footer:Int
    ) {
        val foliage=when(gardenStyle) {
            1 -> Color.rgb(143,116,153)
            2 -> Color.rgb(120,148,99)
            3 -> Color.rgb(164,133,98)
            else -> Color.rgb(91,133,96)
        }
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=Color.argb(145,Color.red(foliage),Color.green(foliage),Color.blue(foliage))
            style=Paint.Style.STROKE
            strokeWidth=1.35f
        }
        for(side in 0..1) {
            val base=if(side==0) 13f else pageWidth-13f
            val sign=if(side==0) 1f else -1f
            val startY=(margin+header+16).toFloat()
            val endY=(pageHeight-margin-footer-8).toFloat()
            val vine=Path().apply {
                moveTo(base,startY)
                cubicTo(
                    base+sign*12f,startY+(endY-startY)*.3f,
                    base-sign*7f,startY+(endY-startY)*.65f,
                    base+sign*4f,endY
                )
            }
            canvas.drawPath(vine,paint)
            paint.style=Paint.Style.FILL
            for(i in 0..9) {
                val y=startY+24f+i*((endY-startY-48f)/9f)
                val x=base+sign*(if(i%2==0) 7f else -2f)
                canvas.save()
                canvas.rotate(if(i%2==0) sign*32f else -sign*32f,x,y)
                canvas.drawOval(RectF(x-2.6f,y-7.5f,x+2.6f,y+7.5f),paint)
                canvas.restore()
                if(i%3==1) {
                    val flower=when(gardenStyle) {
                        1 -> Color.rgb(172,145,187)
                        2 -> Color.rgb(247,242,221)
                        3 -> Color.rgb(206,154,119)
                        else -> Color.rgb(198,181,145)
                    }
                    paint.color=flower
                    for(petal in 0..4) {
                        val angle=petal*Math.PI*2.0/5.0
                        canvas.drawCircle(
                            x+Math.cos(angle).toFloat()*4.5f,
                            y+Math.sin(angle).toFloat()*4.5f,
                            2.1f,paint
                        )
                    }
                    paint.color=Color.rgb(214,177,92)
                    canvas.drawCircle(x,y,1.6f,paint)
                    paint.color=Color.argb(145,Color.red(foliage),Color.green(foliage),Color.blue(foliage))
                }
            }
            paint.style=Paint.Style.STROKE
        }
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
        persistNotes(); persistSettings()
        widgetUpdateTask?.let { widgetUpdateHandler.removeCallbacks(it) }
        widgetUpdateTask=null
        runCatching { DeskWidgetProvider.updateAll(this) }
        super.onPause()
    }
    override fun onDestroy() {
        pendingSave?.let { saveHandler.removeCallbacks(it) }
        pendingSave = null
        widgetUpdateTask?.let { widgetUpdateHandler.removeCallbacks(it) }
        widgetUpdateTask=null
        try { soundEngine?.release() } catch (_:Exception) { }
        soundEngine=null
        super.onDestroy()
    }
}

private class IconToolButton(
    context:Context,
    private val iconName:String,
    description:String,
    private val action:()->Unit
):View(context) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    init {
        isClickable=true
        isFocusable=true
        contentDescription=description
        setOnClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
    }
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val cx=width/2f
        val cy=height/2f
        val u=resources.displayMetrics.density
        val a=dp(8).toFloat()
        paint.color=Color.rgb(119,116,108)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=1.7f*u
        paint.strokeCap=Paint.Cap.ROUND
        paint.strokeJoin=Paint.Join.ROUND
        when(iconName) {
            "back" -> {
                val p=Path().apply {
                    moveTo(cx+a*.9f,cy-a); lineTo(cx-a*.25f,cy); lineTo(cx+a*.9f,cy+a)
                    moveTo(cx-a*.15f,cy); lineTo(cx+a*1.25f,cy)
                }
                canvas.drawPath(p,paint)
            }
            "keyboard" -> {
                val p=Path().apply { moveTo(cx-a,cy-a*.35f); lineTo(cx,cy+a*.55f); lineTo(cx+a,cy-a*.35f) }
                canvas.drawPath(p,paint)
            }
            "box" -> {
                canvas.drawRoundRect(RectF(cx-a,cy-a*.45f,cx+a,cy+a*.8f),2f*u,2f*u,paint)
                canvas.drawLine(cx-a*.52f,cy-a*.45f,cx-a*.52f,cy-a*.85f,paint)
                canvas.drawLine(cx+a*.52f,cy-a*.45f,cx+a*.52f,cy-a*.85f,paint)
                canvas.drawLine(cx-a*.52f,cy-a*.85f,cx+a*.52f,cy-a*.85f,paint)
                canvas.drawLine(cx-a,cy-a*.05f,cx+a,cy-a*.05f,paint)
            }
            "heart" -> {
                val p=Path().apply {
                    moveTo(cx,cy+a*.95f)
                    cubicTo(cx-a*1.7f,cy-a*.05f,cx-a*.85f,cy-a*1.35f,cx,cy-a*.55f)
                    cubicTo(cx+a*.85f,cy-a*1.35f,cx+a*1.7f,cy-a*.05f,cx,cy+a*.95f)
                }
                canvas.drawPath(p,paint)
            }
            "legacyPage" -> {
                val r=RectF(cx-a*.78f,cy-a,cx+a*.65f,cy+a)
                canvas.drawRoundRect(r,2f*u,2f*u,paint)
                val p=Path().apply {
                    moveTo(cx+a*.12f,cy-a); lineTo(cx+a*.65f,cy-a*.47f)
                    lineTo(cx+a*.12f,cy-a*.47f); close()
                }
                canvas.drawPath(p,paint)
                canvas.drawLine(cx-a*.42f,cy-a*.05f,cx+a*.32f,cy-a*.05f,paint)
                canvas.drawLine(cx-a*.42f,cy+a*.3f,cx+a*.32f,cy+a*.3f,paint)
            }
            "search" -> {
                canvas.drawCircle(cx-a*.22f,cy-a*.18f,a*.58f,paint)
                canvas.drawLine(cx+a*.2f,cy+a*.27f,cx+a*.92f,cy+a*.98f,paint)
            }
            "photo" -> {
                canvas.drawRoundRect(RectF(cx-a*1.05f,cy-a*.68f,cx+a*1.05f,cy+a*.72f),3f*u,3f*u,paint)
                canvas.drawRoundRect(RectF(cx-a*.38f,cy-a*.95f,cx+a*.18f,cy-a*.66f),2f*u,2f*u,paint)
                canvas.drawCircle(cx,cy,a*.38f,paint)
                canvas.drawCircle(cx,cy,a*.16f,paint)
                canvas.drawCircle(cx+a*.72f,cy-a*.36f,1.2f*u,paint)
            }
            "file" -> {
                canvas.drawRoundRect(RectF(cx-a*.88f,cy-a*.73f,cx+a*.88f,cy+a*.83f),3f*u,3f*u,paint)
                canvas.drawLine(cx-a*.58f,cy-a*.23f,cx+a*.58f,cy-a*.23f,paint)
                canvas.drawLine(cx-a*.58f,cy+a*.12f,cx+a*.58f,cy+a*.12f,paint)
                canvas.drawLine(cx-a*.58f,cy+a*.47f,cx+a*.18f,cy+a*.47f,paint)
            }
            "save" -> {
                canvas.drawRoundRect(RectF(cx-a*.9f,cy-a*.88f,cx+a*.9f,cy+a*.88f),3f*u,3f*u,paint)
                canvas.drawRect(RectF(cx-a*.48f,cy-a*.88f,cx+a*.45f,cy-a*.12f),paint)
                canvas.drawRoundRect(RectF(cx-a*.52f,cy+a*.12f,cx+a*.52f,cy+a*.83f),2f*u,2f*u,paint)
                canvas.drawLine(cx,cy-a*.12f,cx,cy+a*.48f,paint)
                canvas.drawLine(cx-a*.25f,cy+a*.25f,cx,cy+a*.5f,paint)
                canvas.drawLine(cx+a*.25f,cy+a*.25f,cx,cy+a*.5f,paint)
            }
            "emoji" -> {
                canvas.drawCircle(cx,cy,a*.95f,paint)
                paint.style=Paint.Style.FILL
                canvas.drawCircle(cx-a*.32f,cy-a*.2f,1.35f*u,paint)
                canvas.drawCircle(cx+a*.32f,cy-a*.2f,1.35f*u,paint)
                paint.style=Paint.Style.STROKE
                val smile=Path().apply {
                    moveTo(cx-a*.42f,cy+a*.18f); quadTo(cx,cy+a*.72f,cx+a*.42f,cy+a*.18f)
                }
                canvas.drawPath(smile,paint)
            }
            "lamp" -> {
                val shade=Path().apply {
                    moveTo(cx-a*.78f,cy-a*.5f); lineTo(cx+a*.78f,cy-a*.5f)
                    lineTo(cx+a*.42f,cy+a*.02f); lineTo(cx-a*.42f,cy+a*.02f); close()
                }
                canvas.drawPath(shade,paint)
                canvas.drawLine(cx,cy+a*.02f,cx,cy+a*.72f,paint)
                canvas.drawLine(cx-a*.48f,cy+a*.72f,cx+a*.48f,cy+a*.72f,paint)
                canvas.drawLine(cx-a*.5f,cy-a*.78f,cx-a*.9f,cy-a*1.2f,paint)
                canvas.drawLine(cx+a*.5f,cy-a*.78f,cx+a*.9f,cy-a*1.2f,paint)
            }
            "paper", "page" -> {
                val r=RectF(cx-a*.78f,cy-a,cx+a*.65f,cy+a)
                canvas.drawRoundRect(r,2f*u,2f*u,paint)
                val p=Path().apply {
                    moveTo(cx+a*.12f,cy-a)
                    lineTo(cx+a*.65f,cy-a*.47f)
                    lineTo(cx+a*.12f,cy-a*.47f)
                    close()
                }
                canvas.drawPath(p,paint)
                canvas.drawLine(cx-a*.42f,cy-a*.05f,cx+a*.32f,cy-a*.05f,paint)
                canvas.drawLine(cx-a*.42f,cy+a*.3f,cx+a*.32f,cy+a*.3f,paint)
            }
            "ribbon" -> {
                val p=Path().apply {
                    moveTo(cx,cy-a*1.08f)
                    lineTo(cx+a*.84f,cy-a*.3f)
                    lineTo(cx+a*.52f,cy+a*.58f)
                    lineTo(cx,cy+a*1.06f)
                    lineTo(cx-a*.52f,cy+a*.58f)
                    lineTo(cx-a*.84f,cy-a*.3f)
                    close()
                }
                canvas.drawPath(p,paint)
                canvas.drawLine(cx-a*.48f,cy-a*.27f,cx+a*.48f,cy-a*.27f,paint)
            }
            "flower" -> {
                for(i in 0..5) {
                    val angle=(i*Math.PI/3.0)
                    val px=cx+(kotlin.math.cos(angle)*a*.62).toFloat()
                    val py=cy+(kotlin.math.sin(angle)*a*.62).toFloat()
                    canvas.drawCircle(px,py,a*.34f,paint)
                }
                canvas.drawCircle(cx,cy,a*.24f,paint)
            }
            "sound" -> {
                val p=Path().apply {
                    moveTo(cx-a*.95f,cy-a*.34f)
                    lineTo(cx-a*.38f,cy-a*.34f)
                    lineTo(cx+a*.3f,cy-a*.88f)
                    lineTo(cx+a*.3f,cy+a*.88f)
                    lineTo(cx-a*.38f,cy+a*.34f)
                    lineTo(cx-a*.95f,cy+a*.34f)
                    close()
                }
                canvas.drawPath(p,paint)
                canvas.drawArc(RectF(cx-a*.2f,cy-a*.8f,cx+a*1.35f,cy+a*.8f),-58f,116f,false,paint)
                canvas.drawArc(RectF(cx-a*.05f,cy-a*1.12f,cx+a*1.82f,cy+a*1.12f),-58f,116f,false,paint)
            }
            "moon" -> {
                paint.style=Paint.Style.FILL
                canvas.drawCircle(cx,cy,a*.98f,paint)
                paint.color=Color.rgb(247,245,238)
                canvas.drawCircle(cx+a*.43f,cy-a*.29f,a*.8f,paint)
                paint.color=Color.rgb(119,116,108)
                paint.style=Paint.Style.STROKE
            }
            "more" -> {
                paint.style=Paint.Style.FILL
                canvas.drawCircle(cx-a*.62f,cy,1.8f*u,paint)
                canvas.drawCircle(cx,cy,1.8f*u,paint)
                canvas.drawCircle(cx+a*.62f,cy,1.8f*u,paint)
                paint.style=Paint.Style.STROKE
            }
            "share" -> {
                val p=Path().apply {
                    moveTo(cx,cy+a*.62f); lineTo(cx,cy-a*.9f)
                    moveTo(cx-a*.52f,cy-a*.35f); lineTo(cx,cy-a*.9f); lineTo(cx+a*.52f,cy-a*.35f)
                    moveTo(cx-a*.9f,cy+a*.15f); lineTo(cx-a*.9f,cy+a*.92f)
                    lineTo(cx+a*.9f,cy+a*.92f); lineTo(cx+a*.9f,cy+a*.15f)
                }
                canvas.drawPath(p,paint)
            }
            else -> {
                val p=Path().apply {
                    moveTo(cx,cy-a*1.15f); lineTo(cx+a*.25f,cy-a*.25f)
                    lineTo(cx+a*1.12f,cy); lineTo(cx+a*.25f,cy+a*.25f)
                    lineTo(cx,cy+a*1.15f); lineTo(cx-a*.25f,cy+a*.25f)
                    lineTo(cx-a*1.12f,cy); lineTo(cx-a*.25f,cy-a*.25f); close()
                }
                canvas.drawPath(p,paint)
                paint.style=Paint.Style.FILL
                canvas.drawCircle(cx,cy,1.3f*u,paint)
            }
        }
        paint.style=Paint.Style.FILL
    }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}

private class CaretEditText(
    context: Context,
    onCaretChanged: () -> Unit
): EditText(context) {
    // EditText can dispatch onSelectionChanged from its superclass constructor.
    // Keep the callback nullable until this subclass has finished initializing.
    private var caretChangeListener: (() -> Unit)? = null

    init {
        caretChangeListener = onCaretChanged
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        caretChangeListener?.invoke()
    }
}

private class PaperView(context:Context):View(context) {
    var paperColor=Color.rgb(247,244,236)
    var deskColor=Color.rgb(32,33,34)
    var inkColor=Color.rgb(57,53,44)
    var writingCurl=0f
        private set
    private var writingAnimator:android.animation.ValueAnimator?=null

    fun setWritingActive(active:Boolean) {
        val target=if(active) 1f else 0f
        if(kotlin.math.abs(writingCurl-target)<.015f) return
        writingAnimator?.cancel()
        writingAnimator=android.animation.ValueAnimator.ofFloat(writingCurl,target).apply {
            duration=380L
            interpolator=android.view.animation.DecelerateInterpolator()
            addUpdateListener { animator ->
                writingCurl=animator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
    fun pulseWriting() {
        writingAnimator?.cancel()
        writingAnimator=android.animation.ValueAnimator.ofFloat(writingCurl,1f,.72f,0f).apply {
            duration=360L
            interpolator=android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                writingCurl=animator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
    var accentColor=Color.rgb(128,143,123)
    var curved=true
    var cornerRadiusDp=52
    var ruled=false
    var embossed=false
    var paperMarkGlyph="✳"
    var lampOn=false
    var lampTint=0
    var lampWarmth=72
    var lampIntensity=62
    var lampBeamWidth=78
    var gardenEnabled=false
    var gardenStyle=0
    var spotlightX=.5f
    var spotlightY=0f
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var paperTexture:Bitmap?=null
    private var paperTextureShader:BitmapShader?=null
    init { setLayerType(View.LAYER_TYPE_SOFTWARE,null) }

    private fun ensurePaperTexture() {
        if(paperTextureShader!=null) return
        val size=256
        val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        val textureCanvas=Canvas(bitmap)
        val texturePaint=Paint(Paint.ANTI_ALIAS_FLAG)
        for(i in 0 until 120) {
            val x=((i*73+19)%997)/997f*size
            val y=((i*191+47)%991)/991f*size
            texturePaint.color=if(i%5==0) Color.argb(8,112,103,88) else Color.argb(4,112,103,88)
            textureCanvas.drawCircle(x,y,if(i%7==0) .9f else .45f,texturePaint)
        }
        paperTexture=bitmap
        paperTextureShader=BitmapShader(bitmap,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
    }

    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat()
        val h=height.toFloat()
        canvas.drawColor(deskColor)

        val left=dp(3).toFloat()
        val right=w-dp(3).toFloat()
        val top=dp(3).toFloat()
        val bottom=h-dp(3).toFloat()
        // Straight upper edge; only the side walls flex gently around the moving carriage.
        // The reference page has a crisp, uninterrupted upper edge. Only the lower
        // corners retain a subtle radius so the sheet still reads as tactile paper.
        val topRadius=0f
        val bottomRadius=dp(if(curved) cornerRadiusDp.coerceIn(12,22) else 6).toFloat()
        val carriageY=(if(spotlightY>0f) spotlightY else top+h*.52f)
            .coerceIn(top+dp(82),bottom-dp(82))
        val sideBend=dp(14).toFloat()*writingCurl

        val page=Path().apply {
            moveTo(left+topRadius,top)
            lineTo(right-topRadius,top)
            quadTo(right,top,right,top+topRadius)
            lineTo(right,carriageY-dp(46))
            cubicTo(right-sideBend,carriageY-dp(18),right-sideBend,carriageY+dp(18),right,carriageY+dp(46))
            lineTo(right,bottom-bottomRadius)
            quadTo(right,bottom,right-bottomRadius,bottom)
            lineTo(left+bottomRadius,bottom)
            quadTo(left,bottom,left,bottom-bottomRadius)
            lineTo(left,carriageY+dp(46))
            cubicTo(left+sideBend,carriageY+dp(18),left+sideBend,carriageY-dp(18),left,carriageY-dp(46))
            lineTo(left,top+topRadius)
            quadTo(left,top,left+topRadius,top)
            close()
        }

        // A natural soft shadow with a narrow paper edge, not a dark frame.
        paint.shader=null
        paint.color=paperColor
        paint.setShadowLayer(dp(13).toFloat(),0f,dp(5).toFloat(),Color.argb(104,0,0,0))
        canvas.drawPath(page,paint)
        paint.clearShadowLayer()

        canvas.save()
        canvas.clipPath(page)

        val lowerTone=Color.rgb(
            (Color.red(paperColor)*.985f).toInt(),
            (Color.green(paperColor)*.985f).toInt(),
            (Color.blue(paperColor)*.985f).toInt()
        )
        paint.shader=LinearGradient(left,top,left,bottom,
            intArrayOf(lighten(paperColor,.035f),paperColor,lowerTone),
            floatArrayOf(0f,.68f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(left,top,right,bottom,paint)
        paint.shader=null

        // Fine paper grain, subtle enough to keep the sheet clean on a phone display.
        ensurePaperTexture()
        paint.shader=paperTextureShader
        paint.color=Color.WHITE
        canvas.drawRect(left,top,right,bottom,paint)
        paint.shader=null

        paint.shader=RadialGradient(w*.50f,h*.46f,max(w,bottom-top)*.92f,
            intArrayOf(Color.argb(12,255,255,255),Color.TRANSPARENT,Color.argb(15,76,65,49)),
            floatArrayOf(0f,.72f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(left,top,right,bottom,paint)
        paint.shader=null

        // A restrained side falloff emphasizes the paper volume without curling its top corners.
        paint.shader=LinearGradient(left,0f,left+dp(13),0f,
            Color.argb(18,72,65,53),Color.TRANSPARENT,Shader.TileMode.CLAMP)
        canvas.drawRect(left,top,left+dp(13),bottom,paint)
        paint.shader=LinearGradient(right,0f,right-dp(13),0f,
            Color.argb(18,72,65,53),Color.TRANSPARENT,Shader.TileMode.CLAMP)
        canvas.drawRect(right-dp(13),top,right,bottom,paint)
        paint.shader=null

        if(writingCurl>.015f) {
            // The paper bows across the writing area, following the carriage rather than a corner.
            val foldY=(carriageY-dp(9)).coerceIn(top+dp(72),bottom-dp(72))
            val arch=Path().apply {
                moveTo(left+dp(7),foldY)
                cubicTo(w*.27f,foldY-dp(13)*writingCurl,
                    w*.73f,foldY-dp(13)*writingCurl,right-dp(7),foldY)
            }
            paint.shader=LinearGradient(0f,foldY-dp(20),0f,foldY+dp(18),
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((25*writingCurl).toInt(),86,75,59),
                    Color.argb((23*writingCurl).toInt(),255,255,255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f,.40f,.60f,1f),Shader.TileMode.CLAMP)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=dp(23).toFloat()*writingCurl
            canvas.drawPath(arch,paint)
            paint.shader=null
            paint.color=Color.argb((36*writingCurl).toInt(),86,75,59)
            paint.strokeWidth=dp(1).toFloat()
            canvas.drawPath(arch,paint)
            val highlight=Path().apply {
                moveTo(left+dp(10),foldY+dp(3))
                cubicTo(w*.28f,foldY-dp(6)*writingCurl,
                    w*.72f,foldY-dp(6)*writingCurl,right-dp(10),foldY+dp(3))
            }
            paint.color=Color.argb((56*writingCurl).toInt(),255,255,255)
            canvas.drawPath(highlight,paint)
            paint.style=Paint.Style.FILL
        }

        if(gardenEnabled) {
            val vineColor=when(gardenStyle) {
                1 -> Color.rgb(105,91,116)
                2 -> Color.rgb(111,132,89)
                3 -> Color.rgb(125,103,72)
                else -> Color.rgb(84,112,83)
            }
            for(side in 0..1) {
                val baseX=if(side==0) left+dp(13) else right-dp(13)
                val sign=if(side==0) 1f else -1f
                val vine=Path().apply {
                    moveTo(baseX,top+dp(110))
                    cubicTo(
                        baseX+sign*dp(13),top+dp(180),
                        baseX-sign*dp(9),top+dp(260),
                        baseX+sign*dp(5),top+dp(340)
                    )
                    cubicTo(
                        baseX+sign*dp(15),top+dp(420),
                        baseX-sign*dp(7),top+dp(510),
                        baseX+sign*dp(4),bottom-dp(110)
                    )
                }
                paint.color=Color.argb(118,Color.red(vineColor),Color.green(vineColor),Color.blue(vineColor))
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=1.7f*resources.displayMetrics.density
                canvas.drawPath(vine,paint)
                paint.style=Paint.Style.FILL

                for(i in 0..7) {
                    val y=top+dp(142+i*53)
                    val x=baseX+sign*dp(if(i%2==0) 8 else -2)
                    val leafColor=when(gardenStyle) {
                        1 -> Color.rgb(113,126,105)
                        2 -> Color.rgb(106,137,91)
                        3 -> if(i%2==0) Color.rgb(121,139,97) else Color.rgb(145,118,81)
                        else -> Color.rgb(104,137,97)
                    }
                    paint.color=Color.argb(194,Color.red(leafColor),Color.green(leafColor),Color.blue(leafColor))
                    canvas.save()
                    canvas.rotate(if(i%2==0) sign*34f else -sign*34f,x,y)
                    canvas.drawOval(RectF(x-dp(3),y-dp(10),x+dp(3),y+dp(10)),paint)
                    canvas.restore()

                    if(i%3==1) {
                        val petal=when(gardenStyle) {
                            1 -> Color.rgb(153,125,171)
                            2 -> Color.rgb(249,245,225)
                            3 -> if(i%2==0) Color.rgb(207,154,111) else Color.rgb(160,137,177)
                            else -> Color.rgb(190,177,139)
                        }
                        for(p in 0..4) {
                            val angle=p*Math.PI*2.0/5.0
                            val fx=x+(kotlin.math.cos(angle)*dp(5)).toFloat()
                            val fy=y+(kotlin.math.sin(angle)*dp(5)).toFloat()
                            paint.color=petal
                            canvas.drawCircle(fx,fy,2.8f*resources.displayMetrics.density,paint)
                        }
                        paint.color=Color.rgb(214,177,92)
                        canvas.drawCircle(x,y,2.1f*resources.displayMetrics.density,paint)
                    }
                }
            }
        }

        if(ruled) {
            paint.color=Color.argb(30,Color.red(accentColor),Color.green(accentColor),Color.blue(accentColor))
            paint.strokeWidth=dp(1).toFloat()
            var y=top+dp(94).toFloat()
            while(y<bottom-dp(105)) {
                canvas.drawLine(left+dp(25),y,right-dp(25),y,paint)
                y+=dp(30)
            }
        }
        if(embossed) {
            paint.color=Color.argb(55,Color.red(accentColor),Color.green(accentColor),Color.blue(accentColor))
            paint.textSize=dp(17).toFloat()
            paint.typeface=Typeface.create("serif",Typeface.ITALIC)
            canvas.drawText(paperMarkGlyph,right-dp(42).toFloat(),top+dp(44).toFloat(),paint)
        }

        if(lampOn) {
            // Soft warm light spills across the sheet with no hard triangular edge.
            paint.color=Color.argb(64,11,11,10)
            canvas.drawRect(left,top,right,bottom,paint)

            val x=left+(right-left)*spotlightX.coerceIn(.08f,.92f)
            val sourceY=if(spotlightY>0f) spotlightY.coerceIn(top+dp(75),bottom-dp(65))
                else top+(bottom-top)*.48f
            val warmth=(lampWarmth/100f).coerceIn(0f,1f)
            val tint=when(lampTint) {
                1 -> intArrayOf(255,192,205)
                2 -> intArrayOf(211,231,194)
                else -> intArrayOf(255,225,184)
            }
            val red=(tint[0]+(255-tint[0])*warmth*.08f).toInt().coerceIn(0,255)
            val green=(tint[1]+(246-tint[1])*warmth*.12f).toInt().coerceIn(0,255)
            val blue=(tint[2]+(226-tint[2])*warmth*.12f).toInt().coerceIn(0,255)
            val strength=(112+lampIntensity*.68f).toInt().coerceIn(92,180)
            val radius=max(w*.88f,(bottom-top)*.70f)
            paint.shader=RadialGradient(
                x,sourceY-dp(28),radius,
                intArrayOf(
                    Color.argb((strength+25).coerceAtMost(205),red,green,blue),
                    Color.argb((strength*.78f).toInt(),255,238,211),
                    Color.argb((strength*.32f).toInt(),255,225,190),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f,.40f,.76f,1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(left,top,right,bottom,paint)
            paint.shader=null

            paint.shader=RadialGradient(x,sourceY-dp(22),dp(205).toFloat(),
                intArrayOf(Color.argb(66,255,236,199),Color.argb(24,255,220,173),Color.TRANSPARENT),
                floatArrayOf(0f,.50f,1f),Shader.TileMode.CLAMP)
            canvas.drawCircle(x,sourceY-dp(22),dp(205).toFloat(),paint)
            paint.shader=null
        }

        // A delicate inner edge keeps the paper readable against the desk.
        paint.color=Color.argb(42,110,102,84)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=dp(1).toFloat()
        canvas.drawPath(page,paint)
        paint.style=Paint.Style.FILL
        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        writingAnimator?.cancel()
        writingAnimator=null
        paperTexture?.recycle()
        paperTexture=null
        paperTextureShader=null
        super.onDetachedFromWindow()
    }

    private fun lighten(c:Int,v:Float)=Color.rgb(
        min(255,(Color.red(c)+(255-Color.red(c))*v).toInt()),
        min(255,(Color.green(c)+(255-Color.green(c))*v).toInt()),
        min(255,(Color.blue(c)+(255-Color.blue(c))*v).toInt()))
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}

private class TypewriterView(context:Context):View(context) {
    var progress=.5f
    var capsuleColor=Color.rgb(242,239,229)
    var railColor=Color.rgb(75,79,80)
    var capsuleStyle=0
    var lampOn=false
    var lampTint=0
    var charm=true
    var charmGlyph="✦"
    var secondCharm=false
    var charmGlyph2="❀"
    var capsuleWidth=86
    var capsuleHeight=36
    var railThickness=6
    var hammerAngle=0f
        private set
    private var strikeAnimator: android.animation.ValueAnimator? = null
    private var queuedStrikes=0
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    init { setLayerType(View.LAYER_TYPE_SOFTWARE,null) }

    /**
     * Queued strikes keep pace with rapid input and multi-codepoint characters.
     * Large paste events are capped so they cannot trigger hundreds of animations.
     */
    fun strike(count:Int=1) {
        queuedStrikes=(queuedStrikes+count.coerceIn(1,12)).coerceAtMost(18)
        if(strikeAnimator?.isRunning!=true) runNextStrike()
    }

    private fun runNextStrike() {
        if(queuedStrikes<=0) {
            strikeAnimator=null
            hammerAngle=0f
            invalidate()
            return
        }
        queuedStrikes--
        strikeAnimator=android.animation.ValueAnimator.ofFloat(0f,-30f,13f,-5f,0f).apply {
            duration=92L
            interpolator=android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                hammerAngle=animator.animatedValue as Float
                invalidate()
            }
            addListener(object:android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation:android.animation.Animator) {
                    runNextStrike()
                }
            })
            start()
        }
    }

    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val d=resources.displayMetrics.density
        val w=width.toFloat()
        val h=height.toFloat()
        val y=h*.70f
        val half=capsuleWidth*d/2f
        val x=(w*.5f+(progress.coerceIn(0f,1f)-.5f)*w*.72f)
            .coerceIn(half+dp(9),w-half-dp(9))
        val thickness=railThickness*d
        val capsuleH=capsuleHeight*d
        val top=y-capsuleH/2f
        val bottom=y+capsuleH/2f

        if(lampOn) {
            val lampColor=when(lampTint) {
                1 -> intArrayOf(255,190,207)
                2 -> intArrayOf(195,224,184)
                else -> intArrayOf(255,224,174)
            }
            paint.shader=RadialGradient(x,y-34f*d,dp(185).toFloat(),
                intArrayOf(
                    Color.argb(116,lampColor[0],lampColor[1],lampColor[2]),
                    Color.argb(42,lampColor[0],lampColor[1],lampColor[2]),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f,.48f,1f),Shader.TileMode.CLAMP)
            canvas.drawCircle(x,y-34f*d,dp(185).toFloat(),paint)
            paint.shader=null
            val beam=Path().apply {
                moveTo(x,y-8f*d)
                lineTo(x-120f*d,y-130f*d)
                quadTo(x,y-151f*d,x+120f*d,y-130f*d)
                close()
            }
            paint.color=Color.argb(24,255,239,207)
            canvas.drawPath(beam,paint)
        }

        // Blackened rail body, brushed steel highlight and solid end stops.
        paint.setShadowLayer(5f*d,0f,3f*d,Color.argb(108,0,0,0))
        paint.shader=LinearGradient(0f,y-thickness,0f,y+thickness,
            intArrayOf(Color.rgb(25,27,28),lighten(railColor,.28f),Color.rgb(50,54,55),Color.rgb(25,27,28)),
            null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f,y-thickness/2f,w,y+thickness/2f),thickness,thickness,paint)
        paint.clearShadowLayer()
        paint.shader=null
        paint.color=Color.rgb(26,29,30)
        canvas.drawRoundRect(RectF(0f,y-thickness*1.75f,dp(9).toFloat(),y+thickness*1.75f),
            dp(3).toFloat(),dp(3).toFloat(),paint)
        canvas.drawRoundRect(RectF(w-dp(9),y-thickness*1.75f,w,y+thickness*1.75f),
            dp(3).toFloat(),dp(3).toFloat(),paint)
        paint.color=Color.argb(108,255,255,255)
        canvas.drawLine(dp(9).toFloat(),y-thickness*.32f,w-dp(9).toFloat(),y-thickness*.32f,paint)

        // Capsule shell with a soft bevel and tiny status lamps.
        val r=RectF(x-half,top,x+half,bottom)
        paint.setShadowLayer(8f*d,0f,4f*d,Color.argb(118,0,0,0))
        paint.color=Color.rgb(34,37,37)
        canvas.drawRoundRect(RectF(r.left-dp(3),r.top-dp(3),r.right+dp(3),r.bottom+dp(3)),
            capsuleH*.5f,capsuleH*.5f,paint)
        paint.clearShadowLayer()
        paint.shader=LinearGradient(r.left,r.top,r.right,r.bottom,
            intArrayOf(lighten(capsuleColor,.29f),capsuleColor,darken(capsuleColor,.14f)),
            null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r,capsuleH*.48f,capsuleH*.48f,paint)
        paint.shader=null
        paint.color=Color.argb(105,255,255,255)
        canvas.drawRoundRect(RectF(r.left+dp(12),r.top+dp(5),r.right-dp(15),r.top+dp(10)),
            dp(4).toFloat(),dp(4).toFloat(),paint)
        drawCapsulePattern(canvas,r,d)

        val leds=intArrayOf(Color.rgb(115,183,119),Color.rgb(225,174,94),Color.rgb(111,119,111))
        val ledGap=dp(12).toFloat()
        for(i in 0..2) {
            paint.color=leds[i]
            canvas.drawCircle(r.left+dp(15)+i*ledGap,y,dp(2).toFloat(),paint)
        }

        // A metal hammer strikes and returns for each new character.
        canvas.save()
        canvas.rotate(hammerAngle,x,top-dp(2).toFloat())
        paint.color=Color.rgb(42,45,44)
        canvas.drawRoundRect(RectF(x-(2.5f*resources.displayMetrics.density).toInt(),top-dp(17),x+(2.5f*resources.displayMetrics.density).toInt(),top),dp(2).toFloat(),dp(2).toFloat(),paint)
        paint.shader=LinearGradient(x-dp(10),top-dp(20),x+dp(10),top-dp(14),
            intArrayOf(Color.rgb(45,47,47),Color.rgb(184,180,164),Color.rgb(59,61,59)),
            null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(x-dp(10),top-dp(20),x+dp(10),top-dp(14)),
            dp(2).toFloat(),dp(2).toFloat(),paint)
        paint.shader=null
        paint.color=Color.argb(112,255,255,255)
        canvas.drawLine(x-dp(6).toFloat(),top-dp(19),x+dp(5).toFloat(),top-dp(19),paint)
        canvas.restore()

        if(charm) drawHangingCharm(canvas,r.right-dp(10).toFloat(),bottom,charmGlyph,d,0)
        if(secondCharm) drawHangingCharm(canvas,r.left+dp(10).toFloat(),bottom,charmGlyph2,d,1)
    }


    override fun onDetachedFromWindow() {
        queuedStrikes=0
        val animator=strikeAnimator
        strikeAnimator=null
        animator?.cancel()
        hammerAngle=0f
        super.onDetachedFromWindow()
    }

    private fun drawHangingCharm(canvas:Canvas,anchorX:Float,bottom:Float,glyph:String,d:Float,side:Int) {
        val charmY=bottom+(if(side==0) dp(18) else dp(26)).toFloat()
        paint.color=Color.rgb(155,128,91)
        paint.strokeWidth=dp(1).toFloat()
        paint.style=Paint.Style.STROKE
        val startX=if(side==0) anchorX-dp(6) else anchorX+dp(6)
        canvas.drawLine(startX,bottom-dp(2),anchorX,charmY-dp(5),paint)
        paint.style=Paint.Style.FILL
        paint.color=Color.rgb(242,235,215)
        paint.textSize=dp(if(side==0) 16 else 14).toFloat()
        paint.typeface=Typeface.create("serif",Typeface.BOLD)
        paint.setShadowLayer(2f*d,0f,1f*d,Color.argb(120,0,0,0))
        canvas.drawText(glyph,anchorX-dp(7),charmY+dp(5),paint)
        paint.clearShadowLayer()
    }

    private fun drawCapsulePattern(canvas:Canvas,r:RectF,d:Float) {
        val clip=Path().apply {
            addRoundRect(r,capsuleWidth*d*.48f,capsuleHeight*d*.48f,Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)
        val light=Color.argb(78,255,255,255)
        val dark=Color.argb(58,32,35,34)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=1.15f*d
        paint.strokeCap=Paint.Cap.ROUND
        val centerY=r.centerY()
        when(capsuleStyle.coerceIn(0,20)) {
            0 -> {
                paint.color=light
                canvas.drawLine(r.left+dp(18),r.bottom-dp(7),r.right-dp(18),r.bottom-dp(7),paint)
            }
            1,11 -> {
                paint.color=if(capsuleStyle==1) light else dark
                for(i in 0..8) {
                    val x=r.left+dp(11)+i*dp(8).toFloat()
                    canvas.drawArc(RectF(x-dp(10),r.top+dp(3),x+dp(10),r.bottom-dp(3)),
                        205f,130f,false,paint)
                }
            }
            2,6,10 -> {
                for(i in 0..4) {
                    val x=r.left+dp(18)+i*dp(12).toFloat()
                    val y=centerY+(if(i%2==0) -1 else 1)*dp(4)
                    paint.color=if(i%2==0) light else dark
                    canvas.save()
                    canvas.rotate(if(i%2==0) -24f else 24f,x,y)
                    canvas.drawOval(RectF(x-dp(3),y-dp(7),x+dp(3),y+dp(7)),paint)
                    canvas.restore()
                }
            }
            3,7,15 -> {
                paint.color=light
                for(i in 0..4) {
                    val x=r.left+dp(18)+i*dp(12).toFloat()
                    val y=centerY
                    for(petal in 0..3) {
                        val angle=petal*Math.PI/2.0
                        canvas.drawCircle(
                            x+(kotlin.math.cos(angle)*dp(3)).toFloat(),
                            y+(kotlin.math.sin(angle)*dp(3)).toFloat(),
                            2f*d,paint
                        )
                    }
                    canvas.drawCircle(x,y,1.2f*d,paint)
                }
            }
            4,12 -> {
                paint.color=if(capsuleStyle==4) dark else light
                for(i in -2..7) {
                    val x=r.left+i*dp(10).toFloat()
                    canvas.drawLine(x,r.top+dp(4),x+dp(18),r.bottom-dp(4),paint)
                }
            }
            5,14 -> {
                paint.color=light
                for(i in 0..13) {
                    val x=r.left+dp(7)+((i*17)%max(1,(r.width()-dp(14)).toInt())).toFloat()
                    val y=r.top+dp(5)+((i*11)%max(1,(r.height()-dp(10)).toInt())).toFloat()
                    canvas.drawCircle(x,y,if(i%4==0) 1.7f*d else .9f*d,paint)
                }
            }
            8 -> {
                paint.color=light
                canvas.drawCircle(r.centerX(),centerY,dp(10).toFloat(),paint)
                canvas.drawCircle(r.centerX(),centerY,dp(6).toFloat(),paint)
                for(i in 0..7) {
                    val angle=i*Math.PI/4.0
                    val x=r.centerX()+(kotlin.math.cos(angle)*dp(8)).toFloat()
                    val y=centerY+(kotlin.math.sin(angle)*dp(8)).toFloat()
                    canvas.drawLine(r.centerX(),centerY,x,y,paint)
                }
            }
            9,13 -> {
                paint.color=light
                canvas.drawArc(RectF(r.left+dp(15),r.top+dp(7),r.right-dp(15),r.bottom-dp(4)),
                    195f,150f,false,paint)
                canvas.drawLine(r.centerX(),r.top+dp(8),r.centerX(),r.bottom-dp(7),paint)
            }
            16,17,18,19,20 -> {
                paint.color=light
                canvas.drawLine(r.left+dp(8),r.top+dp(8),r.right-dp(8),r.top+dp(8),paint)
                canvas.drawLine(r.left+dp(8),r.bottom-dp(8),r.right-dp(8),r.bottom-dp(8),paint)
                for(i in 0..4) {
                    val x=r.left+dp(15)+i*dp(12).toFloat()
                    val motif=Path().apply {
                        moveTo(x,centerY-dp(6))
                        lineTo(x+dp(4),centerY)
                        lineTo(x,centerY+dp(6))
                        lineTo(x-dp(4),centerY)
                        close()
                    }
                    canvas.drawPath(motif,paint)
                }
            }
        }
        paint.style=Paint.Style.FILL
        canvas.restore()
    }

    private fun lighten(c:Int,v:Float)=Color.rgb(
        min(255,(Color.red(c)+(255-Color.red(c))*v).toInt()),
        min(255,(Color.green(c)+(255-Color.green(c))*v).toInt()),
        min(255,(Color.blue(c)+(255-Color.blue(c))*v).toInt()))
    private fun darken(c:Int,v:Float)=Color.rgb(
        max(0,(Color.red(c)*(1f-v)).toInt()),
        max(0,(Color.green(c)*(1f-v)).toInt()),
        max(0,(Color.blue(c)*(1f-v)).toInt()))
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}

package n7.fidgetwidgets.ui

import n7.fidgetwidgets.R

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * The app's design system. Black page, dark grey tiles, a serif page title, monospace for
 * everything else, small pill controls, widgets shown on grid paper. White is the only loud
 * colour for text; the brand accent (ultraviolet, the colour of the app icon with Glitch) marks what is
 * chosen or the main action. Screens are built only from these pieces.
 */
object Ds {
    // Colours
    const val BG = 0xFF000000.toInt()
    const val CARD = 0xFF19191A.toInt()
    const val TILE = 0xFF2E2E30.toInt()
    const val PANEL = 0xFF1B1B1D.toInt()
    const val SELECTED = 0xFF2A2A2C.toInt()
    const val STROKE = 0xFF38383C.toInt()
    const val GRID = 0xFF1D1D20.toInt()
    const val TEXT = 0xFFF2F2F3.toInt()
    const val MUTED = 0xFF98989F.toInt()
    const val LIVE = 0xFF4BD964.toInt()
    /** Brand accent, also the accent dot in widgets (was red until 30.11.2026). Text on it is white. */
    const val ACCENT = 0xFFB03DFF.toInt()
    const val ON_ACCENT = 0xFFFFFFFF.toInt()
    private const val CLEAR = 0x00000000

    // Spacing and shape, dp
    const val GAP_S = 8
    const val GAP_M = 16
    const val GAP_L = 24
    const val PAGE = 16
    const val CONTROL = 44
    const val CHIP = 36
    /** Widest a page grows on tablets and unfolded phones; wider screens get black margins. */
    const val MAX_PAGE = 640

    fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    fun Context.dp(value: Float): Float = value * resources.displayMetrics.density

    private val mono: Typeface = Typeface.MONOSPACE
    private val serif: Typeface = Typeface.create("serif", Typeface.NORMAL)

    fun shape(color: Int, radiusPx: Float, strokeColor: Int? = null, strokePx: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx
        if (strokeColor != null) setStroke(strokePx, strokeColor)
    }

    private fun View.pressable(radiusPx: Float) {
        isClickable = true
        isFocusable = true
        foreground = RippleDrawable(ColorStateList.valueOf(0x2EFFFFFF), null, shape(TEXT, radiusPx))
    }

    /** Adds [view] full-width with a gap above it. */
    fun LinearLayout.add(view: View, top: Int = 0, height: Int = ViewGroup.LayoutParams.WRAP_CONTENT): View {
        addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height).apply {
            topMargin = context.dp(top)
        })
        return view
    }

    /**
     * A scrolling page on the app background. On a wide screen (tablet, unfolded phone, landscape)
     * the page stops at [maxWidthDp] and stays in the middle, so lines of text keep a readable length.
     */
    /** How far the page [screen] built is scrolled now, px (0 when there is none yet). */
    fun scrollOf(activity: Activity): Int =
        (activity.findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0) as? ScrollView)?.scrollY ?: 0

    /**
     * [keepScroll]: a page built again stays where it was scrolled to (false: from the top, e.g. another tab).
     * [restoreScroll]: where to scroll a page built for the first time after a rotate / fold / resize, px
     * (a page built in onResume misses Android's own restore, which runs while the window is still empty).
     */
    fun screen(activity: Activity, maxWidthDp: Int = MAX_PAGE, keepScroll: Boolean = true, restoreScroll: Int = 0, build: LinearLayout.() -> Unit) {
        val column = MaxWidthColumn(activity, activity.dp(maxWidthDp)).apply {
            orientation = LinearLayout.VERTICAL
            val pad = activity.dp(PAGE)
            setPadding(pad, activity.dp(GAP_L), pad, activity.dp(GAP_L))
            build()
        }
        // A page is built again on every return to it (and after a change on it): keep where it was scrolled to.
        val scrolled = if (!keepScroll) 0 else scrollOf(activity).takeIf { it > 0 } ?: restoreScroll
        activity.setContentView(ScrollView(activity).apply {
            // An id lets Android keep the scroll position when the window is rotated, folded or resized.
            id = R.id.page_scroll
            if (scrolled > 0) post { scrollTo(0, scrolled) }
            setBackgroundColor(BG)
            isVerticalScrollBarEnabled = false
            // The page is drawn edge to edge: keep it out from under the status bar, the gesture bar, the keyboard
            // and a camera cutout, and do not let it scroll under them either.
            clipToPadding = true
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                val grew = bars.bottom > view.paddingBottom
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                // The keyboard came up: bring the field being typed in above it.
                if (grew && insets.isVisible(WindowInsets.Type.ime())) view.post {
                    val focused = view.findFocus() ?: return@post
                    val rect = android.graphics.Rect()
                    focused.getDrawingRect(rect)
                    (view as ScrollView).offsetDescendantRectToMyCoords(focused, rect)
                    val visibleBottom = view.scrollY + view.height - view.paddingBottom - view.paddingTop
                    val below = rect.bottom + activity.dp(GAP_L) - visibleBottom
                    if (below > 0) view.smoothScrollBy(0, below)
                }
                WindowInsets.CONSUMED
            }
            addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
        })
    }

    /** Width a [screen] page gives its content, px: the window up to [maxWidthDp], minus the page margins. */
    fun contentWidth(activity: Activity, maxWidthDp: Int = MAX_PAGE): Int {
        val windowDp = activity.resources.configuration.screenWidthDp
        return activity.dp(minOf(windowDp, maxWidthDp) - 2 * PAGE)
    }

    /**
     * How many gallery tiles fit side by side. A tile needs [minTileDp], more with a large system
     * font, so names stay whole: one column on a narrow phone with big text, four on a tablet.
     */
    fun columns(activity: Activity, widthPx: Int, minTileDp: Int = 140, gapDp: Int = 12): Int {
        val fontScale = activity.resources.configuration.fontScale.coerceAtLeast(1f)
        val tile = activity.dp(minTileDp * fontScale)
        val gap = activity.dp(gapDp)
        return ((widthPx + gap) / (tile + gap)).toInt().coerceIn(1, 6)
    }

    /** Monospace text: the default voice of the app. */
    fun text(context: Context, value: String, sizeSp: Float = 14f, color: Int = TEXT) = TextView(context).apply {
        text = value
        typeface = mono
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setLineSpacing(0f, 1.2f)
    }

    /** Small capital caption above a group of controls. */
    fun label(context: Context, value: String) = text(context, value.uppercase(), 11f, MUTED).apply {
        letterSpacing = 0.08f
    }

    /** Page title in serif with a small monospace tag after it. */
    fun title(context: Context, value: String, tag: String = "", sizeSp: Float = 34f) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        isBaselineAligned = true
        addView(TextView(context).apply {
            text = value
            typeface = serif
            setTextColor(TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        })
        if (tag.isNotEmpty()) {
            addView(label(context, tag), LinearLayout.LayoutParams(-2, -2).apply { marginStart = context.dp(8) })
        }
    }

    /** Side by side, equal width. */
    fun row(context: Context, vararg views: View, gap: Int = GAP_S) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEachIndexed { index, view ->
            addView(view, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (index > 0) marginStart = context.dp(gap)
            })
        }
    }

    /** Filter of a page: pills in one line that scrolls sideways when there are many. */
    fun tabs(context: Context, names: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val radius = context.dp(CHIP / 2f)
        val cells = ArrayList<TextView>()
        fun paint(current: Int) = cells.forEachIndexed { index, cell ->
            val on = index == current
            cell.background = if (on) shape(ACCENT, radius) else shape(CLEAR, radius, STROKE, context.dp(1))
            cell.setTextColor(if (on) ON_ACCENT else TEXT)
            cell.isSelected = on
        }
        val line = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            // The line runs to the screen edges, the first pill still starts at the page margin.
            setPadding(context.dp(PAGE), 0, context.dp(PAGE), 0)
        }
        names.forEachIndexed { index, name ->
            val cell = text(context, name, 13f).apply {
                gravity = Gravity.CENTER
                isSingleLine = true
                minHeight = context.dp(CHIP)
                setPadding(context.dp(14), context.dp(4), context.dp(14), context.dp(4))
                pressable(radius)
                setOnClickListener {
                    paint(index)
                    onPick(index)
                }
            }
            cells += cell
            line.addView(cell, LinearLayout.LayoutParams(-2, -2).apply { if (index > 0) marginStart = context.dp(6) })
        }
        paint(selected)
        return android.widget.HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(line)
        }
    }

    /** A plain list inside a panel: name on the left, a note on the right, hairlines between. */
    fun list(context: Context, rows: List<Pair<String, String>>) = panel(context) {
        setPadding(context.dp(18), context.dp(6), context.dp(18), context.dp(6))
        rows.forEachIndexed { index, (name, note) ->
            if (index > 0) add(divider(context), height = 1)
            add(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = context.dp(44)
                addView(text(context, name, 14f).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(text(context, note, 12f, MUTED), LinearLayout.LayoutParams(-2, -2).apply { marginStart = context.dp(12) })
            })
        }
    }

    /** One widget in the gallery: picture on a square tile, name, a status line. Tap opens it. */
    /** [aspect]: the picture's width to its height; the picture fills the tile's window edge to edge, as the widget fills its place on a home screen. */
    /** [b] with its corners rounded by [r] pixels (a widget's picture sits on the tile like a widget on the screen). */
    private fun rounded(b: Bitmap, r: Float): Bitmap {
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP) }
        c.drawRoundRect(0f, 0f, b.width.toFloat(), b.height.toFloat(), r, r, p)
        return out
    }

    /** [ghost]: Glitch visits this widget; a small ghost sits at the end of the line under the name. */
    /** The mark of a widget Glitch visits: his silhouette in the brand ultraviolet on a dark round chip. */
    fun ghostBadge(context: Context) = ImageView(context).apply {
        setImageResource(n7.fidgetwidgets.R.drawable.ic_notify)
        imageTintList = ColorStateList.valueOf(ACCENT)
        background = shape(0xE6000000.toInt(), context.dp(15f), ACCENT, context.dp(1))
        val p = context.dp(6); setPadding(p, p, p, p)
        contentDescription = "Глитч приходит в гости"
    }

    fun galleryCard(context: Context, picture: Bitmap, name: String, meta: String, live: Boolean, aspect: Float = 1f, ghost: Boolean = false, onClick: () -> Unit) =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val radius = context.dp(24f)
            background = shape(CARD, radius)
            val pad = context.dp(4)
            setPadding(pad, pad, pad, context.dp(12))
            add(RatioFrame(context, aspect).apply {
                background = shape(TILE, context.dp(20f))
                clipToOutline = true
                // the whole widget, not cropped to the tile (a wide one used to lose its sides, the owner: "наполовину обрезано", 30.11)
                addView(ImageView(context).apply {
                    setImageBitmap(rounded(picture, picture.height * 0.09f))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    val p = context.dp(10); setPadding(p, p, p, p)
                })
            })
            add(FitLine(context, minSp = 11f, byWord = true).apply {
                text = name
                typeface = mono
                setTextColor(TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setLineSpacing(0f, 1.2f)
                // One line, so there is no empty line under a short name; a long name shrinks to fit, and ends in "…" if it still does not.
                minLines = 1
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(context.dp(10), 0, context.dp(10), 0)
            }, top = 10)
            add(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(10), 0, context.dp(10), 0)
                addView(View(context).apply { background = shape(if (live) LIVE else STROKE, context.dp(5f)) },
                    LinearLayout.LayoutParams(context.dp(10), context.dp(10)).apply { marginEnd = context.dp(8) })
                addView(text(context, meta, 12f, MUTED).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END },
                    LinearLayout.LayoutParams(0, -2, 1f))
                // a quiet mark: Glitch visits this game
                if (ghost) addView(ImageView(context).apply {
                    setImageResource(n7.fidgetwidgets.R.drawable.ic_notify)
                    imageTintList = ColorStateList.valueOf(ACCENT)
                    contentDescription = "Сюда приходит в гости Глитч"
                }, LinearLayout.LayoutParams(context.dp(14), context.dp(14)).apply { marginStart = context.dp(6) })
            }, top = 3)
            contentDescription = name
            pressable(radius)
            setOnClickListener { onClick() }
        }

    /** Where a widget is shown full size: grid paper in a rounded frame, the widget centred. */
    fun stage(context: Context, child: View, widthPx: Int, heightPx: Int, verticalPadding: Int = 28) =
        FrameLayout(context).apply {
            background = GridPaper(context.dp(24f), context.dp(9f), context.dp(1f))
            setPadding(0, context.dp(verticalPadding), 0, context.dp(verticalPadding))
            addView(child, FrameLayout.LayoutParams(widthPx, heightPx, Gravity.CENTER))
        }

    /** A block of text and controls under the stage. */
    fun panel(context: Context, build: LinearLayout.() -> Unit) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(PANEL, context.dp(28f))
        val pad = context.dp(18)
        setPadding(pad, pad, pad, pad)
        build()
    }

    /** Small pill button, as wide as its text. Filled = the main action; outline = the rest. */
    fun pill(context: Context, value: String, filled: Boolean, onClick: (() -> Unit)? = null) =
        text(context, value, 14f, if (filled) ON_ACCENT else TEXT).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            minHeight = context.dp(CONTROL)
            minWidth = context.dp(CONTROL)
            setPadding(context.dp(18), 0, context.dp(18), 0)
            val radius = context.dp(CONTROL / 2f)
            background = if (filled) shape(ACCENT, radius) else shape(CLEAR, radius, STROKE, context.dp(1))
            if (onClick != null) {
                pressable(radius)
                setOnClickListener { onClick() }
            }
        }

    /** Bar at the top of an inner page: a back arrow, a caption in the middle. */
    fun topBar(activity: Activity, caption: String) = FrameLayout(activity).apply {
        addView(BackArrow(activity).apply {
            contentDescription = "Назад"
            pressable(activity.dp(CONTROL / 2f))
            setOnClickListener { activity.finish() }
        }, FrameLayout.LayoutParams(activity.dp(CONTROL), activity.dp(CONTROL), Gravity.START or Gravity.CENTER_VERTICAL))
        addView(
            text(activity, caption, 13f, MUTED).apply {
                gravity = Gravity.CENTER
                isSingleLine = true
                minHeight = activity.dp(CHIP)
                setPadding(activity.dp(14), activity.dp(4), activity.dp(14), activity.dp(4))
                background = shape(CLEAR, activity.dp(CHIP / 2f), STROKE, activity.dp(1))
            },
            FrameLayout.LayoutParams(-2, -2, Gravity.CENTER),
        )
    }

    /** Puts [view] at the end of a line, at its own width. */
    fun atEnd(context: Context, view: View) = FrameLayout(context).apply {
        addView(view, FrameLayout.LayoutParams(-2, -2, Gravity.END))
    }

    /** A setting that is on or off: title, explanation and a switch; the whole row is tappable. */
    fun switchRow(
        context: Context, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit,
    ): View {
        val toggle = Toggle(context).apply { setChecked(checked, animate = false) }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(context, title, 14f))
            addView(text(context, subtitle, 12f, MUTED), LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(2) })
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(toggle, LinearLayout.LayoutParams(context.dp(40), context.dp(24)).apply {
                marginStart = context.dp(GAP_M)
            })
            contentDescription = title
            setOnClickListener {
                toggle.setChecked(!toggle.checked, animate = true)
                onChange(toggle.checked)
            }
        }
    }

    /**
     * Pick one of a few: one bar across the whole row, split into equal segments, so there is
     * never a ragged edge or a lonely option on its own line. Long names shrink to fit.
     */
    fun segmented(context: Context, names: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val radius = context.dp(CHIP / 2f)
        val cells = ArrayList<TextView>()
        fun paint(current: Int) = cells.forEachIndexed { index, cell ->
            val on = index == current
            cell.background = shape(if (on) ACCENT else CLEAR, radius)
            cell.setTextColor(if (on) ON_ACCENT else MUTED)
            cell.isSelected = on
        }
        names.forEachIndexed { index, name ->
            cells += FitLine(context, minSp = 7f).apply {
                text = name
                typeface = mono
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
                // One line, never broken inside a word: a name that does not fit shrinks, and only
                // past the smallest size (huge system font on a narrow phone) ends in "…".
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                setLineSpacing(0f, 1f)
                includeFontPadding = false
                minHeight = context.dp(CHIP)
                setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(4))
                pressable(radius)
                setOnClickListener {
                    paint(index)
                    onPick(index)
                }
            }
        }
        paint(selected)
        return FitRow(context).apply {
            orientation = LinearLayout.HORIZONTAL
            cells.forEach { addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
            val pad = context.dp(3)
            background = shape(CLEAR, radius + pad, STROKE, context.dp(1))
            setPadding(pad, pad, pad, pad)
        }
    }

    /** Pick a colour: round swatches in a line, the chosen one gets a white ring. */
    fun swatches(context: Context, colors: List<Int>, names: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val size = context.dp(30)
        val dots = ArrayList<View>()
        fun paint(current: Int) = dots.forEachIndexed { index, dot ->
            val on = index == current
            // Ring, a gap of panel colour, then the colour itself.
            dot.background = android.graphics.drawable.LayerDrawable(arrayOf(
                shape(CLEAR, size / 2f, if (on) TEXT else CLEAR, context.dp(1.5f).roundToInt()),
                shape(colors[index], size / 2f),
            )).apply {
                val inset = context.dp(if (on) 5 else 6)
                setLayerInset(1, inset, inset, inset, inset)
            }
            dot.isSelected = on
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            colors.forEachIndexed { index, _ ->
                val dot = View(context).apply {
                    contentDescription = names[index]
                    pressable(size / 2f)
                    setOnClickListener {
                        paint(index)
                        onPick(index)
                    }
                }
                dots += dot
                addView(dot, LinearLayout.LayoutParams(size, size).apply { if (index > 0) marginStart = context.dp(4) })
            }
            paint(selected)
        }
    }

    /** One line of settings: what it is on the left, its control on the right. */
    fun settingRow(context: Context, title: String, control: View) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(text(context, title, 14f), LinearLayout.LayoutParams(0, -2, 1f))
        addView(control, LinearLayout.LayoutParams(-2, -2))
    }

    /** Text the person types: a few lines on a dark well, monospace like the rest. */
    fun field(context: Context, hint: String, maxLength: Int) = android.widget.EditText(context).apply {
        this.hint = hint
        typeface = mono
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTextColor(TEXT)
        setHintTextColor(0xFF6E6E78.toInt())
        gravity = Gravity.TOP or Gravity.START
        minLines = 3
        maxLines = 6
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        filters = arrayOf(android.text.InputFilter.LengthFilter(maxLength))
        background = shape(0xFF121214.toInt(), context.dp(14f), STROKE, context.dp(1))
        setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
    }

    /** "Done" line: a green round tick and what happened. */
    fun done(context: Context, value: String) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(Tick(context), LinearLayout.LayoutParams(context.dp(20), context.dp(20)))
        addView(text(context, value, 13f), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = context.dp(10) })
    }

    /** Quiet underlined action, as wide as its text. */
    fun link(context: Context, value: String, onClick: () -> Unit) = FrameLayout(context).apply {
        addView(text(context, value, 12f, MUTED).apply {
            paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
            gravity = Gravity.CENTER_VERTICAL
            minHeight = context.dp(CONTROL)
            pressable(context.dp(8f))
            setOnClickListener { onClick() }
        }, FrameLayout.LayoutParams(-2, -2, Gravity.START))
    }

    /** Hairline between groups inside a panel. */
    fun divider(context: Context) = View(context).apply { setBackgroundColor(0xFF2B2B2E.toInt()) }
}

/** Back arrow drawn with thin round strokes, sitting at the left edge of its square. */
class BackArrow(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Ds.TEXT
    }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        paint.strokeWidth = 1.8f * d
        val cy = height / 2f
        val left = 2f * d
        val right = left + 22f * d
        val head = 8f * d
        path.rewind()
        path.moveTo(right, cy)
        path.lineTo(left, cy)
        path.moveTo(left + head, cy - head)
        path.lineTo(left, cy)
        path.lineTo(left + head, cy + head)
        canvas.drawPath(path, paint)
    }
}

/**
 * Text that shrinks to fit its width, down to [minSp], instead of breaking inside a word (the
 * built-in autosize does nothing on a single line). Fits the whole text, or with [byWord] only its
 * longest word, for text that may wrap onto more lines. Past the smallest size it ends in "…".
 */
class FitLine(context: Context, private val minSp: Float, private val byWord: Boolean = false) : TextView(context) {
    private var fullPx = 0f
    /** Set by [FitRow] so every segment of a bar ends up the same size. */
    var capPx = Float.MAX_VALUE

    override fun setTextSize(unit: Int, size: Float) {
        super.setTextSize(unit, size)
        fullPx = textSize
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val room = MeasureSpec.getSize(widthSpec) - totalPaddingLeft - totalPaddingRight
        if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && room > 0 && fullPx > 0f) {
            val minPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, minSp, resources.displayMetrics)
            val probe = Paint(paint).apply { textSize = fullPx }
            val wide = if (byWord) text.split(' ', '\n').maxOf { probe.measureText(it) } else probe.measureText(text.toString())
            // A little short of the edge: an exact fit rounds over it and gets the "…" anyway.
            val fit = if (wide <= room) fullPx else kotlin.math.floor(fullPx * room * 0.95f / wide).coerceAtLeast(minPx)
            val size = minOf(fit, capPx)
            if (size != paint.textSize) super.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        }
        super.onMeasure(widthSpec, heightSpec)
    }
}

/** A row of [FitLine]s that all take the size of the one that had to shrink most. */
class FitRow(context: Context) : LinearLayout(context) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val lines = (0 until childCount).map { getChildAt(it) }.filterIsInstance<FitLine>()
        lines.forEach { it.capPx = Float.MAX_VALUE }
        super.onMeasure(widthSpec, heightSpec)
        val smallest = lines.minOfOrNull { it.textSize } ?: return
        if (lines.any { it.textSize > smallest }) {
            lines.forEach { it.capPx = smallest }
            super.onMeasure(widthSpec, heightSpec)
        }
    }
}

/** A column that grows no wider than [maxPx]; its parent centres it. */
class MaxWidthColumn(context: Context, private val maxPx: Int) : LinearLayout(context) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val capped = if (MeasureSpec.getSize(widthSpec) > maxPx) MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.EXACTLY) else widthSpec
        super.onMeasure(capped, heightSpec)
    }
}

/** A frame that is always as tall as it is wide. */
/** A frame as wide as it is given and [aspect] times less tall. */
class RatioFrame(context: Context, private val aspect: Float) : FrameLayout(context) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec((MeasureSpec.getSize(widthSpec) / aspect).toInt(), MeasureSpec.EXACTLY))
}

class SquareFrame(context: Context) : FrameLayout(context) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) = super.onMeasure(widthSpec, widthSpec)
}

/** Grid paper inside a rounded hairline frame: the background of [Ds.stage]. */
class GridPaper(private val radius: Float, private val step: Float, private val line: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = line
        style = Paint.Style.STROKE
    }
    private val clip = Path()

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        clip.rewind()
        clip.addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.save()
        canvas.clipPath(clip)
        paint.color = Ds.GRID
        // Centre the grid so the cut-off cells at the edges are equal.
        var x = (w % step) / 2f
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, paint)
            x += step
        }
        var y = (h % step) / 2f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, paint)
            y += step
        }
        canvas.restore()
        paint.color = Ds.STROKE
        canvas.drawRoundRect(line / 2, line / 2, w - line / 2, h - line / 2, radius, radius, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** The on/off switch. Display only: the row that holds it handles the tap. */
class Toggle(context: Context) : View(context) {
    var checked = false
        private set
    private var position = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun setChecked(value: Boolean, animate: Boolean) {
        checked = value
        val target = if (value) 1f else 0f
        if (!animate) {
            position = target
            invalidate()
            return
        }
        ValueAnimator.ofFloat(position, target).apply {
            duration = 160
            addUpdateListener {
                position = it.animatedValue as Float
                invalidate()
            }
        }.start()
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        paint.color = blend(Ds.STROKE, Ds.ACCENT, position)
        canvas.drawRoundRect(0f, 0f, w, h, h / 2f, h / 2f, paint)
        paint.color = blend(Ds.MUTED, Ds.ON_ACCENT, position)
        val inset = h * 0.15f
        val r = h / 2f - inset
        canvas.drawCircle(inset + r + (w - 2 * (inset + r)) * position, h / 2f, r, paint)
    }

    private fun blend(from: Int, to: Int, t: Float): Int {
        fun channel(shift: Int) = ((from shr shift and 0xFF) + ((to shr shift and 0xFF) - (from shr shift and 0xFF)) * t).toInt()
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}

/** Green circle with a black tick: something went through. */
class Tick(context: Context) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Ds.LIVE }
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Ds.BG
    }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        canvas.drawCircle(s / 2, s / 2, s / 2, fill)
        mark.strokeWidth = s * 0.1f
        path.reset()
        path.moveTo(s * 0.3f, s * 0.51f)
        path.lineTo(s * 0.44f, s * 0.64f)
        path.lineTo(s * 0.7f, s * 0.37f)
        canvas.drawPath(path, mark)
    }
}

package com.himatech.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView

/** Plain views, no deprecated KeyboardView. Builds the rows of the current page. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class KeyboardView(
    context: Context,
    private val onKey: (Key, String) -> Unit,
    /** A word from the suggestion strip was tapped. */
    private val onSuggestion: (String) -> Unit = {},
) : LinearLayout(context) {

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var popup: PopupWindow? = null
    var shifted = false
        private set

    /** Follows the phone's dark/light setting at the time this view is built (the service rebuilds it on a change). */
    val isDark: Boolean = isNight(context)
    private val pal = if (isDark) Palette.DARK else Palette.LIGHT

    /** Letters page used last; the emoji search keyboard uses the same language. */
    private var lastLetters = Page.ARABIC

    /** Emoji page is showing its search box instead of the grid. */
    private var searchMode = false

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor(pal.background))
        setPadding(dp(3), dp(4), dp(3), dp(6))
        // Letters stay left-to-right like other phone keyboards; the text field handles RTL.
        layoutDirection = LAYOUT_DIRECTION_LTR
    }

    fun show(page: Page, shifted: Boolean = false) {
        this.shifted = shifted
        repeatHandler.removeCallbacksAndMessages(null)
        dismissPopup()
        removeAllViews()
        // The strip is on every page so the keyboard keeps one height; it only fills on letter pages.
        addView(strip, LayoutParams(LayoutParams.MATCH_PARENT, dp(STRIP_DP)))
        if (page != Page.ARABIC && page != Page.ENGLISH) setSuggestions(emptyList())
        if (page == Page.ARABIC || page == Page.ENGLISH) lastLetters = page
        if (page != Page.EMOJI) searchMode = false
        if (page == Page.EMOJI) {
            if (searchMode) showSearch() else showEmoji()
            return
        }
        for (row in Layouts.rows(page)) {
            val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
            for (key in row) rowView.addView(keyView(key), LayoutParams(0, dp(KEY_ROW_DP), key.weight))
            addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    // ---------------- Suggestion strip ----------------
    // Three words like the phone's own keyboard: the best one in the middle, in bold.

    private val slots = List(3) { i ->
        TextView(context).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (i == 1) pal.bestText else pal.text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setSingleLine()
            ellipsize = android.text.TextUtils.TruncateAt.END
            textDirection = TEXT_DIRECTION_FIRST_STRONG_LTR
            if (i == 1) setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = keyBackground(pal.background, pal.cellPressed)
            tapFeedback(this)
            setOnClickListener { (tag as? String)?.let(onSuggestion) }
        }
    }

    private val strip = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        for ((i, slot) in slots.withIndex()) {
            if (i > 0) addView(View(context).apply { setBackgroundColor(Color.parseColor(pal.divider)) },
                LayoutParams(dp(1), dp(20)))
            addView(slot, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
        }
    }

    /** [words] best first; shown as 2nd | 1st | 3rd. Empty list clears the strip. */
    fun setSuggestions(words: List<String>) {
        val order = listOf(words.getOrNull(1), words.getOrNull(0), words.getOrNull(2))
        for ((slot, word) in slots.zip(order)) {
            slot.text = word.orEmpty()
            slot.tag = word
            slot.isClickable = word != null
        }
    }

    /** [handler] decides what a key does; by default it goes to the app (the service). */
    private fun keyView(key: Key, handler: (Key, String) -> Unit = onKey): View {
        val special = key.type != KeyType.CHAR && key.type != KeyType.SPACE
        val label = if (shifted && key.type == KeyType.CHAR) key.label.uppercase() else key.label
        val tv = TextView(context).apply {
            text = if (key.type == KeyType.SHIFT && shifted) "⬆" else label
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(pal.text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (key.label.length > 2) 15f else 21f)
            // Darker shade while pressed, so every tap is visible.
            background = if (special) keyBackground(pal.special, pal.specialPressed) else keyBackground(pal.key, pal.keyPressed)
        }
        val wrapper = LinearLayout(context).apply {
            setPadding(dp(2), dp(3), dp(2), dp(3))
            addView(tv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        val output = if (shifted && key.type == KeyType.CHAR) key.text.uppercase() else key.text

        if (key.type == KeyType.DELETE) {
            // Hold to keep deleting
            val repeat = object : Runnable {
                override fun run() { handler(key, ""); repeatHandler.postDelayed(this, 60) }
            }
            tv.setOnTouchListener { _, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        tv.isPressed = true
                        tv.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        handler(key, ""); repeatHandler.postDelayed(repeat, 400)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        tv.isPressed = false
                        repeatHandler.removeCallbacks(repeat)
                    }
                }
                true
            }
        } else {
            tapFeedback(tv)
            tv.setOnClickListener { dismissPopup(); handler(key, output) }
            if (key.alts.isNotEmpty()) {
                tv.setOnLongClickListener {
                    showChoices(tv, key.alts, 22f) { alt -> handler(key.copy(text = alt), alt) }
                    true
                }
            }
        }
        return wrapper
    }

    /** Light vibration on touch-down; returns false so click and long-click still work. */
    private fun tapFeedback(v: View) = v.setOnTouchListener { view, e ->
        if (e.action == MotionEvent.ACTION_DOWN) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        false
    }

    /** Small dark popup above [anchor] with [choices] (letter forms, or skin tones). */
    private fun showChoices(anchor: View, choices: List<String>, textSp: Float, pick: (String) -> Unit) {
        dismissPopup()
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(pal.popup))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        for (choice in choices) {
            row.addView(TextView(context).apply {
                text = choice
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
                background = keyBackground(pal.popup, pal.popupPressed)
                tapFeedback(this)
                setOnClickListener { dismissPopup(); pick(choice) }
            }, LayoutParams(dp(44), dp(50)))
        }
        popup = PopupWindow(row, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, true).apply {
            isOutsideTouchable = true
            showAsDropDown(anchor, 0, -anchor.height - dp(56))
        }
    }

    fun dismissPopup() {
        popup?.dismiss()
        popup = null
    }

    // ---------------- Emoji cells (grid, recent, search results) ----------------

    private val glyphs = Paint()

    /** True if this phone's font draws [emoji] with a skin tone (Emoji_Modifier_Base). */
    private fun supportsTones(emoji: String): Boolean {
        val cp = emoji.codePointAt(0)
        if (cp in 0x1F1E6..0x1F1FF) return false // flags
        return glyphs.hasGlyph(Emojis.withTone(emoji, Emojis.TONES[2]))
    }

    /** Inserts [emoji] into the app and remembers it as recent. */
    private fun insertEmoji(emoji: String) {
        Emojis.addRecent(context, emoji)
        onKey(Key(emoji), emoji)
    }

    /** One emoji button: shows the saved skin tone; long press offers all tones. */
    private fun emojiCell(emoji: String, sizeSp: Float = 25f) = TextView(context).apply {
        text = Emojis.display(context, emoji)
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        background = keyBackground(pal.background, pal.cellPressed)
        tapFeedback(this)
        setOnClickListener { insertEmoji(text.toString()) }
        if (supportsTones(emoji)) {
            setOnLongClickListener { cell ->
                val base = Emojis.baseKey(emoji)
                val choices = listOf(base) + Emojis.TONES.map { Emojis.withTone(base, it) }
                showChoices(cell, choices.filter { glyphs.hasGlyph(it) }, 24f) { chosen ->
                    Emojis.saveTone(context, emoji, chosen)
                    text = chosen
                    insertEmoji(chosen)
                }
                true
            }
        }
    }

    // ---------------- Emoji page ----------------
    // Same height as the letter pages: a scrolling grid the height of 3 key rows + one bottom row
    // (ABC, search, category icons, space, delete). Built once, then reused, so opening it again is instant.

    private var emojiPanel: EmojiPanel? = null

    private fun showEmoji() {
        val panel = emojiPanel ?: EmojiPanel().also { emojiPanel = it }
        panel.refresh()
        addView(panel.scroll, LayoutParams(LayoutParams.MATCH_PARENT, dp(KEY_ROW_DP * 3)))
        addView(panel.bar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        panel.onShown()
    }

    private inner class EmojiPanel {
        val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false; overScrollMode = OVER_SCROLL_NEVER }
        val bar = LinearLayout(context).apply { orientation = HORIZONTAL }
        private val content = LinearLayout(context).apply { orientation = VERTICAL }
        private val recentGrid = LinearLayout(context).apply { orientation = VERTICAL }
        private val headers = ArrayList<View>()   // 0 = recent, then one per category
        private val tabs = ArrayList<TextView>()
        private val cells = ArrayList<Pair<TextView, String>>() // grid cells, to show newly saved tones
        private var current = -1
        private var firstShow = true

        init {
            addSection(Emojis.RECENT_TITLE, recentGrid)
            for (c in Emojis.categories) {
                val grid = LinearLayout(context).apply { orientation = VERTICAL }
                fillGrid(grid, c.emojis.filter { glyphs.hasGlyph(it) }, remember = true) // skip what this phone can't draw
                addSection(c.title, grid)
            }
            scroll.addView(content)
            scroll.setOnScrollChangeListener { _, _, y, _, _ -> highlight(sectionAt(y)) }

            bar.addView(keyView(Key("ABC", KeyType.LETTERS)), LayoutParams(0, dp(KEY_ROW_DP), 1.4f))
            bar.addView(iconButton("🔍") { searchMode = true; show(Page.EMOJI) }, LayoutParams(0, dp(KEY_ROW_DP), 1f))
            (listOf(Emojis.RECENT_ICON) + Emojis.categories.map { it.icon }).forEachIndexed { i, icon ->
                val holder = iconButton(icon) { highlight(i); scroll.smoothScrollTo(0, headers[i].top) }
                tabs.add(holder.getChildAt(0) as TextView)
                bar.addView(holder, LayoutParams(0, dp(KEY_ROW_DP), 1f))
            }
            bar.addView(keyView(Key(" ", KeyType.SPACE)), LayoutParams(0, dp(KEY_ROW_DP), 1.3f))
            bar.addView(keyView(Key("⌫", KeyType.DELETE)), LayoutParams(0, dp(KEY_ROW_DP), 1.4f))
        }

        /** Recent list and saved tones, refreshed each time the page opens (not while tapping). */
        fun refresh() {
            recentGrid.removeAllViews()
            val recent = Emojis.recent(context).filter { glyphs.hasGlyph(it) }
            if (recent.isEmpty()) {
                recentGrid.addView(TextView(context).apply {
                    text = "الإيموجي التي تستخدمها ستظهر هنا"
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor(pal.muted))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                }, LayoutParams(LayoutParams.MATCH_PARENT, dp(CELL_DP)))
            } else fillGrid(recentGrid, recent, remember = false)
            for ((cell, emoji) in cells) cell.text = Emojis.display(context, emoji)
        }

        fun onShown() {
            if (!firstShow) return
            firstShow = false
            // First time: open on "recent" if there is any, otherwise on the faces.
            val start = if (Emojis.recent(context).isEmpty()) 1 else 0
            highlight(start)
            scroll.post { scroll.scrollTo(0, headers[start].top) }
        }

        private fun addSection(title: String, grid: LinearLayout) {
            val header = TextView(context).apply {
                text = title
                setTextColor(Color.parseColor(pal.header))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(dp(8), dp(6), dp(8), dp(2))
                textDirection = TEXT_DIRECTION_RTL
                gravity = Gravity.END
            }
            headers.add(header)
            content.addView(header, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            content.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }

        private fun fillGrid(grid: LinearLayout, emojis: List<String>, remember: Boolean) {
            for (row in emojis.chunked(EMOJI_COLUMNS)) {
                val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
                for (e in row) {
                    val cell = emojiCell(e)
                    if (remember) cells.add(cell to e)
                    rowView.addView(cell, LayoutParams(0, dp(CELL_DP), 1f))
                }
                repeat(EMOJI_COLUMNS - row.size) { rowView.addView(View(context), LayoutParams(0, dp(CELL_DP), 1f)) }
                grid.addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        }

        /** Index of the section shown at the top of the grid. */
        private fun sectionAt(y: Int): Int {
            var index = 0
            for (i in headers.indices) if (headers[i].top <= y + dp(4)) index = i
            return index
        }

        private fun highlight(index: Int) {
            if (index == current) return
            current = index
            tabs.forEachIndexed { i, tab ->
                val on = i == index
                tab.alpha = if (on) 1f else 0.55f
                tab.background = keyBackground(if (on) pal.tabSelected else pal.background, pal.tabPressed)
            }
        }
    }

    /** Icon button for the emoji bottom row (search, categories). */
    private fun iconButton(icon: String, onClick: () -> Unit): LinearLayout {
        val tab = TextView(context).apply {
            text = icon
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            alpha = 0.55f
            background = keyBackground(pal.background, pal.tabPressed)
            tapFeedback(this)
            setOnClickListener { onClick() }
        }
        return LinearLayout(context).apply {
            setPadding(dp(1), dp(3), dp(1), dp(3))
            addView(tab, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
    }

    // ---------------- Emoji search ----------------
    // Search box + one row of results + a small letter keyboard, same total height as the letter pages.
    // Letters typed here go ONLY into the search box: they are never sent to the app, so the
    // message tracker and the analysis never see them.

    private var query = ""
    private var searchArabic = true
    private var queryView: TextView? = null
    private var resultsRow: LinearLayout? = null
    private var resultsScroll: HorizontalScrollView? = null

    private fun showSearch() {
        if (queryView == null) searchArabic = lastLetters == Page.ARABIC
        val top = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val box = TextView(context).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            textDirection = TEXT_DIRECTION_FIRST_STRONG_LTR
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setSingleLine()
            setPadding(dp(10), 0, dp(10), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor(pal.searchBox))
            }
        }
        queryView = box
        val row = LinearLayout(context).apply { orientation = HORIZONTAL }
        resultsRow = row
        val hs = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
            addView(row)
        }
        resultsScroll = hs
        top.addView(box, LayoutParams(0, dp(36), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        top.addView(hs, LayoutParams(0, dp(SEARCH_TOP_DP), 1.9f))
        addView(top, LayoutParams(LayoutParams.MATCH_PARENT, dp(SEARCH_TOP_DP)))

        val letters = if (searchArabic) Layouts.arabic else Layouts.english
        for (r in letters.take(3)) {
            val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
            for (key in r) rowView.addView(keyView(key, ::onSearchKey), LayoutParams(0, dp(SEARCH_ROW_DP), key.weight))
            addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        val bottom = LinearLayout(context).apply { orientation = HORIZONTAL }
        for (key in listOf(
            Key("←", KeyType.LETTERS, weight = 1.4f),      // back to the emoji grid
            Key("🌐", KeyType.LANG),
            Key(" ", KeyType.SPACE, weight = 5f),
        )) bottom.addView(keyView(key, ::onSearchKey), LayoutParams(0, dp(SEARCH_ROW_DP), key.weight))
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        updateSearch()
    }

    /** Keys of the search keyboard. Nothing here reaches the app. */
    private fun onSearchKey(key: Key, output: String) {
        when (key.type) {
            KeyType.CHAR -> query += output
            KeyType.SPACE -> if (query.isNotEmpty() && !query.endsWith(" ")) query += " "
            KeyType.DELETE -> if (query.isNotEmpty()) {
                query = query.substring(0, query.offsetByCodePoints(query.length, -1))
            }
            KeyType.LANG -> { searchArabic = !searchArabic; show(Page.EMOJI); return }
            KeyType.LETTERS -> { searchMode = false; query = ""; show(Page.EMOJI); return }
            else -> return // shift, symbols, enter: not used in search
        }
        updateSearch()
    }

    private fun updateSearch() {
        val box = queryView ?: return
        val row = resultsRow ?: return
        if (query.isEmpty()) {
            box.text = if (searchArabic) "ابحث عن إيموجي" else "Search emoji"
            box.setTextColor(Color.parseColor(pal.hint))
        } else {
            box.text = query
            box.setTextColor(Color.parseColor(pal.text))
        }
        val found = if (query.isBlank()) Emojis.recent(context) else Emojis.search(query)
        row.removeAllViews()
        val shown = found.filter { glyphs.hasGlyph(it) }
        if (shown.isEmpty() && query.isNotBlank()) {
            row.addView(TextView(context).apply {
                text = if (searchArabic) "لا توجد نتائج" else "No results"
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(pal.muted))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(10), 0, dp(10), 0)
            }, LayoutParams(LayoutParams.WRAP_CONTENT, dp(SEARCH_TOP_DP)))
        }
        for (e in shown) row.addView(emojiCell(e, 23f), LayoutParams(dp(40), dp(SEARCH_TOP_DP)))
        resultsScroll?.scrollTo(0, 0)
    }

    /** Rounded key background: [normal] colour, [pressed] colour while the finger is down. */
    private fun keyBackground(normal: String, pressed: String) = StateListDrawable().apply {
        fun shape(color: String) = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(Color.parseColor(color))
        }
        addState(intArrayOf(android.R.attr.state_pressed), shape(pressed))
        addState(intArrayOf(), shape(normal))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** All keyboard colours in one place. LIGHT is the original look. */
    private data class Palette(
        val background: String, val key: String, val keyPressed: String,
        val special: String, val specialPressed: String,
        val text: String, val bestText: String, val muted: String, val header: String, val hint: String,
        val cellPressed: String, val tabSelected: String, val tabPressed: String, val divider: String,
        val popup: String, val popupPressed: String, val searchBox: String,
    ) {
        companion object {
            val LIGHT = Palette(
                background = "#ECEFF1", key = "#FFFFFF", keyPressed = "#CFD8DC",
                special = "#CFD8DC", specialPressed = "#B0BEC5",
                text = "#263238", bestText = "#263238", muted = "#78909C", header = "#546E7A", hint = "#90A4AE",
                cellPressed = "#CFD8DC", tabSelected = "#CFD8DC", tabPressed = "#B0BEC5", divider = "#CFD8DC",
                popup = "#37474F", popupPressed = "#546E7A", searchBox = "#FFFFFF",
            )
            val DARK = Palette(
                background = "#1B1B1F", key = "#3A3A40", keyPressed = "#55555C",
                special = "#2A2A2F", specialPressed = "#46464C",
                text = "#ECEFF1", bestText = "#FFFFFF", muted = "#B0BEC5", header = "#B0BEC5", hint = "#8A8F98",
                cellPressed = "#3A3A40", tabSelected = "#3A3A40", tabPressed = "#46464C", divider = "#3A3A40",
                popup = "#2A2A2F", popupPressed = "#46464C", searchBox = "#3A3A40",
            )
        }
    }

    companion object {
        fun isNight(context: Context): Boolean =
            (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

        private const val KEY_ROW_DP = 50     // height of one key row (same as the letter pages)
        private const val CELL_DP = 44        // emoji cell height
        private const val EMOJI_COLUMNS = 8
        // Search mode: 44 + 4 x 39 = 200 = 4 x 50, so the keyboard keeps its height.
        private const val SEARCH_TOP_DP = 44
        private const val SEARCH_ROW_DP = 39
        private const val STRIP_DP = 40       // suggestion strip above the keys
    }
}

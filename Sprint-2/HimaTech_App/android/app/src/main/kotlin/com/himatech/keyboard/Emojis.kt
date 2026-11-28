package com.himatech.keyboard

import android.content.Context

/**
 * Emoji for the keyboard's emoji page, grouped like a phone keyboard.
 * The pictures come from the phone's own emoji font, so they look like the phone's other keyboards.
 * Emojis the font can't draw are skipped by [KeyboardView]. No skin-tone variants.
 * Only the emoji themselves are saved (recently used); never any text.
 */
object Emojis {
    data class Category(val icon: String, val title: String, val emojis: List<String>)

    const val RECENT_ICON = "🕘"
    const val RECENT_TITLE = "المستخدمة مؤخرًا"
    private const val PREF_RECENT = "recent_emoji"
    private const val SEP = "|"
    private const val MAX_RECENT = 32

    private fun list(s: String) = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    val categories: List<Category> = listOf(
        Category("😀", "الوجوه والأشخاص", list("""
            😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 ☺️ 😚 😙 🥲 😋 😛 😜 🤪 😝 🤑
            🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 🤥 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🤧 🥵 🥶 🥴
            😵 🤯 🤠 🥳 🥸 😎 🤓 🧐 😕 😟 🙁 ☹️ 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞
            😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 ☠️ 💩 🤡 👹 👺 👻 👽 👾 🤖 😺 😸 😹 😻 😼 😽 🙀 😿
            😾 🙈 🙉 🙊 👋 🤚 🖐️ ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜
            👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 🦾 🦵 🦶 👂 🦻 👃 🧠 🦷 🦴 👀 👁️ 👅 👄 👶 🧒 👦 👧 🧑
            👱 👨 🧔 👩 🧓 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🧏 🙇 🤦 🤷 👮 🕵️ 💂 👷 🤴 👸 👳 👲 🧕 🤵 👰
            🤰 🤱 👼 🎅 🤶 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧞 🧟 💆 💇 🚶 🧍 🧎 🏃 💃 🕺 👯 🧖 🧗 🤸 🤹 🧘
            👭 👫 👬 👪 🗣️ 👤 👥 👣
        """)),
        Category("🐻", "الحيوانات والطبيعة", list("""
            🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐽 🐸 🐵 🐔 🐧 🐦 🐤 🐣 🐥 🦆 🦅 🦉 🦇 🐺 🐗
            🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🦟 🦗 🕷️ 🦂 🐢 🐍 🦎 🦖 🦕 🐙 🦑 🦐 🦞 🦀 🐡 🐠 🐟 🐬 🐳 🐋
            🦈 🐊 🐅 🐆 🦓 🦍 🦧 🐘 🦛 🦏 🐪 🐫 🦒 🦘 🐃 🐂 🐄 🐎 🐖 🐏 🐑 🦙 🐐 🦌 🐕 🐩 🐈 🐓
            🦃 🦚 🦜 🦢 🦩 🕊️ 🐇 🦝 🦨 🦡 🦦 🦥 🐁 🐀 🐿️ 🦔 🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘️ 🍀 🎍 🎋 🍃
            🍂 🍁 🍄 🐚 🌾 💐 🌷 🌹 🥀 🌺 🌸 🌼 🌻 🌞 🌝 🌛 🌜 🌚 🌕 🌙 🌎 🌍 🌏 🪐 💫 ⭐ 🌟 ✨
            ⚡ ☄️ 💥 🔥 🌪️ 🌈 ☀️ 🌤️ ⛅ 🌥️ ☁️ 🌦️ 🌧️ ⛈️ 🌩️ 🌨️ ❄️ ☃️ ⛄ 🌬️ 💨 💧 💦 ☔ ☂️ 🌊 🌫️
        """)),
        Category("🍔", "الأكل والشرب", list("""
            🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥬 🥒 🌶️ 🌽 🥕 🧄 🧅 🥔
            🍠 🥐 🥯 🍞 🥖 🥨 🧀 🥚 🍳 🧈 🥞 🧇 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🥙 🧆 🌮 🌯 🥗 🥘 🥫
            🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🍥 🥠 🥮 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 🍭 🍬 🍫 🍿
            🍩 🍪 🌰 🥜 🍯 🥛 🍼 ☕ 🍵 🧃 🥤 🧋 🧉 🧊 🥄 🍴 🍽️ 🥣 🥡 🥢 🧂
        """)),
        Category("⚽", "الأنشطة", list("""
            ⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🪀 🏓 🏸 🏒 🏑 🥍 🏏 🥅 ⛳ 🪁 🏹 🎣 🤿 🥊 🥋 🎽 🛹 🛼
            🛷 ⛸️ 🥌 🎿 ⛷️ 🏂 🪂 🏋️ 🤼 🤸 ⛹️ 🤺 🤾 🏌️ 🏇 🧘 🏄 🏊 🤽 🚣 🧗 🚵 🚴 🏆 🥇 🥈 🥉 🏅
            🎖️ 🏵️ 🎗️ 🎫 🎟️ 🎪 🎭 🩰 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🪕 🎻 🎲 ♟️ 🎯 🎳 🎮 🧩 🎉
            🎊 🎈 🎁 🎀 🪅 🎃 🎆 🎇 🧨
        """)),
        Category("🚗", "السفر والأماكن", list("""
            🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🛻 🚚 🚛 🚜 🛵 🏍️ 🛺 🚲 🛴 🚨 🚔 🚍 🚘 🚖 🚡 🚠 🚟 🚃
            🚋 🚞 🚝 🚄 🚅 🚈 🚂 🚆 🚇 🚊 🚉 ✈️ 🛫 🛬 🛩️ 💺 🛰️ 🚀 🛸 🚁 🛶 ⛵ 🚤 🛥️ 🛳️ ⛴️ 🚢 ⚓
            ⛽ 🚧 🚦 🚥 🚏 🗺️ 🗿 🗽 🗼 🏰 🏯 🏟️ 🎡 🎢 🎠 ⛲ ⛱️ 🏖️ 🏝️ 🏜️ 🌋 ⛰️ 🏔️ 🗻 🏕️ ⛺ 🏠 🏡
            🏘️ 🏚️ 🏗️ 🏭 🏢 🏬 🏣 🏤 🏥 🏦 🏨 🏪 🏫 🏩 💒 🏛️ ⛪ 🕌 🕋 🕍 🛕 🌅 🌄 🌠 🌇 🌆 🏙️ 🌃
            🌌 🌉 🌁
        """)),
        Category("💡", "الأشياء", list("""
            ⌚ 📱 📲 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💽 💾 💿 📀 📷 📸 📹 🎥 📞 ☎️ 📟 📠 📺 📻 🎙️ ⏰ ⏱️ ⌛ ⏳ 📡
            🔋 🔌 💡 🔦 🕯️ 🧯 💸 💵 💰 💳 💎 ⚖️ 🧰 🔧 🔨 ⚒️ 🛠️ 🔩 ⚙️ 🧱 🧲 🔮 🧿 💈 🔭 🔬 🩹 🩺
            💊 💉 🧬 🦠 🧫 🧪 🌡️ 🧹 🧺 🧻 🚽 🚿 🛁 🧼 🪥 🧽 🧴 🛎️ 🔑 🗝️ 🚪 🪑 🛋️ 🛏️ 🧸 🖼️ 🛍️ 🛒
            🎏 🎎 🏮 🎐 🧧 ✉️ 📩 📨 📧 💌 📥 📤 📦 🏷️ 📪 📫 📬 📭 📮 📜 📃 📄 📑 🧾 📊 📈 📉 🗒️
            🗓️ 📆 📅 📇 🗃️ 🗳️ 🗄️ 📋 📁 📂 🗂️ 🗞️ 📰 📓 📔 📒 📕 📗 📘 📙 📚 📖 🔖 🧷 🔗 📎 🖇️ 📐
            📏 🧮 📌 📍 ✂️ 🖊️ 🖋️ ✒️ 🖌️ 🖍️ 📝 ✏️ 🔍 🔎 🔏 🔐 🔒 🔓 👓 🕶️ 🥽 👔 👕 👖 🧣 🧤 🧥 🧦
            👗 👘 🥻 👚 👛 👜 👝 🎒 👞 👟 🥾 🥿 👠 👡 👢 👑 👒 🎩 🎓 🧢 ⛑️ 💄 💍 🌂
        """)),
        Category("❤️", "القلوب والرموز", list("""
            ❤️ 🧡 💛 💚 💙 💜 🤎 🖤 🤍 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 💋 💯 💢 💬 💭 🗯️ 💤 🎵 🎶
            ☮️ ✝️ ☪️ 🕉️ ☸️ ✡️ 🔯 ☯️ ☦️ 🛐 ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ ⛎ 🆔 ⚛️ ✅ ☑️ ✔️
            ❌ ❎ ➕ ➖ ➗ ✖️ ♾️ ‼️ ⁉️ ❓ ❔ ❕ ❗ 〰️ 💱 💲 ⚕️ ♻️ ⚜️ 🔱 📛 🔰 ⭕ ✳️ ✴️ ❇️ ©️ ®️
            ™️ #️⃣ *️⃣ 0️⃣ 1️⃣ 2️⃣ 3️⃣ 4️⃣ 5️⃣ 6️⃣ 7️⃣ 8️⃣ 9️⃣ 🔟 🔠 🔡 🔢 🔣 🔤 🅰️ 🆎 🅱️ 🆑 🆒 🆓 ℹ️ 🆕 🆖
            🅾️ 🆗 🅿️ 🆘 🆙 🆚 🔴 🟠 🟡 🟢 🔵 🟣 🟤 ⚫ ⚪ 🟥 🟧 🟨 🟩 🟦 🟪 🟫 ⬛ ⬜ 🔶 🔷 🔸 🔹
            🔺 🔻 💠 🔘 🔳 🔲 ▶️ ⏸️ ⏹️ ⏺️ ⏭️ ⏮️ ⏩ ⏪ 🔀 🔁 🔂 ◀️ 🔼 🔽 ⏫ ⏬ ➡️ ⬅️ ⬆️ ⬇️ ↗️ ↘️
            ↙️ ↖️ ↕️ ↔️ ↪️ ↩️ ⤴️ ⤵️ 🔃 🔄 🔙 🔚 🔛 🔜 🔝 ♠️ ♣️ ♥️ ♦️ 🃏 🎴 🀄 🕐 🕑 🕒 🕓 🕔 🕕
            🕖 🕗 🕘 🕙 🕚 🕛 🔇 🔈 🔉 🔊 🔔 🔕 📣 📢 🚫 ⛔ 📵 🚭 🚸 ⚠️ 🚷 🚯 🚳 🚱
        """)),
        Category("🏳️", "الأعلام", list("""
            🇸🇦 🇦🇪 🇰🇼 🇶🇦 🇧🇭 🇴🇲 🇾🇪 🇮🇶 🇯🇴 🇵🇸 🇱🇧 🇸🇾 🇪🇬 🇸🇩 🇱🇾 🇹🇳 🇩🇿 🇲🇦 🇲🇷 🇸🇴 🇩🇯 🇰🇲
            🇹🇷 🇺🇸 🇬🇧 🇫🇷 🇩🇪 🇮🇹 🇪🇸 🇵🇹 🇳🇱 🇧🇪 🇨🇭 🇦🇹 🇸🇪 🇳🇴 🇩🇰 🇫🇮 🇮🇪 🇷🇺 🇺🇦 🇵🇱 🇬🇷 🇨🇦 🇲🇽
            🇧🇷 🇦🇷 🇨🇱 🇨🇴 🇵🇪 🇯🇵 🇰🇷 🇨🇳 🇮🇳 🇵🇰 🇮🇩 🇲🇾 🇸🇬 🇵🇭 🇹🇭 🇻🇳 🇦🇺 🇳🇿 🇿🇦 🇳🇬 🇰🇪 🇪🇹 🇸🇳
            🇮🇷 🇦🇫 🇧🇩 🇦🇿 🇰🇿 🇺🇿 🏳️ 🏴 🏁 🚩 🎌
        """)),
    )

    /** Most recent first. */
    fun recent(context: Context): List<String> =
        prefs(context).getString(PREF_RECENT, "").orEmpty().split(SEP).filter { it.isNotEmpty() }

    fun addRecent(context: Context, emoji: String) {
        val list = (listOf(emoji) + recent(context).filter { it != emoji }).take(MAX_RECENT)
        prefs(context).edit().putString(PREF_RECENT, list.joinToString(SEP)).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("keyboard", Context.MODE_PRIVATE)

    // ---------------- Skin tones ----------------

    /** Light to dark (U+1F3FB..U+1F3FF). */
    val TONES = listOf("🏻", "🏼", "🏽", "🏾", "🏿")

    /** The emoji without any skin tone or variation selector; used as the key for the saved tone. */
    fun baseKey(emoji: String): String {
        var s = emoji.replace("️", "")
        for (t in TONES) s = s.replace(t, "")
        return s
    }

    fun withTone(emoji: String, tone: String) = baseKey(emoji) + tone

    /** What the grid shows for [emoji]: the tone the child picked last time, or the emoji itself. */
    fun display(context: Context, emoji: String): String =
        tonePrefs(context).getString(baseKey(emoji), null) ?: emoji

    fun saveTone(context: Context, emoji: String, chosen: String) {
        tonePrefs(context).edit().putString(baseKey(emoji), chosen).apply()
    }

    private fun tonePrefs(context: Context) = context.getSharedPreferences("emoji_tones", Context.MODE_PRIVATE)

    // ---------------- Search ----------------
    // Keywords, all offline: English from the Unicode character names built into Android
    // (Character.getName), Arabic from the word list below, plus each category's words and
    // country names for flags. Typing in the search box never reaches the app or the analysis.

    /** Lower case, Arabic without tashkeel/tatweel, أإآٱ→ا, ة→ه, ى→ي, ؤ→و, ئ→ي. */
    fun normalize(s: String): String {
        val out = StringBuilder(s.length)
        for (ch in s.lowercase()) {
            when (ch) {
                in 'ً'..'ٟ', 'ٰ', 'ـ' -> {}
                'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
                'ة' -> out.append('ه')
                'ى', 'ئ' -> out.append('ي')
                'ؤ' -> out.append('و')
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private val categoryWords = listOf(
        "وجه وجوه ناس اشخاص شخص face person people",
        "حيوان حيوانات طبيعه طقس نبات animal nature weather plant",
        "اكل شرب طعام اكلات food drink",
        "رياضه لعب نشاط العاب sport game activity",
        "سفر مكان اماكن مواصلات مباني travel place building",
        "اشياء اغراض object",
        "رموز رمز symbol",
        "علم اعلام دوله دول flag country",
    )

    /** Arabic word -> emojis it should find. */
    private val arabicWords = mapOf(
        "ضحك ضحكه يضحك هههه" to "😀 😃 😄 😁 😆 😅 🤣 😂 😹",
        "ابتسامه مبتسم ابتسم" to "😀 😃 😄 😁 🙂 😊 ☺️ 😇 😸",
        "سعيد فرح فرحان مبسوط وناسه" to "😀 😃 😄 😁 😊 🥰 🥳 😆 🤩",
        "حب احبك حبيبي غرام" to "🥰 😍 😘 😻 ❤️ 💕 💞 💓 💗 💖 💘 💝 💌 💑",
        "قلب قلوب" to "❤️ 🧡 💛 💚 💙 💜 🤎 🖤 🤍 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ♥️",
        "بوسه قبله" to "😘 😗 😚 😙 💋",
        "غمزه" to "😉 😜",
        "حزين حزن زعلان" to "😢 😭 😞 😔 😟 🙁 ☹️ 😿 💔 🥺",
        "بكاء يبكي دموع دمعه" to "😢 😭 😿 🥲 😂",
        "غضب معصب عصبي زعل" to "😠 😡 🤬 😤 👿 💢 😒",
        "خوف خايف رعب" to "😨 😰 😱 😧 😦 🙀",
        "صدمه مصدوم مستغرب" to "😲 😮 😯 😳 🤯 😱",
        "تفكير افكر يفكر" to "🤔 🧐",
        "نوم نعسان نايم" to "😴 😪 🥱 💤",
        "مريض مرض تعبان" to "🤒 🤕 🤢 🤮 🤧 😷",
        "حر حار" to "🥵 🔥 ☀️",
        "برد بارد" to "🥶 ❄️ ☃️ ⛄",
        "مجنون" to "🤪 😜 🤯",
        "رايق كشخه" to "😎",
        "فلوس مال" to "🤑 💸 💵 💰 💳",
        "سكوت اسكت سر" to "🤫 🤐 😶",
        "ملل طفش" to "🥱 😑 😐 🙄",
        "خجل مستحي" to "😊 ☺️ 🥺 😳 🙈",
        "شيطان" to "😈 👿",
        "موت جمجمه" to "💀 ☠️",
        "شبح" to "👻",
        "فضائي" to "👽 👾 🛸",
        "روبوت" to "🤖",
        "قطه قط بس" to "🐱 🐈 😺 😸 😹 😻 😼 😽 🙀 😿 😾",
        "قرد" to "🙈 🙉 🙊 🐵 🦍 🦧",
        "يد ايد اصابع" to "👋 🤚 🖐️ ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏",
        "لايك تمام اوكي زين" to "👍 👌 ✅ 🆗 💯",
        "سلام مرحبا هلا باي" to "👋 🙋",
        "تصفيق" to "👏 🙌",
        "دعاء شكرا رجاء" to "🙏 🤲",
        "قوه قوي عضلات" to "💪 🦾",
        "نصر" to "✌️",
        "ولد" to "👦 🧒 👶",
        "بنت" to "👧 👩 👸",
        "رجل رجال" to "👨 🧔 👴",
        "امراه حرمه" to "👩 👵 🧕",
        "طفل بيبي" to "👶 🍼 🧒",
        "عائله" to "👪",
        "شرطه شرطي" to "👮 🚓 🚔",
        "ملك ملكه تاج" to "🤴 👸 👑",
        "عيون عين شوف" to "👀 👁️",
        "كلب" to "🐶 🐕 🐩",
        "اسد" to "🦁",
        "حصان" to "🐴 🐎 🦄",
        "جمل" to "🐪 🐫",
        "طير عصفور" to "🐦 🐤 🐣 🐥 🕊️ 🦜",
        "سمك سمكه بحر" to "🐟 🐠 🐡 🐬 🐳 🐋 🦈 🌊 🐚",
        "ورد ورده زهره" to "🌹 🌷 🌺 🌸 🌼 🌻 💐 🥀",
        "شجره شجر" to "🌳 🌲 🌴 🎄",
        "شمس" to "☀️ 🌞 🌅 🌄",
        "قمر هلال" to "🌙 🌛 🌜 🌝 🌚 🌕",
        "نجم نجمه نجوم" to "⭐ 🌟 ✨ 💫 🌠",
        "مطر" to "🌧️ ☔ 💧 💦 ⛈️",
        "نار" to "🔥",
        "ثلج" to "❄️ ☃️ ⛄",
        "قوس قزح" to "🌈",
        "جوعان وجبه" to "🍔 🍕 🍟 🌭 🍗 🍖 🍝 🍜 🍲 🍛 🍣 🥗 🌮 🌯 🥙 🍽️ 🍴",
        "بيتزا" to "🍕",
        "برجر همبرجر" to "🍔",
        "قهوه" to "☕",
        "شاي" to "🍵",
        "حلا حلويات حلو" to "🍰 🎂 🧁 🍩 🍪 🍫 🍬 🍭 🍦 🍨 🍧 🍮",
        "كيك عيد ميلاد" to "🎂 🍰 🧁 🎉 🎈 🎁 🥳",
        "تفاح تفاحه" to "🍏 🍎",
        "موز" to "🍌",
        "بطيخ" to "🍉",
        "عنب" to "🍇",
        "فراوله" to "🍓",
        "فواكه فاكهه" to "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝",
        "خضار خضروات" to "🍅 🍆 🥑 🥦 🥬 🥒 🌶️ 🌽 🥕 🧄 🧅 🥔",
        "ماء موي عطشان" to "💧 🥤 🧊",
        "حليب" to "🥛 🍼",
        "كوره كره قدم" to "⚽ 🏀 🏈 ⚾ 🎾 🏐",
        "سله" to "🏀",
        "كاس فوز بطل فايز" to "🏆 🥇 🏅",
        "قيم بلايستيشن" to "🎮 🎲 🧩 ♟️",
        "موسيقى اغنيه غناء" to "🎵 🎶 🎤 🎧 🎼 🎹 🎸 🥁 🎻",
        "حفله احتفال مبروك" to "🎉 🎊 🥳 🎈 🎆 🎇",
        "هديه" to "🎁",
        "رسم الوان" to "🎨 🖌️ 🖍️",
        "سياره سيارات" to "🚗 🚕 🚙 🏎️ 🚓",
        "طياره طيران" to "✈️ 🛫 🛬",
        "صاروخ" to "🚀",
        "بيت منزل" to "🏠 🏡",
        "مدرسه دراسه دوام" to "🏫 📚 📖 ✏️ 🎒 📝 🎓",
        "مسجد صلاه" to "🕌 🕋",
        "كعبه مكه" to "🕋",
        "جوال تلفون اتصال" to "📱 📲 ☎️ 📞",
        "كمبيوتر لابتوب" to "💻 🖥️ ⌨️",
        "كتاب كتب" to "📚 📖 📕 📗 📘 📙",
        "قلم" to "✏️ 🖊️ 🖋️ ✒️ 📝",
        "ساعه وقت" to "⌚ ⏰ ⏱️ ⌛ ⏳ 🕐",
        "فكره لمبه" to "💡",
        "مفتاح" to "🔑 🗝️",
        "قفل" to "🔒 🔓 🔐",
        "رساله" to "✉️ 📩 📨 📧 💌 💬",
        "صح" to "✅ ☑️ ✔️",
        "خطا غلط" to "❌ ❎ ✖️",
        "سوال" to "❓ ❔ ⁉️",
        "تحذير انتباه" to "⚠️ ❗ ‼️ 🚸",
        "ممنوع" to "🚫 ⛔ 🚭 📵",
        "مية" to "💯",
        "دواء مستشفى" to "💊 💉 🏥 🩺 🩹",
        "ملابس" to "👕 👖 👗 👔 🧥 👟",
    )

    private val flagNames = mapOf(
        "🇸🇦" to "السعوديه saudi arabia", "🇦🇪" to "الامارات emirates uae", "🇰🇼" to "الكويت kuwait",
        "🇶🇦" to "قطر qatar", "🇧🇭" to "البحرين bahrain", "🇴🇲" to "عمان oman", "🇾🇪" to "اليمن yemen",
        "🇮🇶" to "العراق iraq", "🇯🇴" to "الاردن jordan", "🇵🇸" to "فلسطين palestine", "🇱🇧" to "لبنان lebanon",
        "🇸🇾" to "سوريا syria", "🇪🇬" to "مصر egypt", "🇸🇩" to "السودان sudan", "🇱🇾" to "ليبيا libya",
        "🇹🇳" to "تونس tunisia", "🇩🇿" to "الجزاير algeria", "🇲🇦" to "المغرب morocco", "🇲🇷" to "موريتانيا mauritania",
        "🇸🇴" to "الصومال somalia", "🇩🇯" to "جيبوتي djibouti", "🇰🇲" to "جزر القمر comoros", "🇹🇷" to "تركيا turkey",
        "🇺🇸" to "امريكا usa united states", "🇬🇧" to "بريطانيا uk united kingdom", "🇫🇷" to "فرنسا france",
        "🇩🇪" to "المانيا germany", "🇮🇹" to "ايطاليا italy", "🇪🇸" to "اسبانيا spain", "🇵🇹" to "البرتغال portugal",
        "🇳🇱" to "هولندا netherlands", "🇧🇪" to "بلجيكا belgium", "🇨🇭" to "سويسرا switzerland", "🇦🇹" to "النمسا austria",
        "🇸🇪" to "السويد sweden", "🇳🇴" to "النرويج norway", "🇩🇰" to "الدنمارك denmark", "🇫🇮" to "فنلندا finland",
        "🇮🇪" to "ايرلندا ireland", "🇷🇺" to "روسيا russia", "🇺🇦" to "اوكرانيا ukraine", "🇵🇱" to "بولندا poland",
        "🇬🇷" to "اليونان greece", "🇨🇦" to "كندا canada", "🇲🇽" to "المكسيك mexico", "🇧🇷" to "البرازيل brazil",
        "🇦🇷" to "الارجنتين argentina", "🇨🇱" to "تشيلي chile", "🇨🇴" to "كولومبيا colombia", "🇵🇪" to "بيرو peru",
        "🇯🇵" to "اليابان japan", "🇰🇷" to "كوريا korea", "🇨🇳" to "الصين china", "🇮🇳" to "الهند india",
        "🇵🇰" to "باكستان pakistan", "🇮🇩" to "اندونيسيا indonesia", "🇲🇾" to "ماليزيا malaysia",
        "🇸🇬" to "سنغافوره singapore", "🇵🇭" to "الفلبين philippines", "🇹🇭" to "تايلند thailand",
        "🇻🇳" to "فيتنام vietnam", "🇦🇺" to "استراليا australia", "🇳🇿" to "نيوزيلندا new zealand",
        "🇿🇦" to "جنوب افريقيا south africa", "🇳🇬" to "نيجيريا nigeria", "🇰🇪" to "كينيا kenya",
        "🇪🇹" to "اثيوبيا ethiopia", "🇸🇳" to "السنغال senegal", "🇮🇷" to "ايران iran", "🇦🇫" to "افغانستان afghanistan",
        "🇧🇩" to "بنغلاديش bangladesh", "🇦🇿" to "اذربيجان azerbaijan", "🇰🇿" to "كازاخستان kazakhstan",
        "🇺🇿" to "اوزبكستان uzbekistan",
    )

    /** Emoji -> its search keywords (normalized). Built on the first search. */
    private var index: List<Pair<String, Set<String>>>? = null

    private fun words(s: String) = normalize(s).split(Regex("[\\s\\-_:,]+")).filter { it.isNotEmpty() }

    private fun buildIndex(): List<Pair<String, Set<String>>> {
        val arabic = HashMap<String, MutableSet<String>>()
        for ((keys, emojis) in arabicWords) for (e in list(emojis)) arabic.getOrPut(baseKey(e)) { HashSet() }.addAll(words(keys))
        val result = ArrayList<Pair<String, Set<String>>>()
        categories.forEachIndexed { ci, c ->
            for (e in c.emojis) {
                val kw = HashSet<String>()
                kw.addAll(words(categoryWords.getOrElse(ci) { "" }))
                arabic[baseKey(e)]?.let { kw.addAll(it) }
                flagNames[e]?.let { kw.addAll(words(it)) }
                val cp = e.codePointAt(0)
                if (cp !in 0x1F1E6..0x1F1FF) runCatching { Character.getName(cp) }.getOrNull()?.let { kw.addAll(words(it)) }
                // Arabic words also match without "ال" (e.g. "السعوديه" or "سعوديه").
                for (w in kw.toList()) if (w.startsWith("ال") && w.length > 3) kw.add(w.substring(2))
                result.add(e to kw)
            }
        }
        return result
    }

    /** Emojis whose keywords start with every word typed. In category order; at most [limit]. */
    fun search(query: String, limit: Int = 60): List<String> {
        val tokens = words(query).map { if (it.startsWith("ال") && it.length > 3) it.substring(2) else it }
        if (tokens.isEmpty()) return emptyList()
        val idx = index ?: buildIndex().also { index = it }
        return idx.asSequence()
            .filter { (_, kw) -> tokens.all { t -> kw.any { it.startsWith(t) } } }
            .map { it.first }
            .distinct()
            .take(limit)
            .toList()
    }
}

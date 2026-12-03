package org.example.app.ui.chat.emoji

/** The categories of the emoji panel, in tab order. */
enum class EmojiCategory { Recent, Smileys, People, Animals, Food, Activities, Travel, Objects, Symbols, Flags }

/**
 * Curated emoji per category: the commonly used ones, no skin tone variants, nothing newer than Unicode 12 (Android 10).
 * [EmojiCatalog.filtered] still drops whatever a device cannot draw.
 */
object EmojiData {
    val byCategory: Map<EmojiCategory, List<String>> = mapOf(
        EmojiCategory.Smileys to "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 ☺\ufe0f 😚 😙 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 🤥 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🤧 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 ☹\ufe0f 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 ☠\ufe0f 💩 🤡 👹 👺 👻 👽 👾 🤖 😺 😸 😹 😻 😼 😽 🙀 😿 😾 🙈 🙉 🙊 💋 💌 💘 💝 💖 💗 💓 💞 💕 💟 ❣\ufe0f 💔 ❤\ufe0f 🧡 💛 💚 💙 💜 🤎 🖤 🤍 💯 💢 💥 💫 💦 💨 💬 💭 💤".split(" "),
        EmojiCategory.People to "👋 🤚 🖐 ✋ 🖖 👌 🤏 ✌\ufe0f 🤞 🤟 🤘 🤙 👈 👉 👆 🖕 👇 ☝\ufe0f 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍\ufe0f 💅 🤳 💪 🦾 🦵 🦶 👂 🦻 👃 🧠 🦷 🦴 👀 👁 👅 👄 👶 🧒 👦 👧 🧑 👱 👨 🧔 👩 🧓 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🧏 🙇 🤦 🤷 👮 💂 👷 🤴 👸 👳 👲 🧕 🤵 👰 🤰 🤱 👼 🎅 🤶 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧞 🧟 💆 💇 🚶 🏃 💃 🕺 👯 🧖 🧘 👫 👬 👭 💏 💑 👪 👨\u200d👩\u200d👧\u200d👦 👩\u200d👩\u200d👦 👨\u200d👨\u200d👧 👣 🗣 👤 👥".split(" "),
        EmojiCategory.Animals to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐽 🐸 🐵 🐒 🐔 🐧 🐦 🐤 🐣 🐥 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🦟 🦗 🕷 🕸 🦂 🐢 🐍 🦎 🦖 🦕 🐙 🦑 🦐 🦞 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦛 🦏 🐪 🐫 🦒 🦘 🐃 🐂 🐄 🐎 🐖 🐏 🐑 🦙 🐐 🦌 🐕 🐩 🐈 🐓 🦃 🦚 🦜 🦢 🕊 🐇 🦝 🦡 🐁 🐀 🐿 🦔 🐉 🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘\ufe0f 🍀 🍃 🍂 🍁 🍄 🌾 💐 🌷 🌹 🥀 🌺 🌸 🌼 🌻 🌞 🌝 🌛 🌜 🌚 🌕 🌙 🌎 ⭐ 🌟 ✨ ⚡ 🔥 🌈 ☀\ufe0f ⛅ ☁\ufe0f 🌧 ⛈ ❄\ufe0f ☃\ufe0f 💧 🌊".split(" "),
        EmojiCategory.Food to "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥬 🥒 🌶 🌽 🥕 🥔 🍠 🥐 🍞 🥖 🥨 🧀 🥚 🍳 🥞 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🥙 🌮 🌯 🥗 🥘 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🍥 🥠 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 🍭 🍬 🍫 🍿 🍩 🍪 🌰 🥜 🍯 🥛 🍼 ☕ 🍵 🥤 🍶 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🍾 🥄 🍴 🍽 🥣 🥡 🥢 🧂".split(" "),
        EmojiCategory.Activities to "⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🏓 🏸 🏒 🏑 🥍 🏏 🥅 ⛳ 🏹 🎣 🥊 🥋 🎽 🛹 🛷 ⛸ 🥌 🎿 ⛷ 🏂 🏋 🤼 🤸 ⛹ 🤺 🤾 🏌 🏇 🏄 🏊 🤽 🚣 🧗 🚵 🚴 🏆 🥇 🥈 🥉 🏅 🎖 🏵 🎗 🎫 🎟 🎪 🤹 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🎲 ♟ 🎯 🎳 🎮 🎰 🧩 🎉 🎊 🎈 🎁 🎀 🎃 🎆 🎇 🧨 🧧 🎐 🎑 🎏".split(" "),
        EmojiCategory.Travel to "🚗 🚕 🚙 🚌 🚎 🏎 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🛴 🚲 🛵 🏍 🚨 🚔 🚍 🚘 🚖 🚡 🚠 🚟 🚃 🚋 🚞 🚝 🚄 🚅 🚈 🚂 🚆 🚇 🚊 🚉 ✈\ufe0f 🛫 🛬 🛩 💺 🛰 🚀 🛸 🚁 🛶 ⛵ 🚤 🛥 🛳 ⛴\ufe0f 🚢 ⚓ ⛽ 🚧 🚦 🚥 🚏 🗺 🗿 🗽 🗼 🏰 🏯 🏟 🎡 🎢 🎠 ⛲ ⛱\ufe0f 🏖 🏝 🏜 🌋 ⛰\ufe0f 🏔 🗻 🏕 ⛺ 🏠 🏡 🏘 🏢 🏣 🏥 🏦 🏨 🏪 🏫 🏬 🏭 ⛪ 🕌 🕍 🌃 🏙 🌄 🌅 🌆 🌇 🌉 🌌 🧳 ⌛ ⏳ ⌚ ⏰ 🕐".split(" "),
        EmojiCategory.Objects to "📱 💻 ⌨\ufe0f 🖥 🖨 🖱 💽 💾 💿 📀 📷 📸 📹 🎥 📞 ☎\ufe0f 📟 📠 📺 📻 🎙 ⏱\ufe0f 🔋 🔌 💡 🔦 🕯 🧯 💸 💵 💴 💶 💷 💰 💳 💎 ⚖\ufe0f 🔧 🔨 ⚒\ufe0f 🛠 ⛏ 🔩 ⚙\ufe0f 🧱 ⛓\ufe0f 🧲 🔫 💣 🔪 🗡 ⚔\ufe0f 🛡 🚬 ⚰\ufe0f 🔮 📿 🧿 💈 ⚗\ufe0f 🔭 🔬 💊 💉 🧬 🦠 🧪 🌡 🧹 🧺 🧻 🚽 🚰 🚿 🛁 🧼 🧽 🧴 🛎 🔑 🗝 🚪 🛋 🛏 🧸 🖼 🛍 🛒 📦 📫 ✉ 📧 📜 📄 📑 📊 📈 📉 📆 📅 📇 📋 📁 📂 📰 📓 📔 📒 📕 📗 📘 📙 📚 📖 🔖 🔗 📎 📐 📏 📌 📍 ✂\ufe0f 🖊 🖋 ✒\ufe0f 🖌 🖍 📝 ✏\ufe0f 🔍 🔎 🔏 🔐 🔒 🔓".split(" "),
        EmojiCategory.Symbols to "✅ ☑\ufe0f ✔\ufe0f ❌ ❎ ➕ ➖ ➗ ✖\ufe0f ♾ ‼\ufe0f ⁉\ufe0f ❓ ❔ ❕ ❗ 〰\ufe0f ©\ufe0f ®\ufe0f ™\ufe0f #\ufe0f\u20e3 *\ufe0f\u20e3 0\ufe0f\u20e3 1\ufe0f\u20e3 2\ufe0f\u20e3 3\ufe0f\u20e3 4\ufe0f\u20e3 5\ufe0f\u20e3 6\ufe0f\u20e3 7\ufe0f\u20e3 8\ufe0f\u20e3 9\ufe0f\u20e3 🔟 🔠 🔡 🔤 🅰 🆎 🅱 🆑 🆒 🆓 ℹ\ufe0f 🆔 🆕 🆖 🆗 🅿 🆘 🆙 🆚 ⚠\ufe0f 🚸 ⛔ 🚫 🚳 🚭 🚯 🚱 🔞 ☢\ufe0f ☣\ufe0f ⬆\ufe0f ➡\ufe0f ⬇\ufe0f ⬅\ufe0f ↗\ufe0f ↘\ufe0f ↙\ufe0f ↖\ufe0f ↕\ufe0f ↔\ufe0f ↩\ufe0f ↪\ufe0f ⤴\ufe0f ⤵\ufe0f 🔃 🔄 🔙 🔚 🔛 🔜 🔝 🛐 ⚛ 🕉 ✡\ufe0f ☸\ufe0f ☯\ufe0f ✝\ufe0f ☦\ufe0f ☪\ufe0f ☮\ufe0f 🕎 🔯 ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ ⛎ 🔀 🔁 🔂 ▶\ufe0f ⏩ ⏭\ufe0f ⏯\ufe0f ◀\ufe0f ⏪ ⏮\ufe0f 🔼 ⏫ 🔽 ⏬ ⏸\ufe0f ⏹\ufe0f ⏺\ufe0f ⏏\ufe0f 🎦 🔅 🔆 📶 📳 📴 ♀\ufe0f ♂\ufe0f ⚕\ufe0f ♻\ufe0f ⚜ 🔱 📛 🔰 ⭕ ♠\ufe0f ♣\ufe0f ♥\ufe0f ♦\ufe0f 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟤 🔶 🔷 🔸 🔹 🔺 🔻 💠 🔘 🔳 🔲 🏁 🚩 🎌 🏴 🏳".split(" "),
        EmojiCategory.Flags to "🇺🇸 🇬🇧 🇨🇦 🇦🇺 🇩🇪 🇫🇷 🇪🇸 🇮🇹 🇵🇹 🇳🇱 🇧🇪 🇨🇭 🇦🇹 🇸🇪 🇳🇴 🇩🇰 🇫🇮 🇮🇪 🇵🇱 🇨🇿 🇭🇺 🇷🇴 🇬🇷 🇹🇷 🇺🇦 🇷🇺 🇮🇳 🇵🇰 🇧🇩 🇱🇰 🇳🇵 🇨🇳 🇯🇵 🇰🇷 🇹🇼 🇭🇰 🇸🇬 🇲🇾 🇹🇭 🇻🇳 🇮🇩 🇵🇭 🇸🇦 🇦🇪 🇶🇦 🇰🇼 🇮🇱 🇮🇷 🇮🇶 🇪🇬 🇿🇦 🇳🇬 🇰🇪 🇬🇭 🇲🇦 🇩🇿 🇹🇳 🇪🇹 🇧🇷 🇦🇷 🇲🇽 🇨🇴 🇨🇱 🇵🇪 🇻🇪 🇨🇺 🇩🇴 🇯🇲 🇳🇿 🇮🇸 🇭🇷 🇷🇸 🇧🇬 🇸🇰 🇸🇮 🇱🇹 🇱🇻 🇪🇪 🇦🇫 🇯🇴 🇱🇧 🇸🇾 🇾🇪 🇴🇲 🇧🇭 🇲🇲 🇰🇭 🇱🇦 🇲🇳 🇰🇿 🇺🇿 🇨🇾 🇲🇹 🇱🇺 🇲🇨 🇺🇳 🇪🇺".split(" "),
    )
}

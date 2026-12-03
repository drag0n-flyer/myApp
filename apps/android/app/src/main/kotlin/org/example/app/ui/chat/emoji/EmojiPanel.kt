package org.example.app.ui.chat.emoji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.example.app.R

private fun EmojiCategory.label(): Int = when (this) {
    EmojiCategory.Recent -> R.string.emoji_recent
    EmojiCategory.Smileys -> R.string.emoji_smileys
    EmojiCategory.People -> R.string.emoji_people
    EmojiCategory.Animals -> R.string.emoji_animals
    EmojiCategory.Food -> R.string.emoji_food
    EmojiCategory.Activities -> R.string.emoji_activities
    EmojiCategory.Travel -> R.string.emoji_travel
    EmojiCategory.Objects -> R.string.emoji_objects
    EmojiCategory.Symbols -> R.string.emoji_symbols
    EmojiCategory.Flags -> R.string.emoji_flags
}

/** The tab picture: a typical emoji of the category (Recent has a clock). */
private fun EmojiCategory.glyph(): String? = when (this) {
    EmojiCategory.Recent -> null
    EmojiCategory.Smileys -> "😀"
    EmojiCategory.People -> "👋"
    EmojiCategory.Animals -> "🐻"
    EmojiCategory.Food -> "🍔"
    EmojiCategory.Activities -> "⚽"
    EmojiCategory.Travel -> "🚗"
    EmojiCategory.Objects -> "💡"
    EmojiCategory.Symbols -> "❤️"
    EmojiCategory.Flags -> "🏁"
}

/**
 * The emoji panel that takes the keyboard's place: category tabs (Recent only once something was used), a grid of
 * emoji, and a backspace key that repeats while held. It fills the height it is given.
 */
@Composable
fun EmojiPanel(
    recent: List<String>,
    onEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    /** The emoji to show; by default those this device can draw. */
    catalog: Map<EmojiCategory, List<String>> = remember { EmojiCatalog.forThisDevice() },
) {
    val tabs = remember(recent.isEmpty()) {
        (if (recent.isEmpty()) emptyList() else listOf(EmojiCategory.Recent)) + EmojiCategory.entries.filter { it in catalog }
    }
    var chosen by rememberSaveable { mutableStateOf(EmojiCategory.Smileys) }
    val selected = if (chosen in tabs) chosen else tabs.firstOrNull() ?: EmojiCategory.Smileys
    val items = if (selected == EmojiCategory.Recent) recent else catalog[selected].orEmpty()
    val panelLabel = stringResource(R.string.emoji_panel)
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).semantics { contentDescription = panelLabel }) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            // Every category shares the row's width; only when a tab would get narrower than 28dp does the row scroll.
            BoxWithConstraints(Modifier.weight(1f)) {
                if (maxWidth / tabs.size >= 28.dp) {
                    Row(Modifier.fillMaxWidth()) {
                        for (tab in tabs) CategoryTab(tab, tab == selected, Modifier.weight(1f)) { chosen = tab }
                    }
                } else {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        for (tab in tabs) CategoryTab(tab, tab == selected, Modifier.width(48.dp)) { chosen = tab }
                    }
                }
            }
            BackspaceKey(onBackspace)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(48.dp),
            modifier = Modifier.fillMaxSize().semantics { testTag = "emoji-grid" },
        ) {
            items(items, key = { it }) { emoji ->
                Box(
                    Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(role = Role.Button) { onEmoji(emoji) },
                    contentAlignment = Alignment.Center,
                ) {
                    // The picture itself is read by the screen reader as the emoji's name.
                    Text(emoji, fontSize = 28.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun CategoryTab(category: EmojiCategory, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(category.label())
    Box(
        modifier.height(48.dp)
            .semantics { contentDescription = label; this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.padding(horizontal = 1.dp).widthIn(max = 40.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(20.dp))
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            val glyph = category.glyph()
            if (glyph == null) {
                Icon(painterResource(R.drawable.ic_schedule), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            } else {
                // Sized in dp so a large font setting does not push the picture out of its tab.
                Text(glyph, fontSize = with(LocalDensity.current) { 20.dp.toSp() }, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Deletes one character cluster per press, and keeps deleting while held. */
@Composable
private fun BackspaceKey(onBackspace: () -> Unit) {
    val label = stringResource(R.string.emoji_backspace)
    val latest by rememberUpdatedState(onBackspace)
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .semantics { contentDescription = label; role = Role.Button; onClick { latest(); true } }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    latest()
                    val repeat = scope.launch {
                        delay(400)
                        while (true) { latest(); delay(60) }
                    }
                    tryAwaitRelease()
                    repeat.cancel()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_backspace), contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.scale(if (rtl) -1f else 1f),
        )
    }
}

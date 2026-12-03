package org.example.app.ui.contacts

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLocale
import org.example.app.R
import org.example.app.core.chats.ChatStore
import org.example.app.ui.usernameText
import org.example.app.ui.Avatar

/**
 * The link the Invite row shares: [sampleInvite] when there is one (sample data), else the person's own contact link
 * (the one behind My QR code), or null while they have no username.
 */
fun inviteLinkFor(sampleInvite: String?, serverHost: String, username: String): String? =
    sampleInvite ?: username.takeIf { it.isNotBlank() }?.let { "https://$serverHost/u/$it" }

/** Invite and Add rows, then contacts in alphabetical sections. Opening a contact opens (or creates) their chat. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    store: ChatStore,
    /** Null hides the invite row (nothing to share yet). */
    inviteUrl: String?,
    onOpenChat: (chatId: String) -> Unit,
    onAddContact: () -> Unit,
    onInvite: (url: String) -> Unit,
    modifier: Modifier = Modifier,
    /** Null hides the New group row. */
    onNewGroup: (() -> Unit)? = null,
) {
    val contacts by store.contacts.collectAsStateWithLifecycle()
    val locale = LocalLocale.current.platformLocale
    val collator = remember(locale) { java.text.Collator.getInstance(locale) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(contacts, query) {
        val q = query.trim()
        if (q.isEmpty()) contacts else contacts.filter { it.displayName.contains(q, ignoreCase = true) || it.username.contains(q.trimStart('@'), ignoreCase = true) }
    }
    val sections = remember(shown, locale) {
        shown.sortedWith(compareBy(collator) { it.displayName }).groupBy { sectionLetter(it.displayName, locale) }
            .toSortedMap(compareBy<String> { it == "#" }.thenComparing(collator))
    }
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    androidx.activity.compose.BackHandler(enabled = searching) { searching = false; query = "" }
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        val focus = remember { FocusRequester() }
                        TextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            placeholder = { Text(stringResource(R.string.contacts_search)) },
                            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                        LaunchedEffect(Unit) { focus.requestFocus() }
                    } else Text(stringResource(R.string.tab_contacts), fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = {
                    if (searching) IconButton(onClick = { searching = false; query = "" }) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (searching) { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.contacts_search_clear)) } }
                    else IconButton(onClick = { searching = true }) { Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.contacts_search)) }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(searching) { listState.scrollToItem(0) }
        LazyColumn(Modifier.padding(padding), state = listState) {
            if (!searching) {
                item {
                    ListItem(
                        modifier = Modifier.clickable(role = Role.Button, onClick = onAddContact),
                        leadingContent = { ActionCircle(R.drawable.ic_person) },
                        headlineContent = { Text(stringResource(R.string.contacts_new), style = MaterialTheme.typography.titleMedium) },
                    )
                }
                if (onNewGroup != null) item {
                    ListItem(
                        modifier = Modifier.clickable(role = Role.Button, onClick = onNewGroup),
                        leadingContent = { ActionCircle(R.drawable.ic_group) },
                        headlineContent = { Text(stringResource(R.string.contacts_new_group), style = MaterialTheme.typography.titleMedium) },
                    )
                }
                if (inviteUrl != null) item {
                    ListItem(
                        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.contacts_invite), role = Role.Button) { onInvite(inviteUrl) },
                        leadingContent = { ActionCircle(R.drawable.ic_share) },
                        headlineContent = { Text(stringResource(R.string.contacts_invite), style = MaterialTheme.typography.titleMedium) },
                    )
                }
            }
            if (sections.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(88.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_contacts), contentDescription = null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text(
                        if (query.isNotBlank()) stringResource(R.string.contacts_no_results, query.trim()) else stringResource(R.string.contacts_empty),
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                }
            }
            for ((letter, people) in sections) {
                item(key = "h-$letter") {
                    Text(letter, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(people, key = { it.id }) { person ->
                    ListItem(
                        modifier = Modifier.clickable(role = Role.Button) { onOpenChat(store.ensureChat(person.id)) },
                        leadingContent = { Avatar(person.displayName, size = 48.dp, colorKey = person.id) },
                        headlineContent = { Text(person.displayName, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
                        supportingContent = if (person.username.isBlank()) null else { { Text(usernameText(person.username)) } },
                    )
                }
            }
            if (contacts.isNotEmpty() && query.isBlank()) item(key = "count") {
                Text(
                    pluralStringResource(R.plurals.contacts_count, contacts.size, contacts.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
        }
    }
}

/**
 * The section a name sorts under: its first letter without accents ("Émile" under "E"), taken by code point so an
 * emoji is never split. Anything that does not start with a letter (emoji, digits, symbols) goes under "#".
 * Only Latin, Greek and Cyrillic are decomposed, so Hangul and kana keep their own first character.
 */
internal fun sectionLetter(name: String, locale: java.util.Locale): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "#"
    val first = trimmed.codePointAt(0)
    if (!Character.isLetter(first)) return "#"
    val script = Character.UnicodeScript.of(first)
    val base = if (script == Character.UnicodeScript.LATIN || script == Character.UnicodeScript.GREEK || script == Character.UnicodeScript.CYRILLIC) {
        val stripped = java.text.Normalizer.normalize(String(Character.toChars(first)), java.text.Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        if (stripped.isEmpty()) first else stripped.codePointAt(0)
    } else first
    return String(Character.toChars(base)).uppercase(locale)
}

/** The round tinted icon of the Invite and Add rows; it matches the size of a contact's photo. */
@Composable
private fun ActionCircle(@androidx.annotation.DrawableRes icon: Int) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
    }
}

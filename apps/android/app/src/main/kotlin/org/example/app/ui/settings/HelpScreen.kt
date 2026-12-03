package org.example.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.example.app.R

/** One help topic: a question and its answer. */
internal data class HelpTopic(val question: Int, val answer: Int)

internal val helpTopics = listOf(
    HelpTopic(R.string.help_data_q, R.string.help_data_a),
    HelpTopic(R.string.help_audio_q, R.string.help_audio_a),
    HelpTopic(R.string.help_lost_q, R.string.help_lost_a),
)

/** Settings > Help: the same three answers as on iPhone and Mac, then the version and server. */
@Composable
fun HelpScreen(version: String, serverHost: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    SettingsPage(stringResource(R.string.settings_help), onBack, modifier) {
        items(helpTopics, key = { it.question }) { topic ->
            Column {
                SectionHeader(stringResource(topic.question))
                Text(stringResource(topic.answer), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
        item { SectionHeader(stringResource(R.string.help_about)) }
        item { ListItem(headlineContent = { Text(stringResource(R.string.help_version)) }, trailingContent = { Text(version) }) }
        item { ListItem(headlineContent = { Text(stringResource(R.string.settings_server)) }, trailingContent = { Text(serverHost) }) }
    }
}

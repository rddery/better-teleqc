package ca.betterteleqc.tv.feature.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.TeleQcPalette
import ca.betterteleqc.tv.core.designsystem.focusMemory
import java.util.Locale

private const val COLUMNS = 7
private val KeySize = 36.dp
private val KeyGap = 3.dp
private val KeyShape = RoundedCornerShape(6.dp)

/** Width of the keyboard: seven keys and the gaps between them. */
internal val KeyboardWidth = KeySize * COLUMNS + KeyGap * (COLUMNS - 1)

/** Longest query the keyboard builds (the typed text has to fit in the field). */
internal const val MAX_QUERY_LENGTH = 24

/** Letters, the French accented capitals, then digits: filled row by row, [COLUMNS] per row. */
internal val SearchKeys: List<String> =
    ('A'..'Z').map(Char::toString) + listOf("É", "È", "Ê", "À", "Ç") + ('0'..'9').map(Char::toString)

internal const val FIRST_KEY = "A"

internal object SearchTestTags {
    const val QUERY = "search_query"
    const val SPACE = "search_key_space"
    const val BACKSPACE = "search_key_backspace"
    const val CLEAR = "search_key_clear"
    const val RESULTS = "search_results"
    const val RETRY = "search_retry"

    fun key(label: String) = "search_key_$label"

    fun result(id: String) = "search_result_$id"
}

internal fun keyMemoryKey(label: String) = "key/$label"

/** The query after pressing [key] (typed lowercase: the catalogue ignores case, the field reads better). */
internal fun appendKey(
    query: String,
    key: String,
): String = if (query.length >= MAX_QUERY_LENGTH) query else query + key.lowercase(Locale.CANADA_FRENCH)

/** A space never leads the query and never doubles. */
internal fun appendSpace(query: String): String =
    if (query.isEmpty() || query.endsWith(" ") || query.length >= MAX_QUERY_LENGTH) query else "$query "

internal fun deleteLast(query: String): String = query.dropLast(1)

/**
 * The on-screen keyboard: the Fire TV system keyboard is clumsy over a TV text field, so letters, accents and
 * digits are plain focusable keys. Returning to the keyboard from the results lands on the key that was left.
 */
@Composable
internal fun SearchKeyboard(
    query: String,
    onQueryChange: (String) -> Unit,
    memory: FocusMemory,
    modifier: Modifier = Modifier,
) {
    Column(modifier.width(KeyboardWidth).focusRestorer(), verticalArrangement = Arrangement.spacedBy(KeyGap)) {
        SearchKeys.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                row.forEach { label ->
                    KeyButton(
                        onClick = { onQueryChange(appendKey(query, label)) },
                        modifier = Modifier.size(KeySize).focusMemory(memory, keyMemoryKey(label)),
                        tag = SearchTestTags.key(label),
                    ) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            ActionKeys(query, onQueryChange, memory)
        }
    }
}

@Composable
private fun RowScope.ActionKeys(
    query: String,
    onQueryChange: (String) -> Unit,
    memory: FocusMemory,
) {
    val backspace = stringResource(R.string.search_backspace_description)
    KeyButton(
        onClick = { onQueryChange(appendSpace(query)) },
        modifier = Modifier.weight(2f).height(KeySize).focusMemory(memory, "key/space"),
        tag = SearchTestTags.SPACE,
    ) {
        Text(stringResource(R.string.search_space), style = MaterialTheme.typography.titleSmall)
    }
    KeyButton(
        onClick = { onQueryChange(deleteLast(query)) },
        modifier =
            Modifier
                .weight(1f)
                .height(KeySize)
                .focusMemory(memory, "key/backspace")
                .semantics { contentDescription = backspace },
        tag = SearchTestTags.BACKSPACE,
    ) {
        Text(stringResource(R.string.search_backspace_symbol), style = MaterialTheme.typography.titleMedium)
    }
    KeyButton(
        onClick = { onQueryChange("") },
        modifier = Modifier.weight(2f).height(KeySize).focusMemory(memory, "key/clear"),
        tag = SearchTestTags.CLEAR,
    ) {
        Text(stringResource(R.string.search_clear), style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun KeyButton(
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = ButtonDefaults.shape(KeyShape),
        scale = ButtonDefaults.scale(focusedScale = KEY_FOCUS_SCALE),
        border =
            ButtonDefaults.border(
                focusedBorder = Border(BorderStroke(2.dp, TeleQcPalette.Focus), shape = KeyShape),
            ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.testTag(tag),
    ) {
        content()
    }
}

private const val KEY_FOCUS_SCALE = 1.1f

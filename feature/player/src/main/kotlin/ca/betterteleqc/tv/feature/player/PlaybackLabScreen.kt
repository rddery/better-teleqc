package ca.betterteleqc.tv.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.TvSafeArea

/** A stream to try, with what it is meant to prove. */
data class LabEntry(
    val label: String,
    val detail: String,
    val route: PlayerRoute,
)

private const val SSAI_AD_CONFIG = "ff956be5-e11d-40d7-adf1-08df7cb81b12"

/** Ids from the 2026-12-08 captures (docs/api/ENDPOINTS.md §1.1, §2.1). VOD only plays from Canada. */
val PlaybackLabEntries =
    listOf(
        LabEntry(
            "Télé-Québec en direct",
            "Direct · DASH + Widevine · 720p",
            PlayerRoute("6406690553112", title = "Télé-Québec en direct", isLive = true),
        ),
        LabEntry(
            "Télé-Québec jeunesse en direct",
            "Direct · DASH + Widevine",
            PlayerRoute("6391090845112", title = "Télé-Québec jeunesse en direct", isLive = true),
        ),
        LabEntry(
            "Épique · S1 Épisode 1",
            "Sur demande · avec publicités SSAI (ad_config_id) · Canada seulement",
            PlayerRoute("ref:100771740", title = "Épique · S1 Épisode 1", adConfigId = SSAI_AD_CONFIG),
        ),
        LabEntry(
            "Épique · S1 Épisode 1 (diagnostic)",
            "Sur demande · requête sans ad_config_id, pour isoler un problème SSAI · Canada seulement",
            PlayerRoute("ref:100771740", title = "Épique · S1 Épisode 1 (diagnostic)"),
        ),
        LabEntry(
            "Le prince des marées (film)",
            "Sur demande · film, avec publicités SSAI · Canada seulement",
            PlayerRoute("ref:100695672", title = "Le prince des marées", adConfigId = SSAI_AD_CONFIG),
        ),
    )

@Composable
fun PlaybackLabScreen(
    onPlay: (PlayerRoute) -> Unit,
    modifier: Modifier = Modifier,
    entries: List<LabEntry> = PlaybackLabEntries,
) {
    val first = remember { FocusRequester() }
    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier.padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.lab_title), style = MaterialTheme.typography.displaySmall)
            Text(stringResource(R.string.lab_subtitle), style = MaterialTheme.typography.bodyLarge)
            LazyColumn(
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(entries, key = { _, entry -> entry.label }) { index, entry ->
                    ListItem(
                        selected = false,
                        onClick = { onPlay(entry.route) },
                        headlineContent = { Text(entry.label) },
                        supportingContent = { Text(entry.detail) },
                        modifier =
                            Modifier
                                .testTag(PlaybackLabTestTags.entry(index))
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier),
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}

object PlaybackLabTestTags {
    fun entry(index: Int) = "lab_entry_$index"
}

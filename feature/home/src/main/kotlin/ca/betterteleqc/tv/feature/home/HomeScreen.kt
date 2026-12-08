package ca.betterteleqc.tv.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.model.CardItem

/** Phase 0 placeholder: proves D-pad focus, theming and the build end to end. */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    items: List<CardItem> = PlaceholderItems,
) {
    val firstCard = remember { FocusRequester() }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(text = "better-teleqc", style = MaterialTheme.typography.displaySmall)
            LazyRow(
                modifier = Modifier.testTag(HomeTestTags.RAIL),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    val focusModifier = if (item == items.first()) Modifier.focusRequester(firstCard) else Modifier
                    Card(
                        onClick = {},
                        modifier =
                            focusModifier
                                .width(240.dp)
                                .aspectRatio(16f / 9f)
                                .testTag(HomeTestTags.card(item.id)),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(text = item.title, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (items.isNotEmpty()) firstCard.requestFocus()
    }
}

object HomeTestTags {
    const val RAIL = "home_rail"

    fun card(id: String) = "home_card_$id"
}

internal val PlaceholderItems =
    listOf(
        CardItem("en-direct", "En direct"),
        CardItem("series", "Séries"),
        CardItem("films", "Films"),
        CardItem("jeunesse", "Jeunesse"),
        CardItem("documentaires", "Documentaires"),
    )

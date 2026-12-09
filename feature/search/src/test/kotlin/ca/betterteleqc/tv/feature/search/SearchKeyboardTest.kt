package ca.betterteleqc.tv.feature.search

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchKeyboardTest {
    @Test
    fun hasLettersAccentsAndDigits() {
        assertThat(SearchKeys).containsAtLeast("A", "Z", "É", "È", "Ê", "À", "Ç", "0", "9")
        assertThat(SearchKeys).hasSize(26 + 5 + 10)
        assertThat(SearchKeys.first()).isEqualTo(FIRST_KEY)
    }

    @Test
    fun keysAreTypedInLowercase() {
        assertThat(appendKey("tél", "É")).isEqualTo("télé")
        assertThat(appendKey("", "A")).isEqualTo("a")
    }

    @Test
    fun spaceNeverLeadsOrDoubles() {
        assertThat(appendSpace("")).isEmpty()
        assertThat(appendSpace("a")).isEqualTo("a ")
        assertThat(appendSpace("a ")).isEqualTo("a ")
    }

    @Test
    fun queryLengthIsCapped() {
        val full = "a".repeat(MAX_QUERY_LENGTH)
        assertThat(appendKey(full, "B")).isEqualTo(full)
        assertThat(appendSpace(full)).isEqualTo(full)
    }

    @Test
    fun backspaceDropsTheLastCharacterAndToleratesEmpty() {
        assertThat(deleteLast("abc")).isEqualTo("ab")
        assertThat(deleteLast("")).isEmpty()
    }
}

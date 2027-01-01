package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionFilterSortTest {
    private fun collection(
        id: String,
        name: String,
        createdAt: Long,
        itemCount: Int,
    ) = CollectionSummary(
        id = id,
        name = name,
        createdAt = createdAt,
        wallpaperIds = (1..itemCount).map { "$id-$it" }.toSet(),
        coverItem = null,
    )

    private val collections = listOf(
        collection("a", "Minimal Dark", createdAt = 100L, itemCount = 2),
        collection("b", "Morning Light", createdAt = 300L, itemCount = 2),
        collection("c", "travel", createdAt = 200L, itemCount = 5),
    )

    @Test
    fun `collection search is case-insensitive and trims whitespace`() {
        assertEquals(
            listOf("a"),
            filterAndSortCollections(collections, "  dark ", CollectionSortOrder.NEWEST).map { it.id },
        )
        assertEquals(
            listOf("c"),
            filterAndSortCollections(collections, "TRAVEL", CollectionSortOrder.NEWEST).map { it.id },
        )
        assertEquals(
            emptyList<String>(),
            filterAndSortCollections(collections, "missing", CollectionSortOrder.NEWEST).map { it.id },
        )
    }

    @Test
    fun `collection sort orders cover newest name and most wallpapers`() {
        assertEquals(
            listOf("b", "c", "a"),
            filterAndSortCollections(collections, "", CollectionSortOrder.NEWEST).map { it.id },
        )
        assertEquals(
            listOf("a", "b", "c"),
            filterAndSortCollections(collections, "", CollectionSortOrder.NAME_AZ).map { it.id },
        )
        assertEquals(
            listOf("c", "b", "a"),
            filterAndSortCollections(collections, "", CollectionSortOrder.MOST_WALLPAPERS).map { it.id },
        )
    }
}

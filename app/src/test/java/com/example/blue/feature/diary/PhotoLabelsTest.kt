package com.example.blue.feature.diary

import com.example.blue.data.local.dao.DiaryPhotoRow
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PhotoLabelsTest {
    private val today = LocalDate.of(2026, 12, 28)
    private fun photo(id: String, daysAgo: Long, tags: String?) =
        DiaryPhotoRow(id, "entry", "diary_images/$id.jpg", today.minusDays(daysAgo), tags)

    @Test fun modelIdsAndCommonSynonyms() {
        assertEquals("天空", PhotoLabels.decode("54").first())
        assertEquals("自拍", PhotoLabels.decode("439").first())
        assertTrue(PhotoLabels.matches(PhotoLabels.decode("54,49"), "天空 晚霞"))
        assertTrue(PhotoLabels.matches(PhotoLabels.decode("118"), "猫咪"))
        assertTrue(PhotoLabels.matches(PhotoLabels.decode("118"), "动物"))
        assertFalse(PhotoLabels.matches(PhotoLabels.decode("66"), "自拍"))
        assertFalse(PhotoLabels.keep(425, .85f))
        assertTrue(PhotoLabels.keep(54, .67f))
    }

    @Test fun coversAreNewestEvenWhenResultsAreOldestFirst() {
        val items = listOf(photo("a", 0, "54,49,54"), photo("b", 1, "54"), photo("c", 2, "439"))
        val results = matchPhotos(items, "", true)
        val sky = results.groups.single { it.name == "天空" }
        assertEquals("a", sky.cover.id)
        assertEquals(2, sky.count)
        assertEquals(listOf("b", "a"), matchPhotos(items, "天空", true).photos.map { it.id })
        assertEquals(listOf("c"), matchPhotos(items, "自拍", false).photos.map { it.id })
    }

    @Test fun unindexedImagesRemainBrowsableWithoutFalseLabels() {
        val rows = listOf(null, "", "!", "999").mapIndexed { i, tag -> photo("$i", 0, tag) }
        assertTrue(matchPhotos(rows, "", false).groups.isEmpty())
        assertEquals(rows, matchPhotos(rows, "", false).photos)
        assertTrue(matchPhotos(rows, "自拍", false).photos.isEmpty())
    }
}

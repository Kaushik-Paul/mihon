package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_HAS_UNREAD
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_READ
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_OUTSIDE_RELEASE_PERIOD
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.source.local.LocalSource
import kotlin.time.Instant

class LibraryUpdateWorkerTest {

    private val allRestrictions = setOf(
        MANGA_NON_COMPLETED,
        MANGA_HAS_UNREAD,
        MANGA_NON_READ,
        MANGA_OUTSIDE_RELEASE_PERIOD,
    )
    private val fetchWindowUpperBound = Instant.fromEpochMilliseconds(1_000L)

    private fun libraryManga(
        source: Long,
        status: Int = SManga.UNKNOWN,
        updateStrategy: UpdateStrategy = UpdateStrategy.ALWAYS_UPDATE,
        totalChapters: Long = 1L,
        readCount: Long = 0L,
        nextUpdate: Instant? = null,
    ) = LibraryManga(
        manga = Manga.create().copy(
            source = source,
            status = status.toLong(),
            updateStrategy = updateStrategy,
            nextUpdate = nextUpdate,
        ),
        categories = emptyList(),
        totalChapters = totalChapters,
        readCount = readCount,
        bookmarkCount = 0L,
        latestUpload = null,
        chapterFetchedAt = null,
        lastRead = null,
    )

    @Test
    fun `never skips local entries for smart update restrictions`() {
        val local = libraryManga(
            source = LocalSource.ID,
            status = SManga.COMPLETED,
            updateStrategy = UpdateStrategy.ONLY_FETCH_ONCE,
            totalChapters = 1L,
            readCount = 0L,
            nextUpdate = Instant.fromEpochMilliseconds(2_000L),
        )

        local.updateSkipReason(allRestrictions, fetchWindowUpperBound) shouldBe null
    }

    @Test
    fun `still skips remote entries matching smart update restrictions`() {
        val completed = libraryManga(
            source = 1L,
            status = SManga.COMPLETED,
            totalChapters = 1L,
            readCount = 1L,
        )
        val unread = libraryManga(
            source = 1L,
            totalChapters = 2L,
            readCount = 1L,
        )
        val unstarted = libraryManga(
            source = 1L,
            totalChapters = 1L,
            readCount = 0L,
        )
        val outsideReleasePeriod = libraryManga(
            source = 1L,
            totalChapters = 1L,
            readCount = 1L,
            nextUpdate = Instant.fromEpochMilliseconds(2_000L),
        )
        val eligible = libraryManga(
            source = 1L,
            totalChapters = 1L,
            readCount = 1L,
            nextUpdate = Instant.fromEpochMilliseconds(500L),
        )

        completed.updateSkipReason(allRestrictions, fetchWindowUpperBound) shouldBe
            MR.strings.skipped_reason_completed
        unread.updateSkipReason(allRestrictions, fetchWindowUpperBound) shouldBe
            MR.strings.skipped_reason_not_caught_up
        unstarted.updateSkipReason(setOf(MANGA_NON_READ), fetchWindowUpperBound) shouldBe
            MR.strings.skipped_reason_not_started
        outsideReleasePeriod.updateSkipReason(allRestrictions, fetchWindowUpperBound) shouldBe
            MR.strings.skipped_reason_not_in_release_period
        eligible.updateSkipReason(allRestrictions, fetchWindowUpperBound) shouldBe null
    }
}

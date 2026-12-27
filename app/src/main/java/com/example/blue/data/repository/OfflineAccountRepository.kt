package com.example.blue.data.repository

import com.example.blue.core.util.AmountUtils
import com.example.blue.data.defaultsFor
import com.example.blue.data.local.dao.AccountDao
import com.example.blue.data.local.dao.ExpenseTopicDao
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.AccountEntryWithCategory
import com.example.blue.model.AccountType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val browseAmountPattern = Regex("""[¥￥]?\s*((?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\.[0-9]{1,2})?|\.[0-9]{1,2})元?""")

internal fun browseKeywordCents(keyword: String): Long? {
    val amount = browseAmountPattern.matchEntire(keyword.trim())?.groupValues?.get(1) ?: return null
    return AmountUtils.parseToCents(amount.replace(",", ""))
}

class OfflineAccountRepository(
    private val accountDao: AccountDao,
    override val topics: ExpenseTopicDao,
) : AccountRepository {
    override fun observeYear(year: Int): Flow<List<AccountEntryWithCategory>> =
        accountDao.observeEntries(
            startDate = LocalDate.of(year, 1, 1),
            endDateExclusive = LocalDate.of(year + 1, 1, 1),
        )

    override fun observeMonth(yearMonth: YearMonth): Flow<List<AccountEntryWithCategory>> =
        accountDao.observeEntries(
            startDate = yearMonth.atDay(1),
            endDateExclusive = yearMonth.plusMonths(1).atDay(1),
        )

    override fun observeEntry(id: String): Flow<AccountEntryWithCategory?> =
        accountDao.observeEntry(id)

    override fun observeEntriesForDate(date: LocalDate): Flow<List<AccountEntryWithCategory>> =
        accountDao.observeEntriesForDate(date)

    override suspend fun countEntries(filter: AccountBrowseFilter): Int {
        validateFilter(filter)
        return accountDao.countEntries(
            startDate = filter.startDate,
            endDateExclusive = filter.endDateExclusive,
            categoryId = filter.categoryId,
            type = filter.type,
            keyword = filter.keyword.trim(),
            keywordCents = browseKeywordCents(filter.keyword),
        )
    }

    override suspend fun reclassifyEntries(
        filter: AccountBrowseFilter,
        targetId: String,
        expectedCount: Int,
        excludedIds: Set<String>,
    ) {
        validateFilter(filter)
        val keyword = filter.keyword.trim()
        accountDao.reclassifyEntries(
            filter.copy(keyword = keyword), browseKeywordCents(keyword), targetId, expectedCount, excludedIds,
        )
    }

    override suspend fun loadEntryPage(
        filter: AccountBrowseFilter,
        sort: AccountBrowseSort,
        limit: Int,
        offset: Int,
    ): List<AccountEntryWithCategory> {
        validateFilter(filter)
        validatePage(limit, offset)
        val keyword = filter.keyword.trim()
        val keywordCents = browseKeywordCents(keyword)
        return when (sort.field) {
            AccountBrowseSortField.TIME -> if (sort.ascending) {
                accountDao.getEntryPageByTimeAscending(
                    filter.startDate,
                    filter.endDateExclusive,
                    filter.categoryId,
                    filter.type,
                    keyword,
                    keywordCents,
                    limit,
                    offset,
                )
            } else {
                accountDao.getEntryPageByTimeDescending(
                    filter.startDate,
                    filter.endDateExclusive,
                    filter.categoryId,
                    filter.type,
                    keyword,
                    keywordCents,
                    limit,
                    offset,
                )
            }
            AccountBrowseSortField.AMOUNT -> if (sort.ascending) {
                accountDao.getEntryPageByAmountAscending(
                    filter.startDate,
                    filter.endDateExclusive,
                    filter.categoryId,
                    filter.type,
                    keyword,
                    keywordCents,
                    limit,
                    offset,
                )
            } else {
                accountDao.getEntryPageByAmountDescending(
                    filter.startDate,
                    filter.endDateExclusive,
                    filter.categoryId,
                    filter.type,
                    keyword,
                    keywordCents,
                    limit,
                    offset,
                )
            }
        }
    }

    override fun observePeriodSummary(startDate: LocalDate?, endDateExclusive: LocalDate?): Flow<AccountPeriodSummary> {
        if (startDate == null && endDateExclusive == null) return accountDao.observeAllTimeSummary()
        return accountDao.observePeriodSummary(requireNotNull(startDate), requireNotNull(endDateExclusive))
    }

    override fun observeYearSummary(year: Int): Flow<AccountPeriodSummary> {
        val (start, end) = yearRange(year)
        return accountDao.observePeriodSummary(start, end)
    }

    override fun observeMonthSummary(yearMonth: YearMonth): Flow<AccountPeriodSummary> =
        accountDao.observePeriodSummary(
            startDate = yearMonth.atDay(1),
            endDateExclusive = yearMonth.plusMonths(1).atDay(1),
        )

    override fun observeMonthlyAggregates(year: Int): Flow<List<AccountMonthlyAggregate>> {
        val (start, end) = yearRange(year)
        return accountDao.observeMonthlyAggregates(start, end)
    }

    override fun observeCategoryAggregates(year: Int): Flow<List<AccountCategoryAggregate>> {
        val (start, end) = yearRange(year)
        return accountDao.observeCategoryAggregates(start, end)
    }

    override fun observeCategories(
        type: AccountType,
        includeInactive: Boolean,
    ): Flow<List<AccountCategoryEntity>> =
        accountDao.observeCategories(type, includeInactive).map { categories ->
            val order = defaultsFor(type).keys
            categories.sortedBy { category ->
                order.indexOf(category.id).takeIf { it >= 0 } ?: Int.MAX_VALUE
            }
        }

    override suspend fun getAllCategories(): List<AccountCategoryEntity> =
        accountDao.getAllCategories()

    override suspend fun saveEntry(entry: AccountEntryEntity) {
        require(entry.amountInCents > 0L) { "金额必须大于 0" }
        require(entry.name.isNotBlank()) { "账目名称不能为空" }
        accountDao.upsertEntry(entry)
    }

    override suspend fun insertPaymentEntry(entry: AccountEntryEntity): Boolean {
        require(entry.amountInCents > 0L && entry.name.isNotBlank())
        return accountDao.insertPaymentEntry(entry) != -1L
    }

    override suspend fun similarPayment(cents: Long, time: java.time.LocalDateTime): Boolean {
        val minute = time.withSecond(0).withNano(0)
        val start = minute.minusMinutes(5)
        val end = minute.plusMinutes(5)
        return accountDao.similarPayment(cents, start.toLocalDate(), end.toLocalDate(), start.toString(), end.toString())
    }

    override suspend fun deleteEntry(id: String) {
        accountDao.deleteEntry(id)
    }

    override suspend fun saveCategory(category: AccountCategoryEntity) {
        require(category.name.isNotBlank()) { "分类名称不能为空" }
        accountDao.upsertCategory(category)
    }

    override suspend fun countCategoryUsage(categoryId: String): Int =
        accountDao.countCategoryUsage(categoryId)

    override suspend fun deleteUnusedCategory(categoryId: String, type: AccountType): Boolean =
        accountDao.deleteUnusedCategory(categoryId, type) == 1

    override suspend fun setCategoryActive(
        id: String,
        isActive: Boolean,
    ) {
        accountDao.setCategoryActive(
            id = id,
            isActive = isActive,
            updatedAt = System.currentTimeMillis(),
        )
    }

    override fun observeCategoryNotices() = accountDao.observeCategoryNotices()

    override suspend fun dismissCategoryNotices(names: List<String>) = accountDao.dismissCategoryNotices(names)

    private fun validateFilter(filter: AccountBrowseFilter) {
        require(
            filter.startDate == null ||
                filter.endDateExclusive == null ||
                filter.startDate < filter.endDateExclusive,
        ) { "结束日期必须晚于开始日期" }
    }

    private fun validatePage(limit: Int, offset: Int) {
        require(limit in 1..MAX_PAGE_SIZE) { "每页数量必须在 1 到 $MAX_PAGE_SIZE 之间" }
        require(offset >= 0) { "分页偏移不能为负数" }
    }

    private fun yearRange(year: Int): Pair<LocalDate, LocalDate> =
        LocalDate.of(year, 1, 1) to LocalDate.of(year + 1, 1, 1)

    private companion object {
        const val MAX_PAGE_SIZE = 100
    }
}

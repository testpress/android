package `in`.testpress.testpress.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import `in`.testpress.testpress.R
import `in`.testpress.testpress.models.pojo.AnnouncementDetailData
import `in`.testpress.testpress.models.pojo.AnnouncementListData
import `in`.testpress.testpress.models.pojo.AnnouncementReadData
import `in`.testpress.testpress.models.pojo.AnnouncementSummary
import `in`.testpress.testpress.repository.AnnouncementApiState
import `in`.testpress.testpress.repository.AnnouncementRepository
import kotlin.math.ceil

class AnnouncementViewModel(
    private val repository: AnnouncementRepository
) : ViewModel() {

    private var studentNo: String = ""
    private var days: Int = AnnouncementRepository.DEFAULT_DAYS
    private var unreadOnly: Boolean = false
    private var pageLength: Int = AnnouncementRepository.DEFAULT_PAGE_LENGTH

    private val _listState = MutableLiveData<AnnouncementApiState<AnnouncementListData>>()
    val listState: LiveData<AnnouncementApiState<AnnouncementListData>> = _listState

    private val _announcements = MutableLiveData<List<AnnouncementSummary>>(emptyList())
    val announcements: LiveData<List<AnnouncementSummary>> = _announcements

    private val _detailState = MutableLiveData<AnnouncementApiState<AnnouncementDetailData>>()
    val detailState: LiveData<AnnouncementApiState<AnnouncementDetailData>> = _detailState

    private val _readState = MutableLiveData<AnnouncementApiState<AnnouncementReadData>>()
    val readState: LiveData<AnnouncementApiState<AnnouncementReadData>> = _readState

    private var currentPageValue = 0
    private var totalPagesValue = 1
    private var requestedPage = 1
    private var isFetchingPage = false
    private var listRequestVersion = 0L

    private val _currentPage = MutableLiveData(1)
    val currentPage: LiveData<Int> = _currentPage

    private val _totalPages = MutableLiveData(1)
    val totalPages: LiveData<Int> = _totalPages

    fun initialize(studentNo: String, length: Int = AnnouncementRepository.DEFAULT_PAGE_LENGTH) {
        val normalizedLength = length.coerceIn(1, AnnouncementRepository.MAX_PAGE_LENGTH)
        if (this.studentNo.isNotBlank() && this.studentNo == studentNo && pageLength == normalizedLength) {
            // Preserve the current page and in-flight request when the Activity is recreated.
            return
        }

        listRequestVersion++
        this.studentNo = studentNo
        pageLength = normalizedLength
        currentPageValue = 0
        totalPagesValue = 1
        requestedPage = 1
        isFetchingPage = false
        _currentPage.value = 1
        _totalPages.value = 1
        fetchPage(1)
    }

    fun setFilters(days: Int = this.days, unreadOnly: Boolean = this.unreadOnly) {
        listRequestVersion++
        this.days = days.coerceAtLeast(0)
        this.unreadOnly = unreadOnly
        currentPageValue = 0
        totalPagesValue = 1
        requestedPage = 1
        isFetchingPage = false
        _currentPage.value = 1
        _totalPages.value = 1
        _announcements.value = emptyList()
        fetchPage(1)
    }

    fun loadNextPage() {
        goToPage(currentPageValue + 1)
    }

    fun loadPreviousPage() {
        goToPage(currentPageValue - 1)
    }

    fun retry() {
        if (studentNo.isNotBlank() && !isFetchingPage) fetchPage(requestedPage)
    }

    fun goToPage(page: Int) {
        if (studentNo.isBlank() || isFetchingPage || page < 1 || page > totalPagesValue || page == currentPageValue) return
        fetchPage(page)
    }

    fun loadAnnouncement(id: String) {
        if (_detailState.value is AnnouncementApiState.Loading) return
        if (studentNo.isBlank()) {
            _detailState.value = AnnouncementApiState.Error(messageRes = R.string.announcement_error_student_missing)
            return
        }
        repository.fetchAnnouncement(studentNo, id) { _detailState.value = it }
    }

    fun markRead(id: String) {
        if (studentNo.isBlank()) {
            _readState.value = AnnouncementApiState.Error(messageRes = R.string.announcement_error_student_missing)
            return
        }
        repository.markAnnouncementRead(studentNo, id) { state ->
            _readState.value = state
            if (state is AnnouncementApiState.Success && state.data.isRead) {
                _announcements.value = _announcements.value.orEmpty().map {
                    if (it.id == id) it.copy(isRead = true) else it
                }
            }
        }
    }

    override fun onCleared() {
        listRequestVersion++
        repository.cancelPendingRequests()
        super.onCleared()
    }

    private fun fetchPage(page: Int) {
        if (studentNo.isBlank()) {
            _listState.value = AnnouncementApiState.Error(messageRes = R.string.announcement_error_student_missing)
            return
        }
        requestedPage = page
        val requestVersion = ++listRequestVersion
        isFetchingPage = true
        repository.fetchAnnouncements(
            studentNo = studentNo,
            page = page,
            length = pageLength,
            days = days,
            unread = unreadOnly
        ) { state ->
            if (requestVersion != listRequestVersion) return@fetchAnnouncements
            isFetchingPage = state is AnnouncementApiState.Loading
            _listState.value = state
            if (state is AnnouncementApiState.Success) {
                currentPageValue = state.data.page.coerceAtLeast(page)
                totalPagesValue = if (state.data.totalPages > 0) {
                    state.data.totalPages.coerceAtLeast(currentPageValue)
                } else if (pageLength > 0) {
                    ceil(state.data.total.toDouble() / pageLength).toInt()
                        .coerceAtLeast(currentPageValue)
                } else {
                    currentPageValue
                }
                _currentPage.value = currentPageValue
                _totalPages.value = totalPagesValue
                _announcements.value = state.data.announcements
            }
        }
    }
}

class AnnouncementViewModelFactory(
    private val repository: AnnouncementRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AnnouncementViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AnnouncementViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

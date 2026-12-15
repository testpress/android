package `in`.testpress.testpress.ui

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import `in`.testpress.testpress.BuildConfig
import `in`.testpress.testpress.R
import `in`.testpress.testpress.TestpressApplication
import `in`.testpress.testpress.models.pojo.AnnouncementDetailData
import `in`.testpress.testpress.models.pojo.AnnouncementSummary
import `in`.testpress.testpress.repository.AnnouncementApiState
import `in`.testpress.testpress.repository.AnnouncementRepository
import `in`.testpress.testpress.ui.adapters.AnnouncementAdapter
import `in`.testpress.testpress.ui.utils.AnnouncementHtmlRenderer
import `in`.testpress.testpress.viewmodel.AnnouncementViewModel
import `in`.testpress.testpress.viewmodel.AnnouncementViewModelFactory
import javax.inject.Inject

class AnnouncementActivity : AppCompatActivity() {

    @Inject
    lateinit var repository: AnnouncementRepository

    private lateinit var viewModel: AnnouncementViewModel
    private lateinit var adapter: AnnouncementAdapter
    private var pageLength = AnnouncementRepository.MAX_PAGE_LENGTH
    private var detailProgressDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TestpressApplication.getAppComponent().inject(this)
        setContentView(R.layout.activity_announcement)
        setupToolbar()

        viewModel = ViewModelProvider(
            this,
            AnnouncementViewModelFactory(repository)
        )[AnnouncementViewModel::class.java]

        adapter = AnnouncementAdapter(::onAnnouncementSelected)
        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.announcement_list).apply {
            layoutManager = LinearLayoutManager(this@AnnouncementActivity)
            adapter = this@AnnouncementActivity.adapter
        }

        setupActions()
        observeViewModel()
        viewModel.initialize(getStudentNo(), pageLength)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onDestroy() {
        detailProgressDialog?.dismiss()
        detailProgressDialog = null
        super.onDestroy()
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar_actionbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.announcement_title)
        }
    }

    private fun setupActions() {
        findViewById<View>(R.id.announcement_retry).setOnClickListener { viewModel.retry() }
        findViewById<View>(R.id.announcement_previous).setOnClickListener { viewModel.loadPreviousPage() }
        findViewById<View>(R.id.announcement_next).setOnClickListener { viewModel.loadNextPage() }
    }

    private fun observeViewModel() {
        viewModel.listState.observe(this) { state ->
            val loading = state is AnnouncementApiState.Loading
            findViewById<View>(R.id.announcement_loading).visibility =
                if (loading) View.VISIBLE else View.GONE

            when (state) {
                is AnnouncementApiState.Error -> {
                    findViewById<View>(R.id.announcement_list).visibility = View.GONE
                    findViewById<View>(R.id.announcement_empty).visibility = View.GONE
                    findViewById<View>(R.id.announcement_pagination).visibility = View.GONE
                    findViewById<View>(R.id.announcement_error_container).visibility = View.VISIBLE
                    findViewById<TextView>(R.id.announcement_error).text = state.getDisplayMessage(this)
                }
                is AnnouncementApiState.Success -> {
                    findViewById<View>(R.id.announcement_error_container).visibility = View.GONE
                    renderAnnouncements()
                }
                AnnouncementApiState.Loading -> {
                    findViewById<View>(R.id.announcement_error_container).visibility = View.GONE
                }
            }
        }

        viewModel.announcements.observe(this) { renderAnnouncements() }
        viewModel.currentPage.observe(this) { updatePagination() }
        viewModel.totalPages.observe(this) { updatePagination() }

        viewModel.detailState.observe(this) { state ->
            when (state) {
                AnnouncementApiState.Loading -> showDetailLoading()
                is AnnouncementApiState.Error -> {
                    detailProgressDialog?.dismiss()
                    detailProgressDialog = null
                    if (!isFinishing) {
                        AlertDialog.Builder(this)
                            .setMessage(state.getDisplayMessage(this))
                            .setPositiveButton(android.R.string.ok, null)
                            .show()
                    }
                }
                is AnnouncementApiState.Success -> {
                    detailProgressDialog?.dismiss()
                    detailProgressDialog = null
                    showAnnouncementDetails(state.data)
                }
            }
        }
    }

    private fun renderAnnouncements() {
        val items = viewModel.announcements.value.orEmpty()
        val isLoaded = viewModel.listState.value is AnnouncementApiState.Success
        val list = findViewById<View>(R.id.announcement_list)
        val empty = findViewById<View>(R.id.announcement_empty)
        if (!isLoaded || viewModel.listState.value is AnnouncementApiState.Error) return

        if (items.isEmpty()) {
            list.visibility = View.GONE
            empty.visibility = View.VISIBLE
        } else {
            list.visibility = View.VISIBLE
            empty.visibility = View.GONE
        }
        adapter.submitPage(items, viewModel.currentPage.value ?: 1, pageLength)
        updatePagination()
    }

    private fun updatePagination() {
        val page = viewModel.currentPage.value ?: 1
        val total = viewModel.totalPages.value ?: 1
        val pagination = findViewById<View>(R.id.announcement_pagination)
        pagination.visibility = if (total > 1) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.announcement_page).text =
            getString(R.string.announcement_page_format, page, total)

        findViewById<View>(R.id.announcement_previous).apply {
            isEnabled = page > 1
            alpha = if (isEnabled) 1f else 0.4f
        }
        findViewById<View>(R.id.announcement_next).apply {
            isEnabled = page < total
            alpha = if (isEnabled) 1f else 0.4f
        }
    }

    private fun onAnnouncementSelected(announcement: AnnouncementSummary) {
        viewModel.loadAnnouncement(announcement.id)
    }

    private fun showDetailLoading() {
        if (detailProgressDialog?.isShowing == true) return
        detailProgressDialog = AlertDialog.Builder(this)
            .setView(android.widget.ProgressBar(this))
            .setCancelable(false)
            .create()
        detailProgressDialog?.show()
    }

    private fun showAnnouncementDetails(detail: AnnouncementDetailData) {
        val content = TextView(this).apply {
            setText(AnnouncementHtmlRenderer.render(detail.htmlMessage))
            setTextColor(getColor(R.color.exam_result_cell_text))
            movementMethod = LinkMovementMethod.getInstance()
            linksClickable = true
            setLinkTextColor(getColor(R.color.primary))
            textSize = 15f
            setPadding(20, 12, 20, 12)
        }
        val scrollView = ScrollView(this).apply { addView(content) }
        val title = detail.subject.orEmpty().ifBlank { getString(R.string.announcement_title) }
        val date = detail.created.orEmpty()
        val message = if (date.isBlank()) title else "$title\n$date"
        AlertDialog.Builder(this)
            .setTitle(message)
            .setView(scrollView)
            .setPositiveButton(R.string.announcement_close, null)
            .show()

        if (!detail.isRead) viewModel.markRead(detail.id)
    }

    private fun getStudentNo(): String {
        return runCatching {
            val accountManager = getSystemService(Context.ACCOUNT_SERVICE) as AccountManager
            val accounts: Array<Account> = accountManager.getAccountsByType(BuildConfig.APPLICATION_ID)
            accounts.firstOrNull()?.name.orEmpty()
        }.getOrDefault("")
    }
}

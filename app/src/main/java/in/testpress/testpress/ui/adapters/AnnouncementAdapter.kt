package `in`.testpress.testpress.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import `in`.testpress.testpress.databinding.ItemAnnouncementRowBinding
import `in`.testpress.testpress.models.pojo.AnnouncementSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class AnnouncementAdapter(
    private val onViewAnnouncement: (AnnouncementSummary) -> Unit
) : ListAdapter<AnnouncementSummary, AnnouncementAdapter.AnnouncementViewHolder>(DIFF_CALLBACK) {

    private var serialNumberOffset = 0

    fun submitPage(items: List<AnnouncementSummary>, page: Int, pageLength: Int) {
        serialNumberOffset = (page - 1).coerceAtLeast(0) * pageLength
        submitList(items)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AnnouncementViewHolder {
        val binding = ItemAnnouncementRowBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return AnnouncementViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AnnouncementViewHolder, position: Int) {
        holder.bind(getItem(position), serialNumberOffset + position + 1)
    }

    inner class AnnouncementViewHolder(
        private val binding: ItemAnnouncementRowBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AnnouncementSummary, serialNumber: Int) {
            binding.announcementSerialNumber.text = serialNumber.toString()
            binding.announcementDate.text = formatDate(item.created)
            binding.announcementSubject.text = item.subject.orEmpty()
            binding.announcementAction.setOnClickListener { onViewAnnouncement(item) }
        }
    }

    private fun formatDate(value: String?): String {
        val created = value.orEmpty()
        val datePart = Regex("^\\d{4}-\\d{2}-\\d{2}").find(created)?.value ?: return created
        return runCatching {
            LocalDate.parse(datePart).format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault()))
        }.getOrDefault(datePart)
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<AnnouncementSummary>() {
            override fun areItemsTheSame(
                oldItem: AnnouncementSummary,
                newItem: AnnouncementSummary
            ): Boolean = oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: AnnouncementSummary,
                newItem: AnnouncementSummary
            ): Boolean = oldItem == newItem
        }
    }
}

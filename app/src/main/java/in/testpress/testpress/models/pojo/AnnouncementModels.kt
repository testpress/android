package `in`.testpress.testpress.models.pojo

import com.google.gson.annotations.SerializedName

data class AnnouncementRequest(
    @SerializedName("studentno") val studentNo: String,
    @SerializedName("page") val page: Int? = null,
    @SerializedName("length") val length: Int? = null,
    @SerializedName("days") val days: Int? = null,
    @SerializedName("unread") val unread: Int? = null,
    @SerializedName("id") val id: String? = null
)

data class AnnouncementListData(
    @SerializedName(value = "data", alternate = ["announcements", "results", "items"])
    val announcements: List<AnnouncementSummary> = emptyList(),
    @SerializedName(value = "total", alternate = ["total_count", "total_announcements"])
    val total: Int = 0,
    @SerializedName(value = "unread", alternate = ["unread_count"])
    val unreadCount: Int = 0,
    @SerializedName(value = "page", alternate = ["current_page"])
    val page: Int = 1,
    @SerializedName(value = "length", alternate = ["limit"])
    val length: Int = 10,
    @SerializedName(value = "pages", alternate = ["total_pages"])
    val totalPages: Int = 0
)

data class AnnouncementSummary(
    @SerializedName("id") val id: String,
    @SerializedName("subject") val subject: String? = null,
    @SerializedName(value = "created", alternate = ["created_at"])
    val created: String? = null,
    @SerializedName(value = "read", alternate = ["is_read"])
    val isRead: Boolean = false
)

data class AnnouncementDetailData(
    @SerializedName("id") val id: String,
    @SerializedName("subject") val subject: String? = null,
    @SerializedName(value = "created", alternate = ["created_at"])
    val created: String? = null,
    @SerializedName(value = "read", alternate = ["is_read"])
    val isRead: Boolean = false,
    /** Raw HTML fragment; callers should render with scripts and remote content disabled. */
    @SerializedName("message") val htmlMessage: String = ""
)

data class AnnouncementReadData(
    @SerializedName("id") val id: String,
    @SerializedName("read") val isRead: Boolean = false
)

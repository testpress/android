package `in`.testpress.testpress.network

import `in`.testpress.testpress.models.pojo.AnnouncementDetailData
import `in`.testpress.testpress.models.pojo.AnnouncementListData
import `in`.testpress.testpress.models.pojo.AnnouncementReadData
import `in`.testpress.testpress.models.pojo.AnnouncementRequest
import `in`.testpress.testpress.models.pojo.PerformanceApiResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

const val ANNOUNCEMENT_API_BASE_URL = "https://admissions.brilliantpala.org/"

/** Brilliant Pala Mobile API endpoints. The API key is applied by the shared OkHttp client. */
interface AnnouncementApiService {

    @POST("mobileapi/announcements")
    fun fetchAnnouncements(
        @Body request: AnnouncementRequest
    ): Call<PerformanceApiResponse<AnnouncementListData>>

    @POST("mobileapi/announcement")
    fun fetchAnnouncement(
        @Body request: AnnouncementRequest
    ): Call<PerformanceApiResponse<AnnouncementDetailData>>

    @POST("mobileapi/announcementread")
    fun markAnnouncementRead(
        @Body request: AnnouncementRequest
    ): Call<PerformanceApiResponse<AnnouncementReadData>>
}

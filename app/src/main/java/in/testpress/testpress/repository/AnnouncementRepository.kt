package `in`.testpress.testpress.repository

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import `in`.testpress.testpress.R
import `in`.testpress.testpress.models.pojo.AnnouncementDetailData
import `in`.testpress.testpress.models.pojo.AnnouncementListData
import `in`.testpress.testpress.models.pojo.AnnouncementReadData
import `in`.testpress.testpress.models.pojo.AnnouncementRequest
import `in`.testpress.testpress.models.pojo.PerformanceApiResponse
import `in`.testpress.testpress.network.AnnouncementApiService
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

sealed class AnnouncementApiState<out T> {
    object Loading : AnnouncementApiState<Nothing>()
    data class Success<T>(val data: T) : AnnouncementApiState<T>()
    data class Error(
        val message: String? = null,
        @get:StringRes val messageRes: Int? = null,
        val httpCode: Int? = null
    ) : AnnouncementApiState<Nothing>() {
        fun getDisplayMessage(context: Context): String =
            messageRes?.let(context::getString) ?: message ?: context.getString(R.string.announcement_error_generic)
    }
}

class AnnouncementRepository(
    private val service: AnnouncementApiService,
    private val apiKey: String
) {
    private val pendingCalls: MutableSet<Call<*>> = ConcurrentHashMap.newKeySet()

    fun fetchAnnouncements(
        studentNo: String,
        page: Int = 1,
        length: Int = DEFAULT_PAGE_LENGTH,
        days: Int = DEFAULT_DAYS,
        unread: Boolean = false,
        onResult: (AnnouncementApiState<AnnouncementListData>) -> Unit
    ) = enqueue(onResult) {
        service.fetchAnnouncements(
            AnnouncementRequest(
                studentNo = studentNo,
                page = page.coerceAtLeast(1),
                length = length.coerceIn(1, MAX_PAGE_LENGTH),
                days = days.coerceAtLeast(0),
                unread = if (unread) 1 else null
            )
        )
    }

    fun fetchAnnouncement(
        studentNo: String,
        id: String,
        onResult: (AnnouncementApiState<AnnouncementDetailData>) -> Unit
    ) = enqueue(onResult) {
        service.fetchAnnouncement(AnnouncementRequest(studentNo = studentNo, id = id))
    }

    fun markAnnouncementRead(
        studentNo: String,
        id: String,
        onResult: (AnnouncementApiState<AnnouncementReadData>) -> Unit
    ) = enqueue(onResult) {
        service.markAnnouncementRead(AnnouncementRequest(studentNo = studentNo, id = id))
    }

    fun cancelPendingRequests() {
        pendingCalls.toList().forEach { it.cancel() }
        pendingCalls.clear()
    }

    private fun <T> enqueue(
        onResult: (AnnouncementApiState<T>) -> Unit,
        requestFactory: () -> Call<PerformanceApiResponse<T>>
    ) {
        if (apiKey.isBlank()) {
            onResult(AnnouncementApiState.Error(messageRes = R.string.announcement_error_missing_api_key))
            return
        }
        onResult(AnnouncementApiState.Loading)
        val call = requestFactory()
        pendingCalls.add(call)
        call.enqueue(object : Callback<PerformanceApiResponse<T>> {
            override fun onResponse(
                call: Call<PerformanceApiResponse<T>>,
                response: Response<PerformanceApiResponse<T>>
            ) {
                pendingCalls.remove(call)
                if (call.isCanceled) return
                val body = response.body()
                when {
                    !response.isSuccessful -> onResult(
                        AnnouncementApiState.Error(
                            messageRes = R.string.announcement_error_server,
                            httpCode = response.code()
                        )
                    )
                    body == null -> onResult(AnnouncementApiState.Error(messageRes = R.string.announcement_error_empty_response))
                    !body.isSuccess -> onResult(
                        AnnouncementApiState.Error(
                            message = body.message,
                            messageRes = if (body.message.isNullOrBlank()) R.string.announcement_error_generic else null,
                            httpCode = response.code()
                        )
                    )
                    body.data == null -> onResult(
                        AnnouncementApiState.Error(
                            messageRes = R.string.announcement_error_missing_data,
                            httpCode = response.code()
                        )
                    )
                    else -> onResult(AnnouncementApiState.Success(body.data))
                }
            }

            override fun onFailure(call: Call<PerformanceApiResponse<T>>, t: Throwable) {
                pendingCalls.remove(call)
                if (call.isCanceled) return
                Log.e(TAG, "Announcement API request failed", t)
                onResult(
                    AnnouncementApiState.Error(
                        messageRes = if (t is IOException) {
                            R.string.announcement_error_network
                        } else {
                            R.string.announcement_error_generic
                        }
                    )
                )
            }
        })
    }

    companion object {
        private const val TAG = "AnnouncementRepository"
        const val DEFAULT_PAGE_LENGTH = 10
        const val MAX_PAGE_LENGTH = 100
        const val DEFAULT_DAYS = 90
    }
}

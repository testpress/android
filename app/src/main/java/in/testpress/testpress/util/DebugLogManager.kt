package `in`.testpress.testpress.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebView
import `in`.testpress.testpress.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.security.Security
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Captures app-wide diagnostics, network activity, non-fatal exceptions, and uncaught crashes
 * into both an in-memory ring buffer and an internal log file for field debugging.
 */
object DebugLogManager {

    private const val TAG = "DebugLogManager"
    private const val LOG_DIR_NAME = "debug_logs"
    private const val LOG_FILE_NAME = "device_debug_log.txt"
    private const val MAX_BUFFER_LINES = 500
    private const val MAX_FILE_BYTES = 512L * 1024L
    private const val CRASH_FLUSH_TIMEOUT_MS = 1500L

    private val lock = Any()
    private val lineBuffer = ArrayDeque<String>(MAX_BUFFER_LINES)
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private val authHeaderRegex = Regex("(?im)^(authorization|cookie|set-cookie)\\s*:\\s*.+$")
    private val jsonSecretRegex = Regex("(?i)(\"(?:password|token|access|refresh|secret|api_key)\"\\s*:\\s*\")([^\"]*)(\")")
    private val querySecretRegex = Regex("(?i)([?&](?:token|password|api_key|secret)=)([^&\\s]+)")

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var initialized = false

    @Volatile
    private var uncaughtHandlerInstalled = false

    fun interface LogFileCallback {
        fun onReady(file: File?)
    }

    @JvmStatic
    fun init(context: Context) {
        val applicationContext = context.applicationContext ?: return
        appContext = applicationContext
        if (initialized) {
            return
        }
        synchronized(lock) {
            if (initialized) {
                return
            }
            initialized = true
        }
        installUncaughtExceptionHandler()
        logEnvironmentSnapshot(applicationContext)
    }

    @JvmStatic
    fun log(tag: String, message: String?) {
        if (message.isNullOrBlank()) {
            return
        }
        val sanitized = redactSensitiveInfo(message)
        val entry = formatEntry("I", tag, sanitized)
        appendEntry(entry)
    }

    @JvmStatic
    fun logError(tag: String, message: String?, throwable: Throwable?) {
        val baseMessage = message?.takeIf { it.isNotBlank() } ?: "Error"
        val details = buildString {
            append(redactSensitiveInfo(baseMessage))
            if (throwable != null) {
                append('\n')
                append(redactSensitiveInfo(formatThrowable(throwable)))
            }
        }
        val entry = formatEntry("E", tag, details)
        appendEntry(entry)
    }

    @JvmStatic
    fun formatThrowable(throwable: Throwable?): String {
        if (throwable == null) {
            return ""
        }
        val stringWriter = StringWriter()
        PrintWriter(stringWriter).use { writer ->
            throwable.printStackTrace(writer)
        }
        return stringWriter.toString().trimEnd()
    }

    @JvmStatic
    fun formatShortSummary(throwable: Throwable?): String {
        if (throwable == null) {
            return ""
        }
        val rootCause = findRootCause(throwable)
        val primary = "${throwable.javaClass.simpleName}: ${throwable.message ?: "No message"}"
        return if (rootCause !== throwable) {
            "$primary\nRoot cause: ${rootCause.javaClass.simpleName}: ${rootCause.message ?: "No message"}"
        } else {
            primary
        }
    }

    @JvmStatic
    fun getLogText(): String {
        synchronized(lock) {
            return lineBuffer.joinToString("\n")
        }
    }

    @JvmStatic
    fun prepareLogFileAsync(context: Context, callback: LogFileCallback) {
        val applicationContext = context.applicationContext ?: run {
            callback.onReady(null)
            return
        }
        appContext = applicationContext
        ioExecutor.execute {
            val file = ensureLogFilePopulated(applicationContext)
            mainHandler.post {
                callback.onReady(file)
            }
        }
    }

    @JvmStatic
    internal fun redactSensitiveInfo(input: String): String {
        var sanitized = authHeaderRegex.replace(input) { match ->
            "${match.groupValues[1]}: [REDACTED]"
        }
        sanitized = jsonSecretRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}[REDACTED]${match.groupValues[3]}"
        }
        sanitized = querySecretRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        return sanitized
    }

    @JvmStatic
    internal fun clearInMemoryLogsForTest() {
        synchronized(lock) {
            lineBuffer.clear()
        }
    }

    private fun findRootCause(throwable: Throwable): Throwable {
        var current: Throwable = throwable
        var depth = 0
        while (current.cause != null && current.cause !== current && depth < 16) {
            current = current.cause ?: break
            depth++
        }
        return current
    }

    private fun formatEntry(level: String, tag: String, message: String): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        return "$timestamp $level/$tag: $message"
    }

    private fun appendEntry(entry: String) {
        synchronized(lock) {
            entry.lines().forEach { line ->
                if (lineBuffer.size >= MAX_BUFFER_LINES) {
                    lineBuffer.removeFirst()
                }
                lineBuffer.addLast(line)
            }
        }
        val context = appContext ?: return
        ioExecutor.execute {
            writeEntryToFile(context, entry)
        }
    }

    private fun installUncaughtExceptionHandler() {
        if (uncaughtHandlerInstalled) {
            return
        }
        synchronized(lock) {
            if (uncaughtHandlerInstalled) {
                return
            }
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val crashEntry = formatEntry(
                        "F",
                        "UncaughtException",
                        "Fatal crash on thread ${thread.name}\n${redactSensitiveInfo(formatThrowable(throwable))}"
                    )
                    synchronized(lock) {
                        crashEntry.lines().forEach { line ->
                            if (lineBuffer.size >= MAX_BUFFER_LINES) {
                                lineBuffer.removeFirst()
                            }
                            lineBuffer.addLast(line)
                        }
                    }
                    val context = appContext
                    if (context != null) {
                        try {
                            ioExecutor.submit {
                                writeEntryToFile(context, crashEntry)
                            }.get(CRASH_FLUSH_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                        } catch (e: Exception) {
                            Log.w(TAG, "Timed out flushing crash log", e)
                        }
                    }
                } finally {
                    previousHandler?.uncaughtException(thread, throwable)
                }
            }
            uncaughtHandlerInstalled = true
        }
    }

    private fun logEnvironmentSnapshot(context: Context) {
        val networkSummary = buildNetworkSummary(context)
        val securityProviders = try {
            Security.getProviders().joinToString(", ") { "${it.name}:${it.version}" }
        } catch (e: Exception) {
            "unavailable (${e.message})"
        }
        val webViewInfo = try {
            val pkg = WebView.getCurrentWebViewPackage()
            if (pkg != null) "${pkg.packageName} (${pkg.versionName})" else "none"
        } catch (e: Exception) {
            "unavailable (${e.message})"
        }
        val securityPatch = Build.VERSION.SECURITY_PATCH

        val banner = buildString {
            append("=== App Diagnostic Session Started ===\n")
            append("App: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n")
            append("BASE_URL=${BuildConfig.BASE_URL}, WHITE_LABELED_HOST_URL=${BuildConfig.WHITE_LABELED_HOST_URL}\n")
            append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), Display=${Build.DISPLAY}\n")
            append("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), SecurityPatch=$securityPatch\n")
            append("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}\n")
            append("Network: $networkSummary\n")
            append("WebView: $webViewInfo\n")
            append("SecurityProviders: $securityProviders")
        }
        log("Diagnostics", banner)
    }

    private fun buildNetworkSummary(context: Context): String {
        return try {
            val connectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return "ConnectivityManager unavailable"
            val activeNetwork = connectivityManager.activeNetwork ?: return "No active network"
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
                ?: return "No network capabilities"
            val transports = mutableListOf<String>()
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) transports.add("WIFI")
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) transports.add("CELLULAR")
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) transports.add("VPN")
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) transports.add("ETHERNET")
            val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            "transports=${transports.joinToString("+")}, internet=$hasInternet, validated=$isValidated"
        } catch (e: Exception) {
            "error reading network (${e.message})"
        }
    }

    private fun resolveLogFile(context: Context): File {
        val dir = File(context.filesDir, LOG_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File(dir, LOG_FILE_NAME)
    }

    private fun writeEntryToFile(context: Context, entry: String) {
        try {
            val file = resolveLogFile(context)
            if (file.exists() && file.length() > MAX_FILE_BYTES) {
                val tailText = file.readText().takeLast((MAX_FILE_BYTES / 2).toInt())
                file.writeText(tailText)
            }
            file.appendText(entry + "\n")
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing debug log", e)
        }
    }

    private fun ensureLogFilePopulated(context: Context): File? {
        return try {
            val file = resolveLogFile(context)
            if (!file.exists() || file.length() == 0L) {
                val buffered = getLogText()
                if (buffered.isNotEmpty()) {
                    file.writeText(buffered + "\n")
                }
            }
            file
        } catch (e: Exception) {
            Log.w(TAG, "Failed preparing debug log file", e)
            null
        }
    }
}

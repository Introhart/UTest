package hart.mart.utest.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request

internal class TileThrottle(private val now: () -> Long = System::currentTimeMillis) {
    @Volatile private var blockedUntil = 0L

    fun isBlocked() = now() < blockedUntil

    @Synchronized
    fun record(status: Int, retryAfter: String?) {
        if (status == 429 || status == 403) {
            blockedUntil = maxOf(blockedUntil, retryDeadline(retryAfter, now()))
        }
    }
}

private fun retryDeadline(header: String?, now: Long): Long {
    val fallback = now + 60_000
    if (header == null) return fallback
    header.toLongOrNull()?.let { return now + TimeUnit.SECONDS.toMillis(it.coerceIn(0, 86_400)) }
    return try {
        ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
        fallback
    }
}

@Singleton
internal class TileSource @Inject constructor(@ApplicationContext context: Context) {
    private val client = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "osm"), 64L * 1024 * 1024))
        .retryOnConnectionFailure(false)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()
    private val downloads = Semaphore(3)
    private val throttle = TileThrottle()

    suspend fun load(z: Int, x: Int, y: Int): Bitmap? {
        val url = "https://tile.openstreetmap.org/$z/$x/$y.png"
        return downloads.withPermit {
            if (throttle.isBlocked()) return@withPermit null
            runInterruptible(Dispatchers.IO) {
                val request = Request.Builder().url(url)
                    .header("User-Agent", "UTestCities/1.0 (Android; hart.mart.utest)")
                    .build()
                try {
                    client.newCall(request).execute().use { response ->
                        throttle.record(response.code, response.header("Retry-After"))
                        if (!response.isSuccessful) return@use null
                        BitmapFactory.decodeStream(response.body.byteStream())
                    }
                } catch (_: IOException) {
                    null
                }
            }
        }
    }
}

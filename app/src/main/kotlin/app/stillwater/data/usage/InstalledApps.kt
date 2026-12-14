package app.stillwater.data.usage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val pkg: String, val label: String)

@Singleton
class InstalledApps @Inject constructor(@ApplicationContext private val context: Context) {
    private val iconCache = HashMap<String, Bitmap?>()

    /** Launchable apps (visible via the manifest <queries> entry), excluding this app, sorted by name. */
    suspend fun launchable(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != context.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    suspend fun icon(pkg: String, sizePx: Int = 96): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(iconCache) { if (iconCache.containsKey(pkg)) return@withContext iconCache[pkg] }
        val bmp = runCatching {
            val d: Drawable = context.packageManager.getApplicationIcon(pkg)
            d.toBitmap(sizePx, sizePx)
        }.getOrNull()
        synchronized(iconCache) { iconCache[pkg] = bmp }
        bmp
    }

    fun label(pkg: String): String = runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}

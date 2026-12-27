package com.calmted.biblebyheart.feedback

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.calmted.biblebyheart.BuildConfig
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.api.ApiHost
import com.calmted.biblebyheart.stats.momentLabel
import java.time.ZoneId

/** The versions a report names, so it can be read against the build it came from. */
object AppVersion {
    /** The app's version name, or "?" when the system does not say. */
    fun of(context: Context): String = try {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        info.versionName ?: "?"
    } catch (e: PackageManager.NameNotFoundException) {
        "?"
    }

    /** The version name with the build's number, type and server, so a report names its build. */
    fun build(context: Context): String =
        ApiHost.buildName(of(context), BuildConfig.VERSION_CODE.toLong(), BuildConfig.BUILD_TYPE, ApiHost.SERVER)

    /** The version with the date and time it was built, as a person reads it. */
    fun line(context: Context): String {
        val builtAt = BuildTime.of(BuildConfig.VERSION_CODE.toLong())
            ?: return context.getString(R.string.settings_version, of(context))
        val built = momentLabel(builtAt, System.currentTimeMillis(), ZoneId.systemDefault(), context.resources.configuration.locales[0])
        return context.getString(R.string.settings_version_built, of(context), built)
    }

    /** Android's release and API level, such as "15 (API 35)". */
    fun android(): String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}

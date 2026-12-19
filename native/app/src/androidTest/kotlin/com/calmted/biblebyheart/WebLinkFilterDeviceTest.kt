package com.calmted.biblebyheart

import android.content.Intent
import android.net.Uri
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which links to the server's site the manifest's link filter takes into the app. */
class WebLinkFilterDeviceTest {
    private val site = "https://staging.biblebyheart.app"

    @Test
    fun theSitesOwnAddressOpensTheApp() {
        listOf("", "/", "/?from=mail", "/#about").forEach { assertEquals("$site$it", true, opensApp("$site$it")) }
    }

    @Test
    fun anyOtherAddressOpensTheAppWhereAndroidHasThePatterns() {
        val patterns = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        listOf("/open", "/open/more", "/about", "/share", "/read").forEach { assertEquals(it, patterns, opensApp(site + it)) }
    }

    @Test
    fun pagesForTheBrowserStayThere() {
        listOf(
            "/admin", "/admin/reports", "/api/version", "/status", "/stats", "/static/privacy-policy.html",
            "/.well-known/assetlinks.json", "/robots.txt",
        ).forEach { assertEquals(it, false, opensApp(site + it)) }
    }

    @Test
    fun otherSitesAndPlainHttpStayInTheBrowser() {
        listOf("https://example.com/", "https://biblebyheart.app.example.com/", "http://staging.biblebyheart.app/")
            .forEach { assertEquals(it, false, opensApp(it)) }
    }

    private fun opensApp(link: String): Boolean {
        val context = DeviceTestRunner.appContext
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
    }
}

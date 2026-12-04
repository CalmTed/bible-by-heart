package com.calmted.biblebyheart

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.os.Bundle
import dalvik.system.DexFile
import org.junit.internal.TextListener
import org.junit.runner.JUnitCore
import java.io.ByteArrayOutputStream
import java.io.PrintStream

/**
 * Runs the device tests with plain JUnit, inside the app's process on a phone or emulator:
 * every class of the test APK under the app's package whose name ends in `Test`. The report is
 * JUnit's text report, ending in `OK (n tests)` or `FAILURES!!!`.
 *
 * Started by `am instrument -w <test package>/com.calmted.biblebyheart.DeviceTestRunner`
 * (`scripts/emulator.ps1 devicetest`).
 */
class DeviceTestRunner : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    /** Runs on the instrumentation's own thread, so the tests never block the main thread. */
    override fun onStart() {
        super.onStart()
        appContext = targetContext
        val output = ByteArrayOutputStream()
        val report = PrintStream(output, true, "UTF-8")
        val classes = testClasses()
        report.println("Device test classes: ${classes.size}")
        val passed = if (classes.isEmpty()) {
            report.println("FAILURES!!! No test classes found.")
            false
        } else {
            val junit = JUnitCore()
            junit.addListener(TextListener(report))
            junit.run(*classes.toTypedArray()).wasSuccessful()
        }
        val results = Bundle()
        results.putString(REPORT_KEY_STREAMRESULT, output.toString("UTF-8"))
        finish(if (passed) Activity.RESULT_OK else Activity.RESULT_CANCELED, results)
    }

    /**
     * Lists the classes of the test APK. `DexFile` is deprecated for loading code, and Android
     * offers nothing else that lists the classes of an APK; here it only reads their names.
     */
    @Suppress("DEPRECATION")
    private fun testClasses(): List<Class<*>> {
        val prefix = javaClass.`package`?.name.orEmpty() + "."
        val loader = javaClass.classLoader
        val dex = DexFile(context.packageCodePath)
        try {
            return dex.entries().toList()
                .filter { it.startsWith(prefix) && it.endsWith("Test") && '$' !in it }
                .sorted()
                .map { Class.forName(it, false, loader) }
        } finally {
            dex.close()
        }
    }

    companion object {
        /** The app's context, for the files a test creates. Set before any test runs. */
        lateinit var appContext: Context
            private set
    }
}

package fr.smith.android.launcher

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vrai service Android : l'accès aux données d'utilisation est donné puis retiré par le test. */
class BatteryUsageTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun access(mode: String) {
        val command = "appops set ${context.packageName} android:get_usage_stats $mode"
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        // Lire jusqu'au bout : la commande est alors terminée.
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    @After fun restore() = access("default")

    @Test fun levelIsReadableButUsageNeedsAccess() {
        access("default")
        val report = BatteryUsage(context).read()
        assertTrue(report.level in 0..100)
        assertNull(report.usage)
    }

    @Test fun usageIsReadOnceAllowedAndLeavesSmithOut() {
        access("allow")
        val usage = BatteryUsage(context).read().usage
        assertNotNull(usage)
        assertTrue(usage!!.none { it.packageName == context.packageName })
        assertTrue(usage.all { it.millis in 0..24 * 60 * 60 * 1000L })
    }
}

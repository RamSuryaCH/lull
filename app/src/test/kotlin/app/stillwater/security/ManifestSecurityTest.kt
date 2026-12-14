package app.stillwater.security

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

/**
 * Guards the security and privacy promises made in docs/security. Each test names the finding or
 * promise it protects, so a failure points at the document that explains why it matters.
 * Unit tests run with the module directory (app/) as the working directory.
 */
class ManifestSecurityTest {
    private val ns = "http://schemas.android.com/apk/res/android"

    private fun xml(path: String): Document {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return f.newDocumentBuilder().parse(File(path))
    }

    private val manifest by lazy { xml("src/main/AndroidManifest.xml") }
    private fun Element.a(name: String): String? = getAttributeNS(ns, name).ifEmpty { null }
    private fun elements(tag: String): List<Element> =
        manifest.getElementsByTagName(tag).let { l -> (0 until l.length).map { l.item(it) as Element } }

    /** PERMISSION_INVENTORY.md: the full list. Adding a permission must update the inventory and this test. */
    @Test fun permissionsMatchTheInventory() {
        val declared = elements("uses-permission").map { it.a("name")!! }.toSet()
        assertEquals(
            setOf(
                "android.permission.PACKAGE_USAGE_STATS",
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.FOREGROUND_SERVICE",
                "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
                "android.permission.POST_NOTIFICATIONS",
                "android.permission.RECEIVE_BOOT_COMPLETED",
                "android.permission.SCHEDULE_EXACT_ALARM",
                "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            ),
            declared,
        )
    }

    /** DATA_PRIVACY.md: no network access at all. */
    @Test fun noNetworkOrBroadPackagePermissions() {
        val declared = elements("uses-permission").map { it.a("name") }
        for (p in listOf("android.permission.INTERNET", "android.permission.QUERY_ALL_PACKAGES", "android.permission.BIND_ACCESSIBILITY_SERVICE", "android.permission.READ_CONTACTS", "android.permission.ACCESS_FINE_LOCATION")) {
            assertFalse("$p must not be requested", p in declared)
        }
    }

    /** DATA_PRIVACY.md: no cloud backup and no device transfer. */
    @Test fun backupIsOff() {
        val app = elements("application").single()
        assertEquals("false", app.a("allowBackup"))
        assertEquals("false", app.a("fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", app.a("dataExtractionRules"))
        assertFalse(app.a("usesCleartextTraffic") == "true")
        assertFalse(app.a("debuggable") == "true")

        val rules = xml("src/main/res/xml/data_extraction_rules.xml")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val s = rules.getElementsByTagName(section).item(0) as Element
            assertEquals("$section must not include anything", 0, s.getElementsByTagName("include").length)
            val excluded = s.getElementsByTagName("exclude").let { l -> (0 until l.length).map { (l.item(it) as Element).getAttribute("domain") } }.toSet()
            assertTrue("$section excludes every domain: $excluded", excluded.containsAll(setOf("root", "file", "database", "sharedpref", "external")))
        }
    }

    /** SECURITY_AUDIT.md, component review: only the launcher and system-bound services are reachable from outside. */
    @Test fun exportedComponentsAreTheLauncherOrSystemProtected() {
        val components = listOf("activity", "service", "receiver", "provider").flatMap { elements(it) }
        for (c in components) assertTrue("${c.a("name")} must set android:exported explicitly", c.a("exported") != null)
        val exported = components.filter { it.a("exported") == "true" }
        val names = exported.map { it.a("name") }.toSet()
        assertEquals(setOf(".MainActivity", ".system.FocusTileService"), names)
        val tile = exported.single { it.a("name") == ".system.FocusTileService" }
        assertEquals("android.permission.BIND_QUICK_SETTINGS_TILE", tile.a("permission"))
    }

    /** LULL-SEC-002: the block screen must not appear over the lock screen. */
    @Test fun blockScreenIsNotShownOverTheLockScreen() {
        val shield = elements("activity").single { it.a("name") == ".system.ShieldActivity" }
        assertFalse(shield.a("showWhenLocked") == "true")
        assertEquals("false", shield.a("exported"))
        assertEquals("", shield.getAttributeNS(ns, "taskAffinity"))
    }

    /** LULL-SEC-003: the Gradle wrapper download is checksum-verified. */
    @Test fun gradleWrapperIsPinnedBySha256() {
        val props = File("../gradle/wrapper/gradle-wrapper.properties").readText()
        assertTrue(Regex("""distributionSha256Sum=[0-9a-f]{64}""").containsMatchIn(props))
        assertTrue(props.contains("distributionUrl=https"))
    }
}

package app.stillwater.security

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Static guardrails over the app's own Kotlin sources (SECURITY_AUDIT.md, secure coding review).
 * They are deliberately simple text checks: cheap, fast, and they fail loudly when a risky API
 * appears so a person reviews it. Comments that mention an API do not count.
 */
class SourceSecurityTest {
    private val sources: List<Pair<String, String>> by lazy {
        File("src/main/kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }
            .map { f -> f.path to f.readLines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }.joinToString("\n") }
            .toList()
    }

    private fun offenders(pattern: Regex) = sources.filter { pattern.containsMatchIn(it.second) }.map { it.first }

    /** Usage history is personal data and must never reach logcat. */
    @Test fun noLogging() {
        val bad = offenders(Regex("""\bLog\.[vdiwe]\(|\bprintln\(|printStackTrace\("""))
        assertTrue("Logging found in $bad", bad.isEmpty())
    }

    /** Every PendingIntent is immutable, so another app cannot fill in its Intent (CWE-927). */
    @Test fun everyPendingIntentIsImmutable() {
        val start = Regex("""PendingIntent\.get(Activity|Broadcast|Service|ForegroundService)\(""")
        fun argsAt(text: String, open: Int): String {
            var depth = 0
            for (i in open until text.length) {
                when (text[i]) { '(' -> depth++; ')' -> if (--depth == 0) return text.substring(open, i + 1) }
            }
            return text.substring(open)
        }
        val calls = sources.flatMap { (path, text) -> start.findAll(text).map { path to argsAt(text, it.range.last) }.toList() }
        assertTrue("expected the app's PendingIntents to be found", calls.size >= 3)
        val bad = calls.filterNot { it.second.contains("FLAG_IMMUTABLE") }.map { "${it.first}: ${it.second.take(80)}" }
        assertTrue("Mutable or unflagged PendingIntent: $bad", bad.isEmpty())
    }

    /** No WebView, JavaScript bridges, dynamic code loading or reflection-based class loading. */
    @Test fun noWebViewOrDynamicCode() {
        val bad = offenders(Regex("""\bWebView\b|addJavascriptInterface|DexClassLoader|PathClassLoader|Class\.forName\("""))
        assertTrue("Risky API found in $bad", bad.isEmpty())
    }

    /** No hand-built SQL with string templates; Room's generated, parameterised queries only (CWE-89). */
    @Test fun noDynamicSql() {
        val bad = sources.flatMap { (path, text) ->
            Regex("""(rawQuery|execSQL|SimpleSQLiteQuery)\(\s*"[^"]*\$""").findAll(text).map { "$path: ${it.value}" }.toList()
        }
        assertTrue("SQL built from variables: $bad", bad.isEmpty())
    }

    /** No network clients sneak in: the app has no INTERNET permission and no network code. */
    @Test fun noNetworkCode() {
        val bad = offenders(Regex("""HttpURLConnection|java\.net\.URL\(|okhttp3|Retrofit|Socket\(|ktor\.client"""))
        assertTrue("Network code found in $bad", bad.isEmpty())
    }

    /** No world-readable files or external storage writes; the only export goes through the system file picker. */
    @Test fun noInsecureFileModes() {
        val bad = offenders(Regex("""MODE_WORLD_(READABLE|WRITEABLE)|getExternalStorage|Environment\.getExternal|createTempFile"""))
        assertTrue("Insecure file handling in $bad", bad.isEmpty())
    }

    /** LULL-SEC-013: starting the monitoring service from the background must never crash the app. */
    @Test fun foregroundServiceStartsAreGuarded() {
        val bad = sources.flatMap { (path, text) ->
            Regex("""startForegroundService\(""").findAll(text).filterNot { m ->
                val before = text.substring(maxOf(0, m.range.first - 200), m.range.first)
                before.contains("try {") || before.contains("runCatching")
            }.map { path }.toList()
        }
        assertTrue("Unguarded startForegroundService in $bad", bad.isEmpty())
    }

    /** LULL-SEC-015: system settings screens are opened through Permissions.open, which can't crash. */
    @Test fun settingsIntentsUseTheSafeOpener() {
        val bad = offenders(Regex("""startActivity\((helper|permissionHelper|permissions)\."""))
        assertTrue("Direct startActivity of a settings intent in $bad", bad.isEmpty())
    }
}

package com.happypuppy.paintpanic

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override PaintPanicTheme.Base",
            stylesV35Xml.contains("PaintPanicTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun androidLauncherUsesPublishedGitHubPagesPrivacyPolicyUrl() {
        val launcherSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/paintpanic/AndroidLauncher.kt",
        ).readText()

        assertTrue(
            "AndroidLauncher must link to published GitHub Pages Privacy Policy",
            launcherSrc.contains("https://guyguy2.github.io/PaintPanic/privacy.html"),
        )
        assertFalse(
            "AndroidLauncher must not link to unowned happypuppyapps.com domain",
            launcherSrc.contains("happypuppyapps.com"),
        )
    }

    @Test
    fun androidLauncherCachesReducedMotionAndAvoidsPerFrameIpc() {
        val launcherSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/paintpanic/AndroidLauncher.kt",
        ).readText()
        val hudSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/paintpanic/ui/PaintHudAndModals.kt",
        ).readText()

        assertTrue(
            "AndroidLauncher must cache reduced motion in a @Volatile field",
            launcherSrc.contains("private var cachedSystemReducedMotion: Boolean"),
        )
        assertTrue(
            "AndroidLauncher must refresh cached reduced motion in onResume()",
            launcherSrc.contains("override fun onResume()"),
        )
        assertFalse(
            "AndroidLauncher must not bind ::readSystemReducedMotion directly to GL render loop",
            launcherSrc.contains("::readSystemReducedMotion"),
        )
        assertFalse(
            "PaintHudAndModals must not re-query systemReducedMotionProvider() directly",
            hudSrc.contains("buildInfo.systemReducedMotionProvider()"),
        )
    }

    @Test
    fun manifestDeclaresGameCategoryAndSmallestScreenSize() {
        val manifestFile = File(resolveAppDir(), "src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml must exist", manifestFile.exists())

        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(manifestFile)

        val androidNs = "http://schemas.android.com/apk/res/android"
        val appEl = doc.getElementsByTagName("application").item(0)
        val appCategory = appEl.attributes.getNamedItemNS(androidNs, "appCategory")?.nodeValue
        assertEquals("application must declare android:appCategory=\"game\"", "game", appCategory)

        val activityEl = doc.getElementsByTagName("activity").item(0)
        val configChanges = activityEl.attributes.getNamedItemNS(androidNs, "configChanges")?.nodeValue.orEmpty()
        val tokens = configChanges.split('|').map { it.trim() }.toSet()
        assertTrue(
            "AndroidLauncher configChanges must include smallestScreenSize (was: $configChanges)",
            "smallestScreenSize" in tokens,
        )
    }

    @Test
    fun hotRenderPathsUseLocaleRootAndAvoidSortedByInFloorBeams() {
        val rendererSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/paintpanic/render/HouseAndEntityRenderer.kt",
        ).readText()
        val hudSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/paintpanic/ui/PaintHudAndModals.kt",
        ).readText()

        assertFalse(
            "HouseAndEntityRenderer must not sort elevators per frame",
            rendererSrc.contains("elevators.sortedBy"),
        )
        assertFalse(
            "PaintHudAndModals must specify Locale.ROOT in String.format calls",
            hudSrc.contains("String.format(\"%"),
        )
        assertTrue(
            "PaintHudAndModals must use Locale.ROOT for HUD formatting",
            hudSrc.contains("String.format(Locale.ROOT,"),
        )
    }
}

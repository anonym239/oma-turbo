package de.omaturbo.app

import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import de.omaturbo.app.data.MediaItem
import de.omaturbo.app.data.MediaKind
import de.omaturbo.app.ui.theme.TurboTheme
import de.omaturbo.core.DuplicateFinder
import de.omaturbo.core.PhotoCandidate
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the main screens to PNG files (docs/screenshots) so the layout can be checked without a phone.
 * Skipped unless started with -Pscreenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private lateinit var vm: CleanupViewModel

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("turbo.screenshots") == "true")
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
        )
        vm = CleanupViewModel(app)
    }

    private fun shoot(name: String, dark: Boolean = false) {
        compose.setContent { TurboTheme(dark = dark) { TurboApp(vm) } }
        compose.waitForIdle()
        val dir = File(System.getProperty("turbo.screenshotDir")!!).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun home() = shoot("1-start")

    @Test
    fun homeDark() = shoot("1-start-dunkel", dark = true)

    @Test
    fun duplicates() {
        fun item(id: Long, size: Long, path: String) = MediaItem(
            id, Uri.parse("content://media/external/images/media/$id"), "IMG_$id.jpg", size,
            1_700_000_000_000, 1_700_000_000_000, 4000, 3000, path, false, "image/jpeg", 0, MediaKind.IMAGE,
        )
        val items = listOf(
            item(1, 3_200_000, "DCIM/Camera/"), item(2, 3_200_000, "Pictures/WhatsApp/"),
            item(3, 2_900_000, "DCIM/Camera/"), item(4, 2_700_000, "DCIM/Camera/"),
        )
        val cands = listOf(
            PhotoCandidate(1, 3_200_000, 4000, 3000, perceptualHash = 1L, sha256 = "a", isCameraFolder = true),
            PhotoCandidate(2, 3_200_000, 4000, 3000, perceptualHash = 1L, sha256 = "a"),
            PhotoCandidate(3, 2_900_000, 4000, 3000, perceptualHash = 0xF0F0L, sharpness = 300.0),
            PhotoCandidate(4, 2_700_000, 4000, 3000, perceptualHash = 0xF0F1L, sharpness = 100.0),
        )
        val groups = DuplicateFinder.findGroups(cands)
        vm.showExampleDuplicates(
            DupState.Done(groups, items.associateBy { it.id }, 230),
            groups.flatMap { it.preselectedIds }.toSet(),
            Step.DUPLICATES.ordinal,
        )
        shoot("2-doppelte-fotos")
    }

    @Test
    fun chrome() {
        vm.showScreen(Screen.Wizard(Step.CHROME.ordinal))
        shoot("3-chrome-anleitung")
    }

    @Test
    fun cache() {
        vm.showScreen(Screen.Wizard(Step.CACHE.ordinal))
        shoot("4-cache")
    }

    @Test
    fun restart() {
        vm.showScreen(Screen.Wizard(Step.TIP_RESTART.ordinal))
        shoot("5-neustart")
    }

    @Test
    fun result() {
        vm.showScreen(Screen.Result)
        shoot("6-ergebnis")
    }
}

package dev.androne.aurabox

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import java.io.File

/** Leaves a picture in `app/build/outputs/captures`. */
fun SemanticsNodeInteraction.capture(name: String) {
    val file = File("build/outputs/captures/$name.png")
    file.parentFile?.mkdirs()
    val picture = captureToImage().asAndroidBitmap()
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

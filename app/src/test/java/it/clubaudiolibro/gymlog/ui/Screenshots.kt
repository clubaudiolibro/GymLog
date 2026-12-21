package it.clubaudiolibro.gymlog.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import java.io.File

/** Salva un'immagine della schermata se la variabile d'ambiente SHOT_DIR è impostata (solo per lo sviluppo). */
fun ComposeContentTestRule.shot(name: String) {
    val dir = System.getenv("SHOT_DIR") ?: return
    waitForIdle()
    val bmp = onRoot().captureToImage().asAndroidBitmap()
    File(dir).mkdirs()
    File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

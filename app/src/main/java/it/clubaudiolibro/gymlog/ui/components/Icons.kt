package it.clubaudiolibro.gymlog.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Icone lineari (tratto 2, estremi arrotondati), disegnate su una griglia 24×24. */
object TkIcons {
    private fun line(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (p in paths) {
                addPath(
                    pathData = addPathNodes(p), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Calendar = line("calendar", "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M16 2v4", "M8 2v4", "M3 10h18")
    val List = line("list", "M8 6h13", "M8 12h13", "M8 18h13", "M3 6h.01", "M3 12h.01", "M3 18h.01")
    val Dumbbell = line("dumbbell", "M6 7v10", "M3 10v4", "M18 7v10", "M21 10v4", "M6 12h12")
    val Bars = line("bars", "M6 20V11", "M12 20V4", "M18 20v-6")
    val More = line("more", "M5 12h.01", "M12 12h.01", "M19 12h.01")
    val Timer = line("timer", "M10 2h4", "M12 14l3-3", "M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0")
    val Plus = line("plus", "M12 5v14", "M5 12h14")
    val Minus = line("minus", "M5 12h14")
    val Check = line("check", "M5 12.5l4.5 4.5L19 7.5")
    val ChevronLeft = line("chevronLeft", "M15 18l-6-6 6-6")
    val ChevronRight = line("chevronRight", "M9 18l6-6-6-6")
    val ChevronDown = line("chevronDown", "M6 9l6 6 6-6")
    val Close = line("close", "M18 6L6 18", "M6 6l12 12")
    val Trash = line("trash", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2", "M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6", "M10 11v6", "M14 11v6")
    val Edit = line("edit", "M12 20h9", "M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4z")
    val Copy = line("copy", "M9 9h11a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V10a1 1 0 0 1 1-1z", "M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1")
    val Play = line("play", "M7 4l13 8-13 8z")
    val Restore = line("restore", "M1 4v6h6", "M3.5 15a9 9 0 1 0 2.1-9.4L1 10")
    val Folder = line("folder", "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z")
    val Search = line("search", "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M21 21l-4.35-4.35")
    val Scale = line("scale", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M7.5 9a6.5 6.5 0 0 1 9 0", "M12 9l2-2")
    val Download = line("download", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M7 10l5 5 5-5", "M12 15V3")
    val Sliders = line("sliders", "M4 21v-7", "M4 10V3", "M12 21v-9", "M12 8V3", "M20 21v-5", "M20 12V3", "M1 14h6", "M9 8h6", "M17 16h6")
    val Grip = line("grip", "M7 7h10", "M7 12h10", "M7 17h10")
    val External = line("external", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6", "M15 3h6v6", "M10 14L21 3")
    val Alert = line("alert", "M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z", "M12 9v4", "M12 17h.01")
    val Tag = line("tag", "M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L2 12V2h10l8.6 8.6a2 2 0 0 1 0 2.8z", "M7 7h.01")
    val Info = line("info", "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z", "M12 16v-4", "M12 8h.01")

    /** Stella piena (le stelline si colorano di pieno). */
    val Star: ImageVector = ImageVector.Builder("star", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = addPathNodes("M12 2.5l2.94 6.1 6.56.9-4.8 4.6 1.2 6.6L12 17.5l-5.9 3.2 1.2-6.6-4.8-4.6 6.56-.9z"),
            fill = SolidColor(Color.Black),
        )
    }.build()
}

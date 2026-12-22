package com.kartikey.ares.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The app's icons, drawn on a 24x24 grid. Use them with Icon(..., tint = ...). */
object AresIcons {
    val Dumbbell: ImageVector = filled("Dumbbell", "M2.5,9h0.6a1,1 0 0 1 1,1v4a1,1 0 0 1 -1,1h-0.6a1,1 0 0 1 -1,-1v-4a1,1 0 0 1 1,-1Z M5.8,6.5h0.6a1.2,1.2 0 0 1 1.2,1.2v8.6a1.2,1.2 0 0 1 -1.2,1.2h-0.6a1.2,1.2 0 0 1 -1.2,-1.2v-8.6a1.2,1.2 0 0 1 1.2,-1.2Z M17.6,6.5h0.6a1.2,1.2 0 0 1 1.2,1.2v8.6a1.2,1.2 0 0 1 -1.2,1.2h-0.6a1.2,1.2 0 0 1 -1.2,-1.2v-8.6a1.2,1.2 0 0 1 1.2,-1.2Z M20.9,9h0.6a1,1 0 0 1 1,1v4a1,1 0 0 1 -1,1h-0.6a1,1 0 0 1 -1,-1v-4a1,1 0 0 1 1,-1Z M7.6,10.8h8.8a0.6,0.6 0 0 1 0.6,0.6v1.2a0.6,0.6 0 0 1 -0.6,0.6h-8.8a0.6,0.6 0 0 1 -0.6,-0.6v-1.2a0.6,0.6 0 0 1 0.6,-0.6Z")
    val Settings: ImageVector = filled("Settings", "M19.11,9.05 L22.11,10.03 L22.11,13.97 L19.11,14.95 L20.54,17.76 L17.76,20.54 L14.95,19.11 L13.97,22.11 L10.03,22.11 L9.05,19.11 L6.24,20.54 L3.46,17.76 L4.89,14.95 L1.89,13.97 L1.89,10.03 L4.89,9.05 L3.46,6.24 L6.24,3.46 L9.05,4.89 L10.03,1.89 L13.97,1.89 L14.95,4.89 L17.76,3.46 L20.54,6.24 Z M15.4,12 A3.4,3.4 0 1 0 8.6,12 A3.4,3.4 0 1 0 15.4,12 Z")
    val Progress: ImageVector = filled("Progress", "M4.9,12h1.2a1.4,1.4 0 0 1 1.4,1.4v5.7a1.4,1.4 0 0 1 -1.4,1.4h-1.2a1.4,1.4 0 0 1 -1.4,-1.4v-5.7a1.4,1.4 0 0 1 1.4,-1.4Z M11.4,7.5h1.2a1.4,1.4 0 0 1 1.4,1.4v10.2a1.4,1.4 0 0 1 -1.4,1.4h-1.2a1.4,1.4 0 0 1 -1.4,-1.4v-10.2a1.4,1.4 0 0 1 1.4,-1.4Z M17.9,3.5h1.2a1.4,1.4 0 0 1 1.4,1.4v14.2a1.4,1.4 0 0 1 -1.4,1.4h-1.2a1.4,1.4 0 0 1 -1.4,-1.4v-14.2a1.4,1.4 0 0 1 1.4,-1.4Z")
    val Flame: ImageVector = filled("Flame", "M12.6,2.2C13.3,5.4 11.7,7.4 10,9.2 8.2,11.1 6.4,13 6.4,15.8A5.6,5.6 0 0 0 17.6,15.8C17.6,13.3 16.5,11.4 15.2,10 14.9,11.7 14,12.9 12.6,13.5 13.3,9.6 13.6,5.9 12.6,2.2Z")
    val Check: ImageVector = stroked("Check", "M5,12.5L9.6,17L19,7.5")
    val ChevronLeft: ImageVector = stroked("ChevronLeft", "M14.5,5.5L8,12L14.5,18.5")
    val ChevronRight: ImageVector = stroked("ChevronRight", "M9.5,5.5L16,12L9.5,18.5")
    val Clock: ImageVector = stroked("Clock", "M12,3.5A8.5,8.5 0 1 1 11.99,3.5Z M12,7.5V12L15,14")
    val Timer: ImageVector = stroked("Timer", "M12,5.5A7.5,7.5 0 1 1 11.99,5.5Z M12,9V13 M9.5,2.5H14.5")
    val Plus: ImageVector = stroked("Plus", "M12,5V19 M5,12H19")
    val Pencil: ImageVector = stroked("Pencil", "M4.5,19.5L5.2,15.6L15.6,5.2a2.1,2.1 0 0 1 3,0l0.2,0.2a2.1,2.1 0 0 1 0,3L8.4,18.8Z M13.6,7.2L16.8,10.4")
    val Phone: ImageVector = stroked("Phone", "M9,2.5h6a2.5,2.5 0 0 1 2.5,2.5v14a2.5,2.5 0 0 1 -2.5,2.5h-6a2.5,2.5 0 0 1 -2.5,-2.5v-14a2.5,2.5 0 0 1 2.5,-2.5Z M10.5,18.5H13.5")

    /** The Ares mark from the app icon (res/drawable/ic_launcher_foreground.xml). */
    val Mark: ImageVector = ImageVector.Builder("Mark", 108.dp, 108.dp, 108f, 108f)
        .addGroup(pivotX = 54f, pivotY = 54f, scaleX = 0.9f, scaleY = 0.9f)
        .addPath(addPathNodes("M54,29 L76,77 L64.5,77 L54,54.09 L43.5,77 L32,77 Z M31.75,59.25 h44.5 a2.75,2.75 0 0 1 2.75,2.75 v0 a2.75,2.75 0 0 1 -2.75,2.75 h-44.5 a2.75,2.75 0 0 1 -2.75,-2.75 v-0 a2.75,2.75 0 0 1 2.75,-2.75 Z M27.5,52 h1.5 a2,2 0 0 1 2,2 v16 a2,2 0 0 1 -2,2 h-1.5 a2,2 0 0 1 -2,-2 v-16 a2,2 0 0 1 2,-2 Z M79,52 h1.5 a2,2 0 0 1 2,2 v16 a2,2 0 0 1 -2,2 h-1.5 a2,2 0 0 1 -2,-2 v-16 a2,2 0 0 1 2,-2 Z M23.3,55.5 h0.9 a1.8,1.8 0 0 1 1.8,1.8 v9.4 a1.8,1.8 0 0 1 -1.8,1.8 h-0.9 a1.8,1.8 0 0 1 -1.8,-1.8 v-9.4 a1.8,1.8 0 0 1 1.8,-1.8 Z M83.8,55.5 h0.9 a1.8,1.8 0 0 1 1.8,1.8 v9.4 a1.8,1.8 0 0 1 -1.8,1.8 h-0.9 a1.8,1.8 0 0 1 -1.8,-1.8 v-9.4 a1.8,1.8 0 0 1 1.8,-1.8 Z"), fill = SolidColor(Color.Black))
        .clearGroup()
        .build()

    private fun filled(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.Black))
        .build()

    private fun stroked(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
}

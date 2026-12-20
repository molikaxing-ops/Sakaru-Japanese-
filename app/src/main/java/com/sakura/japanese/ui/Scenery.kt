package com.sakura.japanese.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.R

/**
 * A scenery theme. [art] is null for the original look. [focus] picks the part of the portrait
 * artwork shown in a wide banner: -1 is the top, 1 is the bottom.
 */
data class Scenery(val id: String, val title: String, @DrawableRes val art: Int?, val focus: Float)

val sceneries = listOf(
    Scenery("classic", "Classic Sakura (default)", null, 0f),
    Scenery("sakura", "Sakura trees", R.drawable.scene_sakura, 0.45f),
    Scenery("fuji", "Mount Fuji", R.drawable.scene_fuji, 0.16f),
    Scenery("street", "Traditional street", R.drawable.scene_street, 0.29f),
    Scenery("kyoto", "Kyoto temples and shrines", R.drawable.scene_kyoto, 0.43f),
    Scenery("garden", "Japanese garden", R.drawable.scene_garden, 0.60f),
    Scenery("torii", "Torii gate", R.drawable.scene_torii, 0.44f),
    Scenery("houses", "Traditional houses", R.drawable.scene_houses, 0.54f),
    Scenery("tokyo", "Tokyo at night", R.drawable.scene_tokyo, 0.41f),
    Scenery("countryside", "Countryside", R.drawable.scene_countryside, 0.49f),
    Scenery("bamboo", "Bamboo forest", R.drawable.scene_bamboo, 0.82f),
    // Seasonal themes (Phase 2)
    Scenery("spring", "Spring 春: cherry blossoms", R.drawable.scene_spring, 0.50f),
    Scenery("summer", "Summer 夏: festival and fireworks", R.drawable.scene_summer, 0.15f),
    Scenery("autumn", "Autumn 秋: maple leaves in Kyoto", R.drawable.scene_autumn, 0.20f),
    Scenery("winter", "Winter 冬: snowy Fuji and village", R.drawable.scene_winter, 0.30f),
)

fun sceneryById(id: String): Scenery = sceneries.firstOrNull { it.id == id } ?: sceneries.first()

/** Full-screen artwork under a wash of the page colour, so text stays readable. */
@Composable
fun SceneryBackground(@DrawableRes art: Int, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.background
    Box(modifier) {
        Image(
            painterResource(art),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.BottomCenter,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to base.copy(alpha = 0.86f),
                    0.5f to base.copy(alpha = 0.72f),
                    1f to base.copy(alpha = 0.52f),
                ),
            ),
        )
    }
}

/** The banner for a theme. The default theme keeps the original animated banner. */
@Composable
fun SceneryBanner(scenery: Scenery) {
    val art = scenery.art
    if (art == null) {
        SakuraBanner()
    } else {
        Image(
            painterResource(art),
            contentDescription = scenery.title,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, scenery.focus),
            modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(24.dp)),
        )
    }
}

@Composable
fun ThemeScreen(app: AppServices, nav: Nav) {
    Page("Scenery theme", onBack = { nav.back() }) {
        item { Text("Scenery changes the banner and background. Light and dark mode still work as before.") }
        sceneries.forEach { scenery ->
            item {
                Card(
                    onClick = { app.extras.chooseScenery(scenery.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                ) {
                    SceneryBanner(scenery)
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(scenery.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (app.extras.scenery == scenery.id) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

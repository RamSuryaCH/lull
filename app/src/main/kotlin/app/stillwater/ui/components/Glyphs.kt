package app.stillwater.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Icons a person can attach to a schedule or focus group. One family of outlined symbols in a single
 * weight, instead of emoji, so every icon in the app shares a visual language.
 */
object Glyphs {
    val all: List<Pair<String, ImageVector>> = listOf(
        "moon" to Icons.Outlined.Bedtime, "sun" to Icons.Outlined.WbSunny, "work" to Icons.Outlined.Work,
        "dining" to Icons.Outlined.Restaurant, "book" to Icons.Outlined.MenuBook, "run" to Icons.Outlined.DirectionsRun,
        "people" to Icons.Outlined.Groups, "game" to Icons.Outlined.SportsEsports, "chat" to Icons.Outlined.ChatBubbleOutline,
        "tv" to Icons.Outlined.Tv, "bag" to Icons.Outlined.ShoppingBag, "news" to Icons.Outlined.Newspaper,
        "music" to Icons.Outlined.MusicNote, "phone" to Icons.Outlined.PhoneIphone, "bolt" to Icons.Outlined.Bolt, "leaf" to Icons.Outlined.Eco,
    )
    private val byKey = all.toMap()
    const val DEFAULT = "phone"
    fun of(key: String): ImageVector = byKey[key] ?: byKey.getValue(DEFAULT)
}

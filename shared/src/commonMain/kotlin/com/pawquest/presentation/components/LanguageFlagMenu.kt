package com.pawquest.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pawquest.localization.AppLanguage
import com.pawquest.localization.AppLocale
import com.pawquest.localization.tr
import com.pawquest.presentation.icons.PawQuestIcons
import com.pawquest.presentation.theme.PawQuestTheme

/**
 * Compact language switch for the sign-in screen: the current flag + language code in a pill; tapping it
 * drops down both languages by flag and native name. The code and spoken label keep it usable without
 * relying on the flag alone.
 */
@Composable
fun LanguageFlagMenu(modifier: Modifier = Modifier) {
    val colors = PawQuestTheme.colors
    var open by remember { mutableStateOf(false) }
    val current = AppLocale.language
    val label = tr("Language") + ": " + current.nativeName
    Box(modifier) {
        Surface(onClick = { open = true }, shape = PawQuestTheme.shapes.pill, color = colors.surface,
            border = BorderStroke(if (open) 1.5.dp else 1.dp, if (open) colors.primary else colors.borderLight),
            shadowElevation = 1.dp,
            modifier = Modifier.heightIn(min = 44.dp).semantics {
                contentDescription = label; stateDescription = if (open) "expanded" else "collapsed"
            }) {
            Row(Modifier.padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Flag(current)
                Text(current.tag.uppercase(), style = PawQuestTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary)
                Icon(if (open) ChevronUp else ChevronDown, null, Modifier.size(14.dp), tint = colors.textSecondary)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(18.dp),
            containerColor = colors.surface, border = BorderStroke(1.dp, colors.borderLight)) {
            listOf(AppLanguage.VIETNAMESE, AppLanguage.ENGLISH).forEach { language ->
                val selected = language == current
                DropdownMenuItem(
                    text = {
                        Text(language.nativeName, style = PawQuestTheme.typography.titleMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold), color = colors.textPrimary)
                    },
                    leadingIcon = { Flag(language) },
                    trailingIcon = if (selected) {{ Icon(PawQuestIcons.Checkmark, null, Modifier.size(18.dp), tint = colors.primaryDark) }} else null,
                    onClick = { open = false; AppLocale.select(language) },
                    modifier = Modifier.width(220.dp).heightIn(min = 48.dp).padding(horizontal = 6.dp).clip(RoundedCornerShape(12.dp))
                        .semantics { this.selected = selected; role = Role.RadioButton },
                )
            }
        }
    }
}

@Composable
private fun Flag(language: AppLanguage) {
    Image(if (language == AppLanguage.VIETNAMESE) VietnamFlag else UsFlag, null,
        Modifier.size(width = 26.dp, height = 18.dp).clip(RoundedCornerShape(3.dp)))
}

private fun ImageVector.Builder.fill(color: Long, d: String) = addPath(addPathNodes(d), fill = SolidColor(Color(color)))

private val VietnamFlag: ImageVector by lazy {
    ImageVector.Builder("VietnamFlag", 30.dp, 20.dp, 30f, 20f)
        .fill(0xFFDA251D, "M0 0h30v20H0z")
        .fill(0xFFFFCD00, "M15 4l1.76 5.42h5.71l-4.62 3.35 1.76 5.43L15 14.85l-4.61 3.35 1.76-5.43-4.62-3.35h5.71z")
        .build()
}

private val UsFlag: ImageVector by lazy {
    val b = ImageVector.Builder("UsFlag", 30.dp, 20.dp, 30f, 20f).fill(0xFFFFFFFF, "M0 0h30v20H0z")
    for (i in 0 until 7) { val y = i * 20f / 6.5f; b.fill(0xFFB22234, "M0 ${y}h30v1.54H0z") }
    b.fill(0xFF3C3B6E, "M0 0h13v10.77H0z")
    listOf(2.5f to 2.2f, 6.5f to 2.2f, 10.5f to 2.2f, 4.5f to 5.4f, 8.5f to 5.4f, 2.5f to 8.6f, 6.5f to 8.6f, 10.5f to 8.6f)
        .forEach { (x, y) -> b.fill(0xFFFFFFFF, "M${x - .7f} ${y}a.7 .7 0 1 0 1.4 0a.7 .7 0 1 0 -1.4 0z") }
    b.build()
}

private fun chevron(name: String, d: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 2.5f,
        strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
        strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round).build()

private val ChevronDown by lazy { chevron("ChevronDown", "M6 9l6 6 6-6") }
private val ChevronUp by lazy { chevron("ChevronUp", "M6 15l6-6 6 6") }

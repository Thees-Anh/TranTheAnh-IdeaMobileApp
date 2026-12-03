package com.pawquest.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import com.pawquest.presentation.icons.PawQuestIcons
import com.pawquest.resources.Res
import com.pawquest.resources.pet_mochi
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pawquest.domain.telemetry.NoOpTelemetry
import com.pawquest.domain.telemetry.Telemetry
import com.pawquest.localization.tr
import com.pawquest.presentation.theme.PawQuestTheme

/** Crash reporting for the composition (screen context and the Settings switch). */
val LocalTelemetry=staticCompositionLocalOf<Telemetry> {NoOpTelemetry}

/** Installed build's version name (Android versionName); blank when the host does not provide one. */
val LocalAppVersionName=staticCompositionLocalOf {""}

/** Shown when the server's minimum version is above this build; nothing else is reachable. */
@Composable
fun UpdateRequiredScreen(storeUrl: String,modifier: Modifier=Modifier) {
    val colors=PawQuestTheme.colors
    val uri=LocalUriHandler.current
    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
        verticalArrangement=Arrangement.spacedBy(16.dp,Alignment.CenterVertically),
        horizontalAlignment=Alignment.CenterHorizontally) {
        Text(tr("Please update PawQuest"),style=PawQuestTheme.typography.headlineLarge,color=colors.textPrimary,
            textAlign=TextAlign.Center,modifier=Modifier.semantics {heading()})
        Text(tr("This version is no longer supported. Update to keep your pet, Coins and quests safe."),
            style=PawQuestTheme.typography.bodyLarge,color=colors.textSecondary,textAlign=TextAlign.Center)
        if(storeUrl.startsWith("https://")) PawQuestButton("Update now",{runCatching {uri.openUri(storeUrl)}},
            modifier=Modifier.fillMaxWidth().height(52.dp))
    }
}

/**
 * Optional update offered by Google Play: the person can update now (opens the store
 * listing) or postpone; the app keeps working either way.
 */
@Composable
fun UpdateAvailableDialog(onUpdate: ()->Unit,onLater: ()->Unit) {
    val colors=PawQuestTheme.colors
    Dialog(onDismissRequest=onLater) {
        Surface(shape=RoundedCornerShape(28.dp),color=colors.surface,shadowElevation=6.dp,modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal=24.dp,vertical=28.dp),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Box(contentAlignment=Alignment.Center) {
                    Image(painterResource(Res.drawable.pet_mochi),null,
                        Modifier.size(112.dp).clip(CircleShape).background(colors.primaryContainer),contentScale=ContentScale.Crop)
                    Surface(shape=CircleShape,color=colors.accentGold,shadowElevation=2.dp,
                        modifier=Modifier.align(Alignment.TopEnd).size(34.dp)) {
                        Icon(PawQuestIcons.Sparkle,null,tint=colors.textPrimary,modifier=Modifier.padding(7.dp))
                    }
                }
                Text(tr("A new update is ready!"),style=PawQuestTheme.typography.headlineMedium,color=colors.textPrimary,
                    textAlign=TextAlign.Center,modifier=Modifier.semantics {heading()})
                Text(tr("Update PawQuest on Google Play for the latest fixes and improvements. Your pet and Coins stay safe."),
                    style=PawQuestTheme.typography.bodyMedium,color=colors.textSecondary,textAlign=TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                PawQuestButton("Update now",onUpdate,modifier=Modifier.fillMaxWidth().height(52.dp))
                PawQuestButton("Later",onLater,variant=ButtonVariant.Ghost,modifier=Modifier.fillMaxWidth())
            }
        }
    }
}

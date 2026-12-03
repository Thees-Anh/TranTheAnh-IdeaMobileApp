package com.pawquest.presentation.inventory

import com.pawquest.localization.tr
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pawquest.domain.model.*
import com.pawquest.presentation.pet.LocalPetController
import com.pawquest.presentation.components.*
import com.pawquest.presentation.theme.PawQuestTheme
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource
import com.pawquest.resources.*
import com.pawquest.presentation.icons.PawQuestIcons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

@Composable fun PetCollectionContent(modifier: Modifier=Modifier) {
    val controller=LocalPetController.current
    val state=controller?.state
    LaunchedEffect(Unit) {controller?.loadCollection?.invoke()}
    LazyColumn(modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=20.dp)) {
        item {
            Text(tr("Your pets"),style=PawQuestTheme.typography.titleLarge)
            Text(tr("Unlock companions through Lucky Wheel or Pet Shard Exchange. Switching preserves your XP, care stats and inventory."),style=PawQuestTheme.typography.bodyMedium)
            PawQuestButton("Refresh pets",{controller?.loadCollection?.invoke()},enabled=state?.collectionBusy!=true)
        }
        if(state?.collectionBusy==true) item {PawQuestLoading(message="Checking your companions...")}
        state?.collectionError?.let {error -> item {Text(tr(error),color=PawQuestTheme.colors.error)} }
        val collection=state?.collection
        val activeCode=collection?.activeCode
        items(PetUnlockRules.displayOrder(collection?.species.orEmpty(),activeCode),key={it.code}) {species ->
            PetCollectionCard(species,PetUnlockRules.status(species,activeCode),
                selectable=state?.busy!=true && state?.collectionBusy!=true && PetUnlockRules.canSelect(species,collection?.level ?: 1),
                onSelect={controller?.selectSpecies?.invoke(species.code)})
        }
    }
}

@Composable private fun PetCollectionCard(species: PetSpecies,status: PetCardStatus,selectable: Boolean,onSelect: ()->Unit) {
    val colors=PawQuestTheme.colors
    val name=tr(species.name)
    PawQuestCard(Modifier.fillMaxWidth().semantics(mergeDescendants=true) {
        stateDescription=tr(when(status) {PetCardStatus.SELECTED->"Selected";PetCardStatus.AVAILABLE->"Unlocked";PetCardStatus.LOCKED->"Locked";PetCardStatus.NEEDS_UPDATE->"Update required"})
    },variant=if(status==PetCardStatus.SELECTED) CardVariant.Elevated else CardVariant.Outlined) {
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            val portrait=when(species.rendererKey) {
                "prototype_cat"->Res.drawable.pet_mochi
                "puppy"->Res.drawable.pet_puppy
                "capybara"->Res.drawable.pet_capybara
                "rabbit"->Res.drawable.pet_rabbit
                else->null
            }
            // The pet stays fully visible; its state is a small chip in the corner.
            Box(Modifier.fillMaxWidth().height(160.dp)) {
                portrait?.let {
                    Image(painterResource(it),tr("Preview of $name"),Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
                }
                PetStatusChip(status,Modifier.align(Alignment.TopEnd))
            }
            Text(name,style=PawQuestTheme.typography.titleMedium,color=colors.textPrimary)
            Text(tr(when(status) {
                PetCardStatus.SELECTED->"Selected companion"
                PetCardStatus.AVAILABLE->"Unlocked and ready to join you."
                PetCardStatus.LOCKED->"Unlock this pet through Lucky Wheel or Pet Shard Exchange."
                PetCardStatus.NEEDS_UPDATE->"Update the app to install this pet's artwork."
            }),style=PawQuestTheme.typography.bodyMedium,color=colors.textSecondary)
            if(status!=PetCardStatus.LOCKED && PetArtworkRegistry.find(species.rendererKey)?.supportsEquipment==false)
                Text(tr("Your accessories stay saved; this companion doesn't have accessory illustrations yet."))
            // Only pets that can really be chosen get a button.
            if(status==PetCardStatus.AVAILABLE)
                PawQuestButton("Use $name",onSelect,enabled=selectable,modifier=Modifier.fillMaxWidth())
        }
    }
}

@Composable private fun PetStatusChip(status: PetCardStatus,modifier: Modifier=Modifier) {
    val colors=PawQuestTheme.colors
    val (label,background,content)=when(status) {
        PetCardStatus.SELECTED->Triple("Selected",colors.primary,colors.onPrimary)
        PetCardStatus.AVAILABLE->Triple("Unlocked",colors.secondary,colors.textPrimary)
        PetCardStatus.LOCKED->Triple("Locked",colors.surfaceVariant,colors.textSecondary)
        PetCardStatus.NEEDS_UPDATE->Triple("Update required",colors.surfaceVariant,colors.textSecondary)
    }
    Surface(modifier,shape=RoundedCornerShape(50),color=background,shadowElevation=1.dp) {
        Row(Modifier.padding(horizontal=10.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            when(status) {
                PetCardStatus.SELECTED->Icon(PawQuestIcons.Checkmark,null,tint=content,modifier=Modifier.size(14.dp))
                PetCardStatus.LOCKED,PetCardStatus.NEEDS_UPDATE->Icon(PawQuestIcons.Lock,null,tint=content,modifier=Modifier.size(14.dp))
                PetCardStatus.AVAILABLE->Unit
            }
            Text(tr(label),style=PawQuestTheme.typography.labelMedium,color=content)
        }
    }
}

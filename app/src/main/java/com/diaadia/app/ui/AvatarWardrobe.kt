package com.diaadia.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.logic.AvatarCatalog
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarEquipmentItem
import com.diaadia.app.logic.AvatarGender
import com.diaadia.app.logic.AvatarPaletteOption
import com.diaadia.app.logic.AvatarRace
import com.diaadia.app.logic.AvatarSlot

private enum class WardrobeTab(val label: String, val slot: AvatarSlot? = null) {
    IDENTITY("Identidad y Raza", null),
    SCENERY("Escenario", null),
    HEAD("Cabeza", AvatarSlot.HEAD),
    OUTFIT("Atuendo", AvatarSlot.OUTFIT),
    BACK("Espalda", AvatarSlot.BACK),
    HAND("Mano", AvatarSlot.HAND),
}

@Composable
internal fun AvatarWardrobeControls(
    draft: AvatarConfig,
    unlockedItemIds: Set<String> = emptySet(),
    newUnlockIds: Set<String> = emptySet(),
    previewItem: AvatarEquipmentItem? = null,
    onDraftChange: (AvatarConfig) -> Unit,
    onPreviewItemChange: (AvatarEquipmentItem?) -> Unit = {},
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by rememberSaveable { mutableStateOf(WardrobeTab.IDENTITY) }

    Column(modifier = modifier) {
        // Horizontal 5-tab bar: Identity + 4 Equipment Slots (Head, Outfit, Back/Aura, Hand)
        LazyRow(
            modifier = Modifier.fillMaxWidth().testTag("wardrobe_tabs"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(WardrobeTab.entries, key = { it.name }) { tab ->
                val slotNewCount = tab.slot?.let { slot ->
                    AvatarCatalog.equipmentForSlot(slot).count { it.id in newUnlockIds }
                } ?: 0
                val tabLabel = if (slotNewCount > 0) "${tab.label} · $slotNewCount" else tab.label
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tabLabel, fontWeight = if (activeTab == tab) FontWeight.SemiBold else FontWeight.Normal) },
                )
            }
        }

        // Visible banner whenever a locked item is being temporarily previewed in 3D
        if (previewItem != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "👁️ Vista previa: ${previewItem.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "🔒 ${previewItem.requirement.requirementLabel} · No se guardará",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    TextButton(
                        onClick = { onPreviewItemChange(null) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("Quitar")
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("wardrobe_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (activeTab == WardrobeTab.IDENTITY) {
                item(key = "wardrobe_identity_race") {
                    WardrobeSectionCard {
                        Text(
                            "Cosmético · Disponible desde nivel 1 · No altera XP ni atributos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider()
                        AvatarGenderPickerRow(
                            selectedGender = draft.gender,
                            onSelectGender = { gender ->
                                onDraftChange(AvatarCatalog.switchGender(draft, gender))
                            },
                        )
                        AvatarRacePickerSection(
                            selectedRace = draft.race,
                            onSelectRace = { race ->
                                val next = if (race != draft.race) {
                                    AvatarCatalog.switchRaceWithDefaults(draft, race)
                                } else {
                                    draft
                                }
                                onDraftChange(next)
                            },
                        )
                    }
                }

                item(key = "wardrobe_skin_tone") {
                    val selectedSkin = AvatarCatalog.skinToneOrDefault(draft.baseAppearance.skinToneId)
                    WardrobeSectionCard {
                        Text(
                            "Tono de piel · ${selectedSkin.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarColorSwatchRow(
                            options = AvatarCatalog.skinTones,
                            selectedId = selectedSkin.id,
                            descriptionPrefix = "Tono de piel",
                            onSelect = { opt ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(skinToneId = opt.id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_eye_color") {
                    val selectedEye = AvatarCatalog.eyeColorOrDefault(draft.baseAppearance.eyeColorId)
                    WardrobeSectionCard {
                        Text(
                            "Color de ojos · ${selectedEye.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarColorSwatchRow(
                            options = AvatarCatalog.eyeColors,
                            selectedId = selectedEye.id,
                            descriptionPrefix = "Color de ojos",
                            onSelect = { opt ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(eyeColorId = opt.id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_hair_style") {
                    WardrobeSectionCard {
                        Text(
                            "Peinado",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarHairStyleSection(
                            selectedHairStyleId = draft.baseAppearance.hairStyleId,
                            onSelectHairStyle = { id ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(hairStyleId = id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_hair_color") {
                    val selectedHairColor = AvatarCatalog.hairColorOrDefault(draft.baseAppearance.hairColorId)
                    WardrobeSectionCard {
                        Text(
                            "Color de pelo${draft.race.hairColorHint} · ${selectedHairColor.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarColorSwatchRow(
                            options = AvatarCatalog.hairColors,
                            selectedId = selectedHairColor.id,
                            descriptionPrefix = "Color de pelo",
                            onSelect = { opt ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(hairColorId = opt.id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_facial_hair") {
                    WardrobeSectionCard {
                        Text(
                            "Barba y vello facial",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarFacialHairSection(
                            selectedFacialHairId = draft.baseAppearance.facialHairId,
                            onSelectFacialHair = { id ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(facialHairId = id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_outfit_style") {
                    WardrobeSectionCard {
                        Text(
                            "Ropa inicial",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarOutfitStyleSection(
                            selectedOutfitStyleId = draft.baseAppearance.baseOutfitStyleId,
                            onSelectOutfitStyle = { id ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(baseOutfitStyleId = id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_outfit_color") {
                    val selectedOutfitColor = AvatarCatalog.baseOutfitColorOrDefault(draft.baseAppearance.baseOutfitColorId)
                    WardrobeSectionCard {
                        Text(
                            "Color de túnica base · ${selectedOutfitColor.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarColorSwatchRow(
                            options = AvatarCatalog.baseOutfitColors,
                            selectedId = selectedOutfitColor.id,
                            descriptionPrefix = "Túnica base",
                            onSelect = { opt ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(baseOutfitColorId = opt.id),
                                    ),
                                )
                            },
                        )
                    }
                }

                item(key = "wardrobe_accent_color") {
                    val selectedAccent = AvatarCatalog.accentColorOrDefault(draft.baseAppearance.accentColorId)
                    WardrobeSectionCard {
                        Text(
                            "Color de acento · ${selectedAccent.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        AvatarColorSwatchRow(
                            options = AvatarCatalog.accentColors,
                            selectedId = selectedAccent.id,
                            descriptionPrefix = "Color de acento",
                            onSelect = { opt ->
                                onDraftChange(
                                    draft.copy(
                                        baseAppearance = draft.baseAppearance.copy(accentColorId = opt.id),
                                    ),
                                )
                            },
                        )
                    }
                }
            } else if (activeTab == WardrobeTab.SCENERY) {
                val selectedGround = AvatarCatalog.groundStyleOrDefault(draft.scene.groundStyleId)
                val selectedBackdrop = AvatarCatalog.backdropStyleOrDefault(draft.scene.backdropStyleId)

                item(key = "scenery_header") {
                    WardrobeSectionCard {
                        Text(
                            "Escenario 3D · Paisajes",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Cosmético · Disponible desde nivel 1 · Gira 360° para explorar el terreno y la cordillera",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item(key = "scenery_ground_title") {
                    Text(
                        "Suelo del terreno · ${selectedGround.label}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }

                items(AvatarCatalog.groundStyles, key = { "ground_${it.id}" }) { ground ->
                    val isSelected = selectedGround.id == ground.id
                    EquipmentOptionRowCard(
                        emoji = ground.emoji,
                        title = ground.label,
                        subtitle = ground.description,
                        badgeText = if (isSelected) "Activo" else "Elegir",
                        highlighted = isSelected,
                        locked = false,
                        isNew = false,
                        onClick = {
                            onDraftChange(
                                draft.copy(
                                    scene = draft.scene.copy(groundStyleId = ground.id),
                                ),
                            )
                        },
                    )
                }

                item(key = "scenery_backdrop_title") {
                    Text(
                        "Paisaje y cordillera 360° · ${selectedBackdrop.label}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }

                items(AvatarCatalog.backdropStyles, key = { "backdrop_${it.id}" }) { backdrop ->
                    val isSelected = selectedBackdrop.id == backdrop.id
                    EquipmentOptionRowCard(
                        emoji = backdrop.emoji,
                        title = backdrop.label,
                        subtitle = backdrop.description,
                        badgeText = if (isSelected) "Activo" else "Elegir",
                        highlighted = isSelected,
                        locked = false,
                        isNew = false,
                        onClick = {
                            onDraftChange(
                                draft.copy(
                                    scene = draft.scene.copy(backdropStyleId = backdrop.id),
                                ),
                            )
                        },
                    )
                }
            } else {
                val slot = activeTab.slot!!
                val slotItems = AvatarCatalog.equipmentForSlot(slot)
                val equippedId = draft.equipment.idFor(slot)
                val unlockedCount = slotItems.count { it.id in unlockedItemIds }

                item(key = "slot_header_${slot.name}") {
                    WardrobeSectionCard {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Ranura: ${slot.label}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "$unlockedCount / ${slotItems.size} desbloqueados",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "Toca una pieza desbloqueada para equiparla o una bloqueada para previsualizarla en 3D.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Unequip / starter outfit option
                item(key = "slot_none_${slot.name}") {
                    val isSelected = equippedId == null && previewItem?.slot != slot
                    val noneLabel = if (slot == AvatarSlot.OUTFIT) "Ropa inicial de aprendiz" else "Sin equipo"
                    EquipmentOptionRowCard(
                        emoji = "✨",
                        title = noneLabel,
                        subtitle = "Siempre disponible desde nivel 1",
                        badgeText = if (equippedId == null) "Equipado" else "Base",
                        highlighted = isSelected,
                        locked = false,
                        isNew = false,
                        onClick = {
                            if (previewItem?.slot == slot) onPreviewItemChange(null)
                            onDraftChange(draft.copy(equipment = draft.equipment.withSlot(slot, null)))
                        },
                    )
                }

                items(slotItems, key = { it.id }) { item ->
                    val unlocked = item.id in unlockedItemIds
                    val isEquipped = equippedId == item.id
                    val isPreviewed = previewItem?.id == item.id
                    val isNew = unlocked && item.id in newUnlockIds
                    val badgeText = when {
                        isPreviewed -> "Vista previa"
                        isEquipped -> "Equipado"
                        isNew -> "¡Nuevo!"
                        unlocked -> "Desbloqueado"
                        else -> "🔒 Bloqueado"
                    }
                    EquipmentOptionRowCard(
                        emoji = item.emoji,
                        title = item.label,
                        subtitle = if (unlocked) {
                            "${item.requirement.shortBadge} · Desbloqueado"
                        } else {
                            "🔒 ${item.requirement.requirementLabel}"
                        },
                        badgeText = badgeText,
                        highlighted = isEquipped || isPreviewed,
                        locked = !unlocked,
                        isNew = isNew,
                        onClick = {
                            if (unlocked) {
                                onPreviewItemChange(null)
                                onDraftChange(draft.copy(equipment = draft.equipment.withSlot(slot, item.id)))
                            } else {
                                onPreviewItemChange(if (isPreviewed) null else item)
                            }
                        },
                    )
                }
            }

            item(key = "wardrobe_actions") {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = onSave,
                        enabled = previewItem == null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Guardar aspecto")
                    }
                }
            }
        }
    }
}

@Composable
private fun EquipmentOptionRowCard(
    emoji: String,
    title: String,
    subtitle: String,
    badgeText: String,
    highlighted: Boolean,
    locked: Boolean,
    isNew: Boolean,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val containerColor = when {
        highlighted && locked -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        highlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val border = when {
        highlighted && locked -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
        highlighted -> BorderStroke(1.5.dp, primary)
        else -> null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(emoji, fontSize = 22.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant else primary,
                    maxLines = 2,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isNew -> MaterialTheme.colorScheme.tertiaryContainer
                    highlighted && !locked -> primary
                    locked -> MaterialTheme.colorScheme.surfaceContainerHighest
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                Text(
                    badgeText,
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isNew -> MaterialTheme.colorScheme.onTertiaryContainer
                        highlighted && !locked -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun WardrobeSectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            content = content,
        )
    }
}

@Composable
private fun AvatarGenderPickerRow(
    selectedGender: AvatarGender,
    onSelectGender: (AvatarGender) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Género",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        AvatarCatalog.genders.forEach { gender ->
            FilterChip(
                selected = selectedGender == gender,
                onClick = { onSelectGender(gender) },
                label = { Text(gender.label) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarRacePickerSection(
    selectedRace: AvatarRace,
    onSelectRace: (AvatarRace) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Raza del personaje",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            AvatarCatalog.races.forEach { race ->
                FilterChip(
                    selected = selectedRace == race,
                    onClick = { onSelectRace(race) },
                    label = { Text(race.label) },
                )
            }
        }
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                selectedRace.description,
                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarHairStyleSection(
    selectedHairStyleId: String,
    onSelectHairStyle: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AvatarCatalog.hairStyles.forEach { style ->
            FilterChip(
                selected = selectedHairStyleId == style.id,
                onClick = { onSelectHairStyle(style.id) },
                label = { Text(style.label) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarFacialHairSection(
    selectedFacialHairId: String,
    onSelectFacialHair: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AvatarCatalog.facialHairStyles.forEach { style ->
            FilterChip(
                selected = selectedFacialHairId == style.id,
                onClick = { onSelectFacialHair(style.id) },
                label = { Text(style.label) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarOutfitStyleSection(
    selectedOutfitStyleId: String,
    onSelectOutfitStyle: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AvatarCatalog.baseOutfitStyles.forEach { style ->
            FilterChip(
                selected = selectedOutfitStyleId == style.id,
                onClick = { onSelectOutfitStyle(style.id) },
                label = { Text(style.label) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarColorSwatchRow(
    options: List<AvatarPaletteOption>,
    selectedId: String,
    descriptionPrefix: String,
    onSelect: (AvatarPaletteOption) -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option.id == selectedId
            val swatchColor = remember(option.hexColor) {
                Color(android.graphics.Color.parseColor(option.hexColor))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                        width = if (isSelected) 3.dp else 1.2.dp,
                        color = if (isSelected) primary else outline,
                        shape = CircleShape,
                    )
                    .semantics {
                        contentDescription = "$descriptionPrefix: ${option.label}"
                        selected = isSelected
                    }
                    .clickable(role = Role.RadioButton) { onSelect(option) },
            )
        }
    }
}

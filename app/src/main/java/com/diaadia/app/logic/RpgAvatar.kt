package com.diaadia.app.logic

import com.diaadia.app.data.RpgAttribute
import org.json.JSONObject

enum class AvatarGender(
    val id: String,
    val label: String,
) {
    MASCULINE("MASCULINE", "Masculino"),
    FEMININE("FEMININE", "Femenino"),
}

enum class AvatarRace(
    val id: String,
    val label: String,
    val description: String,
    val defaultSkinToneId: String,
    val defaultEyeColorId: String,
    val defaultFacialHairId: String,
    val hairColorHint: String,
) {
    HUMAN(
        id = "HUMAN",
        label = "Humano",
        description = "Proporciones equilibradas de aventurero clásico",
        defaultSkinToneId = "warm_light",
        defaultEyeColorId = "chestnut_eye",
        defaultFacialHairId = "none",
        hairColorHint = "",
    ),
    ELF(
        id = "ELF",
        label = "Elfo",
        description = "Silueta esbelta, rostro fino y orejas largas arqueadas",
        defaultSkinToneId = "porcelain",
        defaultEyeColorId = "emerald",
        defaultFacialHairId = "none",
        hairColorHint = "",
    ),
    DWARF(
        id = "DWARF",
        label = "Enano",
        description = "Complexión robusta, estatura compacta y porte de forja",
        defaultSkinToneId = "honey",
        defaultEyeColorId = "amber",
        defaultFacialHairId = "dwarf_braided",
        hairColorHint = " (pelo y barba)",
    ),
    ORC(
        id = "ORC",
        label = "Orco",
        description = "Hombros poderosos, mandíbula fuerte y colmillos inferiores",
        defaultSkinToneId = "orc_moss",
        defaultEyeColorId = "amber",
        defaultFacialHairId = "none",
        hairColorHint = "",
    ),
    KITSUNE(
        id = "KITSUNE",
        label = "Kitsune",
        description = "Raza del personaje con orejas y cola esponjosa de zorro (independiente del acompañante del jardín)",
        defaultSkinToneId = "porcelain",
        defaultEyeColorId = "amber",
        defaultFacialHairId = "none",
        hairColorHint = " (pelo, orejas y cola)",
    ),
    TIEFLING(
        id = "TIEFLING",
        label = "Tiefling",
        description = "Cuernos curvos, ojos dorados luminosos y cola estilizada",
        defaultSkinToneId = "tiefling_crimson",
        defaultEyeColorId = "gold_glow",
        defaultFacialHairId = "none",
        hairColorHint = "",
    ),
}

enum class AvatarSlot(
    val jsonKey: String,
    val label: String,
) {
    HEAD("head", "Cabeza"),
    OUTFIT("outfit", "Atuendo"),
    BACK("back", "Espalda"),
    HAND("hand", "Mano"),
}

sealed interface UnlockRequirement {
    val requirementLabel: String
    val shortBadge: String

    data class GlobalLevel(val minLevel: Int) : UnlockRequirement {
        override val requirementLabel: String get() = "Requiere Nivel $minLevel"
        override val shortBadge: String get() = "⭐ Nvl $minLevel"
    }

    data class AttributeScore(val attribute: RpgAttribute, val minScore: Int) : UnlockRequirement {
        override val requirementLabel: String get() = "Requiere ${attribute.label} $minScore"
        override val shortBadge: String get() = "${attribute.emoji} ${attribute.shortLabel} $minScore"
    }
}

data class AvatarEquipmentItem(
    val id: String,
    val slot: AvatarSlot,
    val label: String,
    val emoji: String,
    val requirement: UnlockRequirement,
)

data class AvatarPaletteOption(
    val id: String,
    val label: String,
    val hexColor: String,
)

data class AvatarHairStyleOption(
    val id: String,
    val label: String,
)

data class AvatarFacialHairOption(
    val id: String,
    val label: String,
)

data class AvatarOutfitStyleOption(
    val id: String,
    val label: String,
)

data class AvatarGroundStyleOption(
    val id: String,
    val label: String,
    val emoji: String,
    val description: String,
)

data class AvatarBackdropStyleOption(
    val id: String,
    val label: String,
    val emoji: String,
    val description: String,
)

data class AvatarSceneConfig(
    val groundStyleId: String = AvatarCatalog.DEFAULT_GROUND_STYLE_ID,
    val backdropStyleId: String = AvatarCatalog.DEFAULT_BACKDROP_STYLE_ID,
)

data class AvatarBaseAppearance(
    val skinToneId: String = AvatarCatalog.DEFAULT_SKIN_TONE_ID,
    val hairStyleId: String = AvatarCatalog.DEFAULT_HAIR_STYLE_ID,
    val hairColorId: String = AvatarCatalog.DEFAULT_HAIR_COLOR_ID,
    val eyeColorId: String = AvatarCatalog.DEFAULT_EYE_COLOR_ID,
    val facialHairId: String = AvatarCatalog.DEFAULT_FACIAL_HAIR_ID,
    val baseOutfitStyleId: String = AvatarCatalog.DEFAULT_BASE_OUTFIT_STYLE_ID,
    val baseOutfitColorId: String = AvatarCatalog.DEFAULT_BASE_OUTFIT_COLOR_ID,
    val accentColorId: String = AvatarCatalog.DEFAULT_ACCENT_COLOR_ID,
)

data class AvatarEquipment(
    val headId: String? = null,
    val outfitId: String? = null,
    val backId: String? = null,
    val handId: String? = null,
) {
    fun idFor(slot: AvatarSlot): String? = when (slot) {
        AvatarSlot.HEAD -> headId
        AvatarSlot.OUTFIT -> outfitId
        AvatarSlot.BACK -> backId
        AvatarSlot.HAND -> handId
    }

    fun withSlot(slot: AvatarSlot, itemId: String?): AvatarEquipment = when (slot) {
        AvatarSlot.HEAD -> copy(headId = itemId)
        AvatarSlot.OUTFIT -> copy(outfitId = itemId)
        AvatarSlot.BACK -> copy(backId = itemId)
        AvatarSlot.HAND -> copy(handId = itemId)
    }
}

data class AvatarConfig(
    val race: AvatarRace = AvatarRace.HUMAN,
    val gender: AvatarGender = AvatarGender.MASCULINE,
    val baseAppearance: AvatarBaseAppearance = AvatarBaseAppearance(),
    val equipment: AvatarEquipment = AvatarEquipment(),
    val scene: AvatarSceneConfig = AvatarSceneConfig(),
)

data class AvatarPrefDecodeResult(
    val config: AvatarConfig,
    val discardedKeys: List<String>,
)

object AvatarCatalog {
    const val SCHEMA_VERSION = 1

    const val PREF_RACE = "avatar_race"
    const val PREF_GENDER = "avatar_gender"
    const val PREF_SKIN_TONE = "avatar_skin_tone"
    const val PREF_HAIR_STYLE = "avatar_hair_style"
    const val PREF_HAIR_COLOR = "avatar_hair_color"
    const val PREF_EYE_COLOR = "avatar_eye_color"
    const val PREF_FACIAL_HAIR = "avatar_facial_hair"
    const val PREF_BASE_OUTFIT_STYLE = "avatar_base_outfit_style"
    const val PREF_BASE_OUTFIT_COLOR = "avatar_base_outfit_color"
    const val PREF_ACCENT_COLOR = "avatar_accent_color"
    const val PREF_SLOT_HEAD = "avatar_slot_head"
    const val PREF_SLOT_OUTFIT = "avatar_slot_outfit"
    const val PREF_SLOT_BACK = "avatar_slot_back"
    const val PREF_SLOT_HAND = "avatar_slot_hand"
    const val PREF_SEEN_UNLOCKS = "avatar_seen_unlocks"
    const val PREF_GROUND_STYLE = "avatar_ground_style"
    const val PREF_BACKDROP_STYLE = "avatar_backdrop_style"

    const val DEFAULT_SKIN_TONE_ID = "warm_light"
    const val DEFAULT_HAIR_STYLE_ID = "apprentice_short"
    const val DEFAULT_HAIR_COLOR_ID = "chestnut"
    const val DEFAULT_EYE_COLOR_ID = "chestnut_eye"
    const val DEFAULT_FACIAL_HAIR_ID = "none"
    const val DEFAULT_BASE_OUTFIT_STYLE_ID = "traveler"
    const val DEFAULT_BASE_OUTFIT_COLOR_ID = "sage"
    const val DEFAULT_ACCENT_COLOR_ID = "ember"
    const val DEFAULT_GROUND_STYLE_ID = "shire_hill"
    const val DEFAULT_BACKDROP_STYLE_ID = "mountain_dawn"

    val races: List<AvatarRace> = AvatarRace.entries
    val genders: List<AvatarGender> = AvatarGender.entries

    val skinTones: List<AvatarPaletteOption> = listOf(
        AvatarPaletteOption(DEFAULT_SKIN_TONE_ID, "Marfil cálido", "#F2C6A0"),
        AvatarPaletteOption("porcelain", "Porcelana", "#F8DEC8"),
        AvatarPaletteOption("honey", "Miel dorada", "#DDA372"),
        AvatarPaletteOption("bronze", "Bronce", "#B2744C"),
        AvatarPaletteOption("deep_umber", "Ébano cálido", "#6F4430"),
        AvatarPaletteOption("orc_moss", "Musgo orco", "#7FA16B"),
        AvatarPaletteOption("orc_olive", "Oliva guerrero", "#5F7E54"),
        AvatarPaletteOption("tiefling_crimson", "Carmesí", "#C2565E"),
        AvatarPaletteOption("tiefling_amethyst", "Amatista", "#9A76B5"),
    )

    val hairStyles: List<AvatarHairStyleOption> = listOf(
        AvatarHairStyleOption(DEFAULT_HAIR_STYLE_ID, "Aprendiz corto"),
        AvatarHairStyleOption("swept_long", "Melena suelta"),
        AvatarHairStyleOption("bob_cut", "Media melena"),
        AvatarHairStyleOption("twin_braids", "Dos trenzas"),
        AvatarHairStyleOption("high_ponytail", "Coleta larga"),
        AvatarHairStyleOption("double_buns", "Moños dobles"),
        AvatarHairStyleOption("warrior_topknot", "Coleta alta"),
        AvatarHairStyleOption("braided_crest", "Trenza aventurera"),
        AvatarHairStyleOption("short_crop", "Corte pulcro"),
        AvatarHairStyleOption("none", "Sin pelo"),
    )

    val facialHairStyles: List<AvatarFacialHairOption> = listOf(
        AvatarFacialHairOption(DEFAULT_FACIAL_HAIR_ID, "Sin barba"),
        AvatarFacialHairOption("stubble_goatee", "Perilla aventurera"),
        AvatarFacialHairOption("full_beard", "Barba frondosa"),
        AvatarFacialHairOption("dwarf_braided", "Barba trenzada"),
    )

    val hairColors: List<AvatarPaletteOption> = listOf(
        AvatarPaletteOption(DEFAULT_HAIR_COLOR_ID, "Castaño", "#5C3A28"),
        AvatarPaletteOption("obsidian", "Azabache", "#28242A"),
        AvatarPaletteOption("golden", "Dorado", "#D8A852"),
        AvatarPaletteOption("copper", "Cobrizo", "#B55832"),
        AvatarPaletteOption("silver", "Plateado", "#CFD6DE"),
        AvatarPaletteOption("crimson", "Fuego kitsune", "#C94B38"),
        AvatarPaletteOption("forest", "Bosque", "#3F6C56"),
        AvatarPaletteOption("indigo", "Índigo", "#48538A"),
    )

    val eyeColors: List<AvatarPaletteOption> = listOf(
        AvatarPaletteOption(DEFAULT_EYE_COLOR_ID, "Avellana", "#6E4B32"),
        AvatarPaletteOption("emerald", "Esmeralda", "#2E9B7B"),
        AvatarPaletteOption("amber", "Ámbar", "#E39426"),
        AvatarPaletteOption("sapphire", "Zafiro", "#3B7CC4"),
        AvatarPaletteOption("gold_glow", "Oro brillante", "#F7C644"),
        AvatarPaletteOption("amethyst", "Amatista", "#9B64C6"),
        AvatarPaletteOption("crimson_eye", "Rubí", "#D64545"),
        AvatarPaletteOption("obsidian_eye", "Ónice", "#242124"),
    )

    val baseOutfitStyles: List<AvatarOutfitStyleOption> = listOf(
        AvatarOutfitStyleOption(DEFAULT_BASE_OUTFIT_STYLE_ID, "Viajero"),
        AvatarOutfitStyleOption("explorer", "Explorador"),
        AvatarOutfitStyleOption("scholar", "Erudito"),
        AvatarOutfitStyleOption("ranger", "Montaraz"),
    )

    val baseOutfitColors: List<AvatarPaletteOption> = listOf(
        AvatarPaletteOption(DEFAULT_BASE_OUTFIT_COLOR_ID, "Salvia", "#6A8F6B"),
        AvatarPaletteOption("cobalt", "Azul viajero", "#4D739E"),
        AvatarPaletteOption("terracotta", "Terracota", "#B96446"),
        AvatarPaletteOption("plum", "Ciruela arcana", "#7A568C"),
        AvatarPaletteOption("ochre", "Ocre solar", "#C8943E"),
        AvatarPaletteOption("slate", "Pizarra", "#556270"),
    )

    val accentColors: List<AvatarPaletteOption> = listOf(
        AvatarPaletteOption(DEFAULT_ACCENT_COLOR_ID, "Terracota cálida", "#D4713C"),
        AvatarPaletteOption("gold_accent", "Oro miel", "#DDA43B"),
        AvatarPaletteOption("teal_accent", "Turquesa", "#3A8D84"),
        AvatarPaletteOption("crimson_accent", "Carmesí", "#C44848"),
        AvatarPaletteOption("indigo_accent", "Índigo real", "#4E5E9C"),
        AvatarPaletteOption("ivory_accent", "Crema lino", "#ECE4D2"),
        AvatarPaletteOption("plum_accent", "Ciruela", "#85538E"),
    )

    // 5 sculpted Middle-earth 3D grounds (free from level 1, zero XP/attribute effect)
    val groundStyles: List<AvatarGroundStyleOption> = listOf(
        AvatarGroundStyleOption(
            id = DEFAULT_GROUND_STYLE_ID,
            label = "Colina de La Comarca",
            emoji = "🌿",
            description = "Pradera verde con sendero cálido, piedras musgosas y flores silvestres",
        ),
        AvatarGroundStyleOption(
            id = "rivendell_flagstones",
            label = "Losas de Rivendel",
            emoji = "🏛️",
            description = "Terraza de piedra élfica clara con ribete de agua y hojas doradas",
        ),
        AvatarGroundStyleOption(
            id = "misty_mountains_rock",
            label = "Roca de las Montañas Nubladas",
            emoji = "⛰️",
            description = "Risco alpino gris pizarra con neveros frescos y rocas escarpadas",
        ),
        AvatarGroundStyleOption(
            id = "gondor_ancient_stone",
            label = "Piedra Antigua de Gondor",
            emoji = "🏰",
            description = "Mampostería numenoreana blanca con peldaños tallados y musgo",
        ),
        AvatarGroundStyleOption(
            id = "lothlorien_glade",
            label = "Claro de Lothlórien",
            emoji = "✨",
            description = "Claro boscoso esmeralda con raíces doradas de mallorn y flores luminosas",
        ),
    )

    // 4 panoramic 360° Middle-earth mountain range & sky backdrops (free from level 1)
    val backdropStyles: List<AvatarBackdropStyleOption> = listOf(
        AvatarBackdropStyleOption(
            id = DEFAULT_BACKDROP_STYLE_ID,
            label = "Alba en las Montañas",
            emoji = "🌅",
            description = "Amanecer dorado y rosado sobre picos nevados en capas 360°",
        ),
        AvatarBackdropStyleOption(
            id = "elven_sunset",
            label = "Ocaso Dorado Élfico",
            emoji = "🌇",
            description = "Horizonte ámbar y coral con luz cálida de hora dorada",
        ),
        AvatarBackdropStyleOption(
            id = "misty_peaks",
            label = "Bruma de los Picos",
            emoji = "🌫️",
            description = "Cumbres escarpadas emergiendo entre niebla plateada y aire alpino",
        ),
        AvatarBackdropStyleOption(
            id = "middle_earth_night",
            label = "Noche Estrellada de Tierra Media",
            emoji = "🌌",
            description = "Bóveda índigo con estrellas, luna plateada y luciérnagas doradas",
        ),
    )

    // 30 cosmetic 3D equipment pieces (6 Global Level milestones + 6x4 D&D Attribute thematic lines)
    val equipmentItems: List<AvatarEquipmentItem> = listOf(
        // ── HEAD (8) ──
        AvatarEquipmentItem("head_feather_hat", AvatarSlot.HEAD, "Sombrero de Aventurero", "🎩", UnlockRequirement.GlobalLevel(2)),
        AvatarEquipmentItem("head_star_circlet", AvatarSlot.HEAD, "Diadema del Alba", "✨", UnlockRequirement.GlobalLevel(10)),
        AvatarEquipmentItem("head_horned_helm", AvatarSlot.HEAD, "Yelmo del Campeón", "⚔️", UnlockRequirement.AttributeScore(RpgAttribute.STR, 15)),
        AvatarEquipmentItem("head_ranger_hood", AvatarSlot.HEAD, "Capucha de Sombra", "🏹", UnlockRequirement.AttributeScore(RpgAttribute.DEX, 13)),
        AvatarEquipmentItem("head_laurel_crown", AvatarSlot.HEAD, "Corona de Roble", "🌿", UnlockRequirement.AttributeScore(RpgAttribute.CON, 15)),
        AvatarEquipmentItem("head_mage_hat", AvatarSlot.HEAD, "Sombrero de Archimago", "🧙", UnlockRequirement.AttributeScore(RpgAttribute.INT, 13)),
        AvatarEquipmentItem("head_zen_halo", AvatarSlot.HEAD, "Tiara de Loto", "🔮", UnlockRequirement.AttributeScore(RpgAttribute.WIS, 13)),
        AvatarEquipmentItem("head_royal_crown", AvatarSlot.HEAD, "Corona Soberana", "👑", UnlockRequirement.AttributeScore(RpgAttribute.CHA, 13)),

        // ── OUTFIT (7) ──
        AvatarEquipmentItem("outfit_guild_coat", AvatarSlot.OUTFIT, "Abrigo del Gremio", "🧥", UnlockRequirement.GlobalLevel(7)),
        AvatarEquipmentItem("outfit_vanguard_plate", AvatarSlot.OUTFIT, "Coraza de Vanguardia", "⚔️", UnlockRequirement.AttributeScore(RpgAttribute.STR, 18)),
        AvatarEquipmentItem("outfit_windrunner_garb", AvatarSlot.OUTFIT, "Atuendo Correvientos", "🏹", UnlockRequirement.AttributeScore(RpgAttribute.DEX, 18)),
        AvatarEquipmentItem("outfit_sentinel_armor", AvatarSlot.OUTFIT, "Armadura de Centinela", "🛡️", UnlockRequirement.AttributeScore(RpgAttribute.CON, 18)),
        AvatarEquipmentItem("outfit_archmage_robes", AvatarSlot.OUTFIT, "Túnica de Archimago", "📖", UnlockRequirement.AttributeScore(RpgAttribute.INT, 18)),
        AvatarEquipmentItem("outfit_temple_vestments", AvatarSlot.OUTFIT, "Vestiduras del Templo", "🔮", UnlockRequirement.AttributeScore(RpgAttribute.WIS, 18)),
        AvatarEquipmentItem("outfit_regal_regalia", AvatarSlot.OUTFIT, "Atuendo de Soberano", "👑", UnlockRequirement.AttributeScore(RpgAttribute.CHA, 18)),

        // ── BACK / AURA (8) ──
        AvatarEquipmentItem("back_traveler_cloak", AvatarSlot.BACK, "Capa de Caminante", "🧣", UnlockRequirement.GlobalLevel(3)),
        AvatarEquipmentItem("back_hero_aura", AvatarSlot.BACK, "Halo de Leyenda", "🌟", UnlockRequirement.GlobalLevel(15)),
        AvatarEquipmentItem("back_war_mantle", AvatarSlot.BACK, "Manto de Guerra", "⚔️", UnlockRequirement.AttributeScore(RpgAttribute.STR, 13)),
        AvatarEquipmentItem("back_quiver_cape", AvatarSlot.BACK, "Carcaj y Capa Ágil", "🏹", UnlockRequirement.AttributeScore(RpgAttribute.DEX, 15)),
        AvatarEquipmentItem("back_guardian_pauldron", AvatarSlot.BACK, "Estandarte del Bastión", "🛡️", UnlockRequirement.AttributeScore(RpgAttribute.CON, 13)),
        AvatarEquipmentItem("back_floating_grimoire", AvatarSlot.BACK, "Grimorio Flotante", "📖", UnlockRequirement.AttributeScore(RpgAttribute.INT, 15)),
        AvatarEquipmentItem("back_spirit_orbs", AvatarSlot.BACK, "Aura de Espíritus", "🔮", UnlockRequirement.AttributeScore(RpgAttribute.WIS, 15)),
        AvatarEquipmentItem("back_royal_cape", AvatarSlot.BACK, "Manto Real Escarlata", "👑", UnlockRequirement.AttributeScore(RpgAttribute.CHA, 15)),

        // ── HAND (7) ──
        AvatarEquipmentItem("hand_lantern", AvatarSlot.HAND, "Farol de Sendero", "🏮", UnlockRequirement.GlobalLevel(5)),
        AvatarEquipmentItem("hand_iron_greatsword", AvatarSlot.HAND, "Mandoble de Hierro", "⚔️", UnlockRequirement.AttributeScore(RpgAttribute.STR, 11)),
        AvatarEquipmentItem("hand_recurve_bow", AvatarSlot.HAND, "Arco de Viento", "🏹", UnlockRequirement.AttributeScore(RpgAttribute.DEX, 11)),
        AvatarEquipmentItem("hand_kite_shield", AvatarSlot.HAND, "Escudo de Roble", "🛡️", UnlockRequirement.AttributeScore(RpgAttribute.CON, 11)),
        AvatarEquipmentItem("hand_arcane_staff", AvatarSlot.HAND, "Bastón Arcano", "📖", UnlockRequirement.AttributeScore(RpgAttribute.INT, 11)),
        AvatarEquipmentItem("hand_lotus_staff", AvatarSlot.HAND, "Báculo de Loto", "🔮", UnlockRequirement.AttributeScore(RpgAttribute.WIS, 11)),
        AvatarEquipmentItem("hand_royal_lute", AvatarSlot.HAND, "Cetro Radiante", "👑", UnlockRequirement.AttributeScore(RpgAttribute.CHA, 11)),
    )

    val equipmentById: Map<String, AvatarEquipmentItem> = equipmentItems.associateBy { it.id }

    fun equipmentForSlot(slot: AvatarSlot): List<AvatarEquipmentItem> =
        equipmentItems.filter { it.slot == slot }

    fun equipmentItemOrNull(id: String?, expectedSlot: AvatarSlot): AvatarEquipmentItem? {
        if (id.isNullOrEmpty()) return null
        val item = equipmentById[id] ?: return null
        return if (item.slot == expectedSlot) item else null
    }

    fun raceOrNull(id: String?): AvatarRace? =
        races.firstOrNull { it.id == id }

    fun raceOrDefault(id: String?): AvatarRace =
        raceOrNull(id) ?: AvatarRace.HUMAN

    fun genderOrNull(id: String?): AvatarGender? =
        genders.firstOrNull { it.id == id }

    fun genderOrDefault(id: String?): AvatarGender =
        genderOrNull(id) ?: AvatarGender.MASCULINE

    fun skinToneOrDefault(id: String?): AvatarPaletteOption =
        skinTones.firstOrNull { it.id == id } ?: skinTones.first()

    fun hairStyleOrDefault(id: String?): AvatarHairStyleOption =
        hairStyles.firstOrNull { it.id == id } ?: hairStyles.first()

    fun facialHairOrDefault(id: String?): AvatarFacialHairOption =
        facialHairStyles.firstOrNull { it.id == id } ?: facialHairStyles.first()

    fun hairColorOrDefault(id: String?): AvatarPaletteOption =
        hairColors.firstOrNull { it.id == id } ?: hairColors.first()

    fun eyeColorOrDefault(id: String?): AvatarPaletteOption =
        eyeColors.firstOrNull { it.id == id } ?: eyeColors.first()

    fun baseOutfitStyleOrDefault(id: String?): AvatarOutfitStyleOption =
        baseOutfitStyles.firstOrNull { it.id == id } ?: baseOutfitStyles.first()

    fun baseOutfitColorOrDefault(id: String?): AvatarPaletteOption =
        baseOutfitColors.firstOrNull { it.id == id } ?: baseOutfitColors.first()

    fun accentColorOrDefault(id: String?): AvatarPaletteOption =
        accentColors.firstOrNull { it.id == id } ?: accentColors.first()

    fun groundStyleOrDefault(id: String?): AvatarGroundStyleOption =
        groundStyles.firstOrNull { it.id == id } ?: groundStyles.first()

    fun backdropStyleOrDefault(id: String?): AvatarBackdropStyleOption =
        backdropStyles.firstOrNull { it.id == id } ?: backdropStyles.first()

    fun switchRaceWithDefaults(current: AvatarConfig, nextRace: AvatarRace): AvatarConfig =
        normalize(
            current.copy(
                race = nextRace,
                baseAppearance = current.baseAppearance.copy(
                    skinToneId = nextRace.defaultSkinToneId,
                    eyeColorId = nextRace.defaultEyeColorId,
                    facialHairId = if (current.gender == AvatarGender.MASCULINE) {
                        nextRace.defaultFacialHairId
                    } else {
                        DEFAULT_FACIAL_HAIR_ID
                    },
                ),
            ),
        )

    fun switchGender(current: AvatarConfig, nextGender: AvatarGender): AvatarConfig {
        if (current.gender == nextGender) return normalize(current)
        val nextFacialHair = if (nextGender == AvatarGender.FEMININE) {
            DEFAULT_FACIAL_HAIR_ID
        } else {
            current.baseAppearance.facialHairId
        }
        return normalize(
            current.copy(
                gender = nextGender,
                baseAppearance = current.baseAppearance.copy(facialHairId = nextFacialHair),
            ),
        )
    }

    fun normalize(config: AvatarConfig): AvatarConfig = AvatarConfig(
        race = config.race,
        gender = config.gender,
        baseAppearance = AvatarBaseAppearance(
            skinToneId = skinToneOrDefault(config.baseAppearance.skinToneId).id,
            hairStyleId = hairStyleOrDefault(config.baseAppearance.hairStyleId).id,
            hairColorId = hairColorOrDefault(config.baseAppearance.hairColorId).id,
            eyeColorId = eyeColorOrDefault(config.baseAppearance.eyeColorId).id,
            facialHairId = facialHairOrDefault(config.baseAppearance.facialHairId).id,
            baseOutfitStyleId = baseOutfitStyleOrDefault(config.baseAppearance.baseOutfitStyleId).id,
            baseOutfitColorId = baseOutfitColorOrDefault(config.baseAppearance.baseOutfitColorId).id,
            accentColorId = accentColorOrDefault(config.baseAppearance.accentColorId).id,
        ),
        equipment = AvatarEquipment(
            headId = equipmentItemOrNull(config.equipment.headId, AvatarSlot.HEAD)?.id,
            outfitId = equipmentItemOrNull(config.equipment.outfitId, AvatarSlot.OUTFIT)?.id,
            backId = equipmentItemOrNull(config.equipment.backId, AvatarSlot.BACK)?.id,
            handId = equipmentItemOrNull(config.equipment.handId, AvatarSlot.HAND)?.id,
        ),
        scene = AvatarSceneConfig(
            groundStyleId = groundStyleOrDefault(config.scene.groundStyleId).id,
            backdropStyleId = backdropStyleOrDefault(config.scene.backdropStyleId).id,
        ),
    )

    /**
     * Strict boundary allow-list validator used by versioned encrypted backup restore.
     * Throws IllegalArgumentException if any field is missing, unknown, or assigned to the wrong slot.
     */
    fun validateStrict(
        raceId: String?,
        genderId: String?,
        skinToneId: String?,
        hairStyleId: String?,
        hairColorId: String?,
        eyeColorId: String?,
        facialHairId: String?,
        baseOutfitStyleId: String?,
        baseOutfitColorId: String?,
        accentColorId: String?,
        groundStyleId: String?,
        backdropStyleId: String?,
        headId: String?,
        outfitId: String?,
        backId: String?,
        handId: String?,
    ): AvatarConfig {
        val race = requireNotNull(raceOrNull(raceId))
        val gender = requireNotNull(genderOrNull(genderId))
        val validSkin = requireNotNull(skinTones.firstOrNull { it.id == skinToneId }?.id)
        val validHairStyle = requireNotNull(hairStyles.firstOrNull { it.id == hairStyleId }?.id)
        val validHairColor = requireNotNull(hairColors.firstOrNull { it.id == hairColorId }?.id)
        val validEyeColor = requireNotNull(eyeColors.firstOrNull { it.id == eyeColorId }?.id)
        val validFacialHair = requireNotNull(facialHairStyles.firstOrNull { it.id == facialHairId }?.id)
        val validOutfitStyle = requireNotNull(baseOutfitStyles.firstOrNull { it.id == baseOutfitStyleId }?.id)
        val validOutfitColor = requireNotNull(baseOutfitColors.firstOrNull { it.id == baseOutfitColorId }?.id)
        val validAccentColor = requireNotNull(accentColors.firstOrNull { it.id == accentColorId }?.id)
        val validGround = requireNotNull(groundStyles.firstOrNull { it.id == groundStyleId }?.id)
        val validBackdrop = requireNotNull(backdropStyles.firstOrNull { it.id == backdropStyleId }?.id)
        fun validateSlot(raw: String?, slot: AvatarSlot): String? {
            if (raw == null) return null
            return requireNotNull(equipmentItemOrNull(raw, slot)?.id)
        }
        return AvatarConfig(
            race = race,
            gender = gender,
            baseAppearance = AvatarBaseAppearance(
                skinToneId = validSkin,
                hairStyleId = validHairStyle,
                hairColorId = validHairColor,
                eyeColorId = validEyeColor,
                facialHairId = validFacialHair,
                baseOutfitStyleId = validOutfitStyle,
                baseOutfitColorId = validOutfitColor,
                accentColorId = validAccentColor,
            ),
            equipment = AvatarEquipment(
                headId = validateSlot(headId, AvatarSlot.HEAD),
                outfitId = validateSlot(outfitId, AvatarSlot.OUTFIT),
                backId = validateSlot(backId, AvatarSlot.BACK),
                handId = validateSlot(handId, AvatarSlot.HAND),
            ),
            scene = AvatarSceneConfig(
                groundStyleId = validGround,
                backdropStyleId = validBackdrop,
            ),
        )
    }

    fun decodeSeenUnlocks(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',')
            .map { it.trim() }
            .filter { it in equipmentById }
            .toSet()
    }

    fun encodeSeenUnlocks(ids: Set<String>): String? {
        val valid = ids.filter { it in equipmentById }.sorted()
        return if (valid.isEmpty()) null else valid.joinToString(",")
    }

    private fun <T> resolveOrRecord(
        key: String,
        raw: String?,
        defaultValue: T,
        lookup: (String) -> T?,
        discarded: MutableList<String>,
    ): T {
        if (raw == null) return defaultValue
        return lookup(raw) ?: defaultValue.also { discarded.add(key) }
    }

    private fun resolveSlotOrRecord(
        key: String,
        raw: String?,
        slot: AvatarSlot,
        discarded: MutableList<String>,
    ): String? {
        if (raw.isNullOrEmpty()) return null
        val item = equipmentItemOrNull(raw, slot)
        if (item == null) discarded.add(key)
        return item?.id
    }

    fun decodePreferences(getString: (String) -> String?): AvatarPrefDecodeResult {
        val discarded = mutableListOf<String>()
        val race = resolveOrRecord(PREF_RACE, getString(PREF_RACE), AvatarRace.HUMAN, ::raceOrNull, discarded)
        val gender = resolveOrRecord(PREF_GENDER, getString(PREF_GENDER), AvatarGender.MASCULINE, ::genderOrNull, discarded)
        val skinId = resolveOrRecord(
            PREF_SKIN_TONE,
            getString(PREF_SKIN_TONE),
            DEFAULT_SKIN_TONE_ID,
            { raw -> skinTones.firstOrNull { it.id == raw }?.id },
            discarded,
        )
        val hairStyleId = resolveOrRecord(
            PREF_HAIR_STYLE,
            getString(PREF_HAIR_STYLE),
            DEFAULT_HAIR_STYLE_ID,
            { raw -> hairStyles.firstOrNull { it.id == raw }?.id },
            discarded,
        )
        val hairColorId = resolveOrRecord(
            PREF_HAIR_COLOR,
            getString(PREF_HAIR_COLOR),
            DEFAULT_HAIR_COLOR_ID,
            { raw -> hairColors.firstOrNull { it.id == raw }?.id },
            discarded,
        )
        val rawEyeColor = getString(PREF_EYE_COLOR)
        val eyeColorId = if (rawEyeColor == null) {
            race.defaultEyeColorId
        } else {
            eyeColors.firstOrNull { it.id == rawEyeColor }?.id
                ?: DEFAULT_EYE_COLOR_ID.also { discarded.add(PREF_EYE_COLOR) }
        }
        val rawFacialHair = getString(PREF_FACIAL_HAIR)
        val facialHairId = if (rawFacialHair == null) {
            if (gender == AvatarGender.MASCULINE) race.defaultFacialHairId else DEFAULT_FACIAL_HAIR_ID
        } else {
            facialHairStyles.firstOrNull { it.id == rawFacialHair }?.id
                ?: DEFAULT_FACIAL_HAIR_ID.also { discarded.add(PREF_FACIAL_HAIR) }
        }
        val baseOutfitStyleId = resolveOrRecord(
            PREF_BASE_OUTFIT_STYLE,
            getString(PREF_BASE_OUTFIT_STYLE),
            DEFAULT_BASE_OUTFIT_STYLE_ID,
            { raw -> baseOutfitStyles.firstOrNull { it.id == raw }?.id },
            discarded,
        )
        val baseOutfitColorId = resolveOrRecord(
            PREF_BASE_OUTFIT_COLOR,
            getString(PREF_BASE_OUTFIT_COLOR),
            DEFAULT_BASE_OUTFIT_COLOR_ID,
            { raw -> baseOutfitColors.firstOrNull { it.id == raw }?.id },
            discarded,
        )
        val accentColorId = resolveOrRecord(
            PREF_ACCENT_COLOR,
            getString(PREF_ACCENT_COLOR),
            DEFAULT_ACCENT_COLOR_ID,
            { raw -> accentColors.firstOrNull { it.id == raw }?.id },
            discarded,
        )

        val headId = resolveSlotOrRecord(PREF_SLOT_HEAD, getString(PREF_SLOT_HEAD), AvatarSlot.HEAD, discarded)
        val outfitId = resolveSlotOrRecord(PREF_SLOT_OUTFIT, getString(PREF_SLOT_OUTFIT), AvatarSlot.OUTFIT, discarded)
        val backId = resolveSlotOrRecord(PREF_SLOT_BACK, getString(PREF_SLOT_BACK), AvatarSlot.BACK, discarded)
        val handId = resolveSlotOrRecord(PREF_SLOT_HAND, getString(PREF_SLOT_HAND), AvatarSlot.HAND, discarded)
        val groundStyleId = resolveOrRecord(
            PREF_GROUND_STYLE,
            getString(PREF_GROUND_STYLE),
            DEFAULT_GROUND_STYLE_ID,
            { raw -> groundStyles.firstOrNull { it.id == raw }?.id },
            discarded,
        )
        val backdropStyleId = resolveOrRecord(
            PREF_BACKDROP_STYLE,
            getString(PREF_BACKDROP_STYLE),
            DEFAULT_BACKDROP_STYLE_ID,
            { raw -> backdropStyles.firstOrNull { it.id == raw }?.id },
            discarded,
        )

        return AvatarPrefDecodeResult(
            config = AvatarConfig(
                race = race,
                gender = gender,
                baseAppearance = AvatarBaseAppearance(
                    skinToneId = skinId,
                    hairStyleId = hairStyleId,
                    hairColorId = hairColorId,
                    eyeColorId = eyeColorId,
                    facialHairId = facialHairId,
                    baseOutfitStyleId = baseOutfitStyleId,
                    baseOutfitColorId = baseOutfitColorId,
                    accentColorId = accentColorId,
                ),
                equipment = AvatarEquipment(
                    headId = headId,
                    outfitId = outfitId,
                    backId = backId,
                    handId = handId,
                ),
                scene = AvatarSceneConfig(
                    groundStyleId = groundStyleId,
                    backdropStyleId = backdropStyleId,
                ),
            ),
            discardedKeys = discarded,
        )
    }

    fun encodePreferences(config: AvatarConfig): Map<String, String?> {
        val safe = normalize(config)
        return linkedMapOf(
            PREF_RACE to safe.race.id,
            PREF_GENDER to safe.gender.id,
            PREF_SKIN_TONE to safe.baseAppearance.skinToneId,
            PREF_HAIR_STYLE to safe.baseAppearance.hairStyleId,
            PREF_HAIR_COLOR to safe.baseAppearance.hairColorId,
            PREF_EYE_COLOR to safe.baseAppearance.eyeColorId,
            PREF_FACIAL_HAIR to safe.baseAppearance.facialHairId,
            PREF_BASE_OUTFIT_STYLE to safe.baseAppearance.baseOutfitStyleId,
            PREF_BASE_OUTFIT_COLOR to safe.baseAppearance.baseOutfitColorId,
            PREF_ACCENT_COLOR to safe.baseAppearance.accentColorId,
            PREF_SLOT_HEAD to safe.equipment.headId,
            PREF_SLOT_OUTFIT to safe.equipment.outfitId,
            PREF_SLOT_BACK to safe.equipment.backId,
            PREF_SLOT_HAND to safe.equipment.handId,
            PREF_GROUND_STYLE to safe.scene.groundStyleId,
            PREF_BACKDROP_STYLE to safe.scene.backdropStyleId,
        )
    }
}

/**
 * Pure Kotlin domain evaluator for dual/retroactive equipment unlocks,
 * automatic slot sanitization when XP/attributes drop, and locked-item previews.
 */
object AvatarProgressionEvaluator {
    fun isUnlocked(item: AvatarEquipmentItem, sheet: CharacterSheet): Boolean =
        when (val req = item.requirement) {
            is UnlockRequirement.GlobalLevel -> sheet.level >= req.minLevel
            is UnlockRequirement.AttributeScore -> (sheet.attributes[req.attribute]?.score ?: 10) >= req.minScore
        }

    fun unlockedItemIds(sheet: CharacterSheet): Set<String> =
        AvatarCatalog.equipmentItems
            .asSequence()
            .filter { isUnlocked(it, sheet) }
            .map { it.id }
            .toSet()

    fun newUnlockIds(sheet: CharacterSheet, seenUnlockIds: Set<String>): Set<String> =
        unlockedItemIds(sheet) - seenUnlockIds

    fun sanitize(config: AvatarConfig, sheet: CharacterSheet): AvatarConfig {
        val normalized = AvatarCatalog.normalize(config)
        val unlocked = unlockedItemIds(sheet)
        fun keepIfUnlocked(id: String?, slot: AvatarSlot): String? {
            val item = AvatarCatalog.equipmentItemOrNull(id, slot) ?: return null
            return if (item.id in unlocked) item.id else null
        }
        return normalized.copy(
            equipment = AvatarEquipment(
                headId = keepIfUnlocked(normalized.equipment.headId, AvatarSlot.HEAD),
                outfitId = keepIfUnlocked(normalized.equipment.outfitId, AvatarSlot.OUTFIT),
                backId = keepIfUnlocked(normalized.equipment.backId, AvatarSlot.BACK),
                handId = keepIfUnlocked(normalized.equipment.handId, AvatarSlot.HAND),
            ),
        )
    }

    fun applyPreviewOverride(base: AvatarConfig, previewItem: AvatarEquipmentItem?): AvatarConfig {
        val normalized = AvatarCatalog.normalize(base)
        if (previewItem == null) return normalized
        val valid = AvatarCatalog.equipmentItemOrNull(previewItem.id, previewItem.slot) ?: return normalized
        return normalized.copy(equipment = normalized.equipment.withSlot(valid.slot, valid.id))
    }
}

object AvatarPayloadSerializer {
    fun toViewerJsonObject(config: AvatarConfig, level: Int = 1): JSONObject {
        val safe = AvatarCatalog.normalize(config)
        val skin = AvatarCatalog.skinToneOrDefault(safe.baseAppearance.skinToneId)
        val hairStyle = AvatarCatalog.hairStyleOrDefault(safe.baseAppearance.hairStyleId)
        val hairColor = AvatarCatalog.hairColorOrDefault(safe.baseAppearance.hairColorId)
        val eyeColor = AvatarCatalog.eyeColorOrDefault(safe.baseAppearance.eyeColorId)
        val facialHair = AvatarCatalog.facialHairOrDefault(safe.baseAppearance.facialHairId)
        val outfitStyle = AvatarCatalog.baseOutfitStyleOrDefault(safe.baseAppearance.baseOutfitStyleId)
        val outfitColor = AvatarCatalog.baseOutfitColorOrDefault(safe.baseAppearance.baseOutfitColorId)
        val accentColor = AvatarCatalog.accentColorOrDefault(safe.baseAppearance.accentColorId)

        val appearance = JSONObject().apply {
            put("skinToneId", skin.id)
            put("skinColor", skin.hexColor)
            put("hairStyleId", hairStyle.id)
            put("hairColorId", hairColor.id)
            put("hairColor", hairColor.hexColor)
            put("eyeColorId", eyeColor.id)
            put("eyeColor", eyeColor.hexColor)
            put("facialHairId", facialHair.id)
            put("baseOutfitStyleId", outfitStyle.id)
            put("baseOutfitColorId", outfitColor.id)
            put("baseOutfitColor", outfitColor.hexColor)
            put("accentColorId", accentColor.id)
            put("accentColor", accentColor.hexColor)
        }

        val equipment = JSONObject().apply {
            put(AvatarSlot.HEAD.jsonKey, safe.equipment.headId ?: JSONObject.NULL)
            put(AvatarSlot.OUTFIT.jsonKey, safe.equipment.outfitId ?: JSONObject.NULL)
            put(AvatarSlot.BACK.jsonKey, safe.equipment.backId ?: JSONObject.NULL)
            put(AvatarSlot.HAND.jsonKey, safe.equipment.handId ?: JSONObject.NULL)
        }

        val scene = JSONObject().apply {
            put("groundStyleId", safe.scene.groundStyleId)
            put("backdropStyleId", safe.scene.backdropStyleId)
        }

        return JSONObject().apply {
            put("schemaVersion", AvatarCatalog.SCHEMA_VERSION)
            put("race", safe.race.id)
            put("gender", safe.gender.id)
            put("level", level.coerceIn(1, 99))
            put("appearance", appearance)
            put("equipment", equipment)
            put("scene", scene)
        }
    }

    fun toViewerJson(config: AvatarConfig, level: Int = 1): String =
        toViewerJsonObject(config, level).toString()

    fun buildUpdateAvatarScript(payloadJson: String): String {
        val quoted = JSONObject.quote(payloadJson)
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        return "window.updateAvatarState($quoted)"
    }
}

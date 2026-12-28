package com.diaadia.app.logic

import com.diaadia.app.data.ExercisePlan
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.data.TimeOfDay
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.formatScaled

enum class TemplateCategory(val label: String, val emoji: String) {
    HEALTH("Salud", "💧"),
    FITNESS("Deporte", "🏃"),
    MIND("Mente", "🧘"),
    LEARNING("Lectura y estudio", "📖"),
    REDUCE("Reducir", "📉"),
    PRODUCTIVITY("Hogar y rutina", "🏡"),
}

data class SmartTemplate(
    val id: String,
    val category: TemplateCategory,
    val name: String,
    val emoji: String,
    val color: Long,
    val summary: String,
    val target: Int,
    val goalType: GoalType = GoalType.MINIMUM,
    val unit: String = "",
    val mode: TrackingMode = TrackingMode.STANDARD,
    val scale: Int = 1,
    val step: Int = 1,
    val timeOfDay: TimeOfDay = TimeOfDay.ANY,
    val cue: String = "",
    val everyNDays: Int = 0,
    val timerMinutes: Int = 0,
    val trackTimes: Boolean = false,
    val subtasks: List<String> = emptyList(),
    val projectName: String = "",
    val projectTarget: Int = 0,
    val workoutPlans: List<WorkoutPlan> = emptyList(),
    val keywords: List<String> = emptyList(),
    val featured: Boolean = false,
    val rpgAttribute: RpgAttribute = RpgAttribute.AUTO,
) {
    fun resolvedAttribute(): RpgAttribute {
        if (rpgAttribute != RpgAttribute.AUTO) return rpgAttribute
        return when {
            mode == TrackingMode.STRENGTH -> RpgAttribute.STR
            mode == TrackingMode.CARDIO -> RpgAttribute.DEX
            mode == TrackingMode.READING -> RpgAttribute.INT
            goalType == GoalType.MAXIMUM || category == TemplateCategory.REDUCE -> RpgAttribute.CON
            category == TemplateCategory.HEALTH -> RpgAttribute.CON
            category == TemplateCategory.FITNESS -> RpgAttribute.STR
            category == TemplateCategory.MIND -> RpgAttribute.WIS
            category == TemplateCategory.LEARNING -> RpgAttribute.INT
            category == TemplateCategory.PRODUCTIVITY -> RpgAttribute.CHA
            else -> RpgAttribute.CON
        }
    }
    fun badges(): List<String> = buildList {
        when (goalType) {
            GoalType.MINIMUM -> {
                val qty = "${formatScaled(target, scale)} $unit".trimEnd()
                add("Meta: $qty/día")
            }
            GoalType.MAXIMUM -> {
                val qty = "${formatScaled(target, scale)} $unit".trimEnd()
                add("Máx. $qty/día")
            }
            GoalType.WEEKLY -> add("$target días/sem")
            GoalType.MONTHLY -> add("$target días/mes")
        }
        when (mode) {
            TrackingMode.READING -> add("📖 Lectura")
            TrackingMode.CARDIO -> add("🏃 Cardio · ritmo")
            TrackingMode.STRENGTH -> add("🏋️ ${workoutPlans.size} rutinas")
            TrackingMode.STANDARD -> Unit
        }
        if (scale > 1) add("Decimales")
        if (timerMinutes > 0) add("⏲ ${timerMinutes}m")
        if (trackTimes || goalType == GoalType.MAXIMUM) add("⏱ Por horas")
        if (everyNDays >= 2) add("Cada $everyNDays días")
        if (subtasks.isNotEmpty()) add("☑️ ${subtasks.size} pasos")
        if (projectTarget > 0) add("🎯 Proyecto")
    }

    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return name.lowercase().contains(q) ||
            summary.lowercase().contains(q) ||
            unit.lowercase().contains(q) ||
            category.label.lowercase().contains(q) ||
            mode.label.lowercase().contains(q) ||
            keywords.any { it.lowercase().contains(q) }
    }

    fun toHabit(today: Long): Habit = Habit(
        name = name,
        emoji = emoji,
        color = color,
        target = target,
        goalType = goalType,
        createdAt = today,
        unit = if (goalType == GoalType.MINIMUM || goalType == GoalType.MAXIMUM) unit else "",
        step = if (goalType == GoalType.MINIMUM || goalType == GoalType.MAXIMUM) step.coerceAtLeast(1) else 1,
        timeOfDay = timeOfDay,
        cue = cue,
        everyNDays = everyNDays,
        subtasks = subtasks,
        timerMinutes = timerMinutes,
        trackTimes = trackTimes || goalType == GoalType.MAXIMUM,
        trackingMode = mode,
        decimalScale = if (goalType == GoalType.MINIMUM || goalType == GoalType.MAXIMUM) scale else 1,
        projectName = if (projectTarget > 0) projectName else "",
        projectTarget = projectTarget,
        projectStart = if (projectTarget > 0) today else 0L,
        workoutPlans = if (mode == TrackingMode.STRENGTH) workoutPlans else emptyList(),
        rpgAttribute = resolvedAttribute(),
    )
}

object WorkoutPresets {
    val FULL_BODY = listOf(
        WorkoutPlan(
            "Full Body",
            listOf(
                ExercisePlan("Sentadilla", 3, 10, 400),
                ExercisePlan("Flexiones / Press", 3, 12, 0),
                ExercisePlan("Remo mancuerna", 3, 12, 160),
                ExercisePlan("Plancha", 3, 45, 0),
            ),
        ),
    )

    val TORSO_PIERNA = listOf(
        WorkoutPlan(
            "Día A · Torso",
            listOf(
                ExercisePlan("Press banca", 4, 8, 400),
                ExercisePlan("Remo con barra", 4, 10, 350),
                ExercisePlan("Press militar", 3, 10, 250),
                ExercisePlan("Dominadas / Jalón", 3, 10, 0),
            ),
        ),
        WorkoutPlan(
            "Día B · Pierna",
            listOf(
                ExercisePlan("Sentadilla", 4, 8, 500),
                ExercisePlan("Peso muerto rumano", 4, 10, 450),
                ExercisePlan("Zancadas", 3, 12, 200),
                ExercisePlan("Plancha abdominal", 3, 45, 0),
            ),
        ),
    )

    val PUSH_PULL_LEGS = listOf(
        WorkoutPlan(
            "Empuje (Push)",
            listOf(
                ExercisePlan("Press banca", 4, 8, 450),
                ExercisePlan("Press inclinado", 3, 10, 300),
                ExercisePlan("Elevaciones laterales", 3, 15, 80),
            ),
        ),
        WorkoutPlan(
            "Tirón (Pull)",
            listOf(
                ExercisePlan("Dominadas / Jalón", 4, 8, 0),
                ExercisePlan("Remo en polea", 4, 10, 400),
                ExercisePlan("Curl bíceps", 3, 12, 120),
            ),
        ),
        WorkoutPlan(
            "Pierna (Legs)",
            listOf(
                ExercisePlan("Sentadilla", 4, 8, 600),
                ExercisePlan("Prensa", 3, 12, 1000),
                ExercisePlan("Gemelos", 3, 15, 300),
            ),
        ),
    )
}

object SmartTemplateCatalog {
    private const val TEAL = 0xFF2E7D6B
    private const val BLUE = 0xFF3F7CAC
    private const val PURPLE = 0xFF8E5BB5
    private const val AMBER = 0xFFD9822B
    private const val ROSE = 0xFFC94F6D
    private const val GREEN = 0xFF5B8C2A
    private const val SLATE = 0xFF607D8B
    private const val CYAN = 0xFF00838F
    private const val INDIGO = 0xFF5C6BC0
    private const val TERRACOTTA = 0xFFAD5D4E
    private const val GOLD = 0xFFB8860B
    private const val BROWN = 0xFF795548

    val ALL: List<SmartTemplate> = listOf(
        // ── SALUD Y CUERPO ─────────────────────────────────────────────
        SmartTemplate(
            id = "water_glasses",
            category = TemplateCategory.HEALTH,
            name = "Beber agua",
            emoji = "💧",
            color = BLUE,
            summary = "8 vasos al día de forma sencilla con contador rápido.",
            target = 8,
            keywords = listOf("hidratación", "vasos", "salud"),
            featured = true,
        ),
        SmartTemplate(
            id = "water_liters",
            category = TemplateCategory.HEALTH,
            name = "Hidratación (litros)",
            emoji = "🫗",
            color = CYAN,
            summary = "Objetivo de 2 L diarios sumando de 0,25 L en 0,25 L.",
            target = 200,
            unit = "L",
            scale = 100,
            step = 25,
            keywords = listOf("agua", "litros", "botella", "decimales"),
        ),
        SmartTemplate(
            id = "sleep_good",
            category = TemplateCategory.HEALTH,
            name = "Dormir bien",
            emoji = "😴",
            color = SLATE,
            summary = "Acostarte a tu hora para descansar con energía.",
            target = 1,
            timeOfDay = TimeOfDay.EVENING,
            cue = "A las 23:00",
            keywords = listOf("sueño", "descanso", "noche"),
            featured = true,
        ),
        SmartTemplate(
            id = "sleep_hours",
            category = TemplateCategory.HEALTH,
            name = "Horas de sueño",
            emoji = "🛌",
            color = INDIGO,
            summary = "Registra cuántas horas duermes con precisión de media hora.",
            target = 80,
            unit = "h",
            scale = 10,
            step = 5,
            timeOfDay = TimeOfDay.MORNING,
            cue = "Al despertar",
            keywords = listOf("dormir", "horas", "descanso"),
        ),
        SmartTemplate(
            id = "medication",
            category = TemplateCategory.HEALTH,
            name = "Medicación / vitaminas",
            emoji = "💊",
            color = TEAL,
            summary = "Controla tus tomas diarias guardando la hora exacta.",
            target = 1,
            unit = "toma",
            timeOfDay = TimeOfDay.MORNING,
            cue = "Con el desayuno",
            trackTimes = true,
            keywords = listOf("pastilla", "suplementos", "salud", "hora"),
        ),
        SmartTemplate(
            id = "fruit_veg",
            category = TemplateCategory.HEALTH,
            name = "Fruta y verdura",
            emoji = "🥗",
            color = GREEN,
            summary = "Suma 3 raciones saludables repartidas en el día.",
            target = 3,
            unit = "raciones",
            keywords = listOf("comida", "dieta", "nutrición", "alimentación"),
        ),
        SmartTemplate(
            id = "skincare",
            category = TemplateCategory.HEALTH,
            name = "Cuidado facial",
            emoji = "🧴",
            color = ROSE,
            summary = "Rutina guiada con checklist de pasos diarios.",
            target = 1,
            timeOfDay = TimeOfDay.MORNING,
            subtasks = listOf("Limpieza facial", "Hidratante", "Protector solar"),
            keywords = listOf("skincare", "piel", "cara", "rutina"),
        ),
        SmartTemplate(
            id = "dental_care",
            category = TemplateCategory.HEALTH,
            name = "Hilo dental y cepillado",
            emoji = "🦷",
            color = BLUE,
            summary = "Higiene bucal completa dos veces al día.",
            target = 2,
            unit = "veces",
            keywords = listOf("dientes", "higiene", "salud"),
        ),

        // ── DEPORTE Y MOVIMIENTO ───────────────────────────────────────
        SmartTemplate(
            id = "move_daily",
            category = TemplateCategory.FITNESS,
            name = "Moverme",
            emoji = "🏃",
            color = AMBER,
            summary = "Cualquier movimiento diario en 1 toque para mantenerte activo.",
            target = 1,
            keywords = listOf("ejercicio", "actividad", "deporte"),
            featured = true,
        ),
        SmartTemplate(
            id = "running",
            category = TemplateCategory.FITNESS,
            name = "Salir a correr",
            emoji = "🏃",
            color = AMBER,
            summary = "Registra km con decimales, tiempo y ritmo automático min/km.",
            target = 50,
            unit = "km",
            mode = TrackingMode.CARDIO,
            scale = 10,
            step = 5,
            keywords = listOf("running", "correr", "cardio", "ritmo", "km"),
            featured = true,
        ),
        SmartTemplate(
            id = "strength_upper_lower",
            category = TemplateCategory.FITNESS,
            name = "Entrenar fuerza",
            emoji = "🏋️",
            color = INDIGO,
            summary = "Plan rotativo Torso / Pierna con series, reps, peso y progresión.",
            target = 1,
            unit = "sesión",
            mode = TrackingMode.STRENGTH,
            workoutPlans = WorkoutPresets.TORSO_PIERNA,
            keywords = listOf("gimnasio", "pesas", "gym", "musculación", "rutina"),
            featured = true,
        ),
        SmartTemplate(
            id = "strength_full_body",
            category = TemplateCategory.FITNESS,
            name = "Fuerza Full Body",
            emoji = "💪",
            color = TERRACOTTA,
            summary = "Sesión completa de cuerpo entero cada 2 días con control de cargas.",
            target = 1,
            unit = "sesión",
            mode = TrackingMode.STRENGTH,
            everyNDays = 2,
            workoutPlans = WorkoutPresets.FULL_BODY,
            keywords = listOf("gimnasio", "casa", "pesas", "entrenamiento"),
        ),
        SmartTemplate(
            id = "strength_ppl",
            category = TemplateCategory.FITNESS,
            name = "Rutina Push / Pull / Legs",
            emoji = "🔥",
            color = ROSE,
            summary = "Plan de 3 sesiones rotativas (Empuje, Tirón y Pierna).",
            target = 1,
            unit = "sesión",
            mode = TrackingMode.STRENGTH,
            workoutPlans = WorkoutPresets.PUSH_PULL_LEGS,
            keywords = listOf("ppl", "gym", "hipertrofia", "fuerza"),
        ),
        SmartTemplate(
            id = "walk_weekly",
            category = TemplateCategory.FITNESS,
            name = "Caminar",
            emoji = "👟",
            color = TEAL,
            summary = "Objetivo flexible de 4 días por semana.",
            target = 4,
            goalType = GoalType.WEEKLY,
            keywords = listOf("pasear", "andar", "pasos"),
            featured = true,
        ),
        SmartTemplate(
            id = "walk_km",
            category = TemplateCategory.FITNESS,
            name = "Caminata por distancia",
            emoji = "🥾",
            color = GREEN,
            summary = "Mide tus paseos en km y tiempo con ritmo y acumulado mensual.",
            target = 40,
            unit = "km",
            mode = TrackingMode.CARDIO,
            scale = 10,
            step = 5,
            keywords = listOf("andar", "senderismo", "cardio", "km"),
        ),
        SmartTemplate(
            id = "cycling",
            category = TemplateCategory.FITNESS,
            name = "Ciclismo",
            emoji = "🚴",
            color = BLUE,
            summary = "Registra salidas en bici con distancia, duración y velocidad media.",
            target = 150,
            unit = "km",
            mode = TrackingMode.CARDIO,
            scale = 10,
            step = 10,
            keywords = listOf("bicicleta", "bici", "cardio", "ruta"),
        ),
        SmartTemplate(
            id = "swimming",
            category = TemplateCategory.FITNESS,
            name = "Natación",
            emoji = "🏊",
            color = CYAN,
            summary = "Controla tus metros o kilómetros nadados y tu ritmo en piscina.",
            target = 10,
            unit = "km",
            mode = TrackingMode.CARDIO,
            scale = 10,
            step = 2,
            keywords = listOf("nadar", "piscina", "agua", "cardio"),
        ),
        SmartTemplate(
            id = "stretching",
            category = TemplateCategory.FITNESS,
            name = "Estirar y movilidad",
            emoji = "🤸",
            color = GOLD,
            summary = "10 minutos guiados con temporizador al despertar o tras entrenar.",
            target = 10,
            unit = "min",
            step = 5,
            timeOfDay = TimeOfDay.MORNING,
            cue = "Al levantarme",
            timerMinutes = 10,
            keywords = listOf("estiramientos", "espalda", "flexibilidad"),
        ),
        SmartTemplate(
            id = "yoga",
            category = TemplateCategory.FITNESS,
            name = "Practicar yoga",
            emoji = "🧘",
            color = PURPLE,
            summary = "20 minutos de práctica con temporizador integrado.",
            target = 20,
            unit = "min",
            step = 5,
            timerMinutes = 20,
            keywords = listOf("pilates", "movilidad", "calma"),
        ),

        // ── MENTE Y BIENESTAR ──────────────────────────────────────────
        SmartTemplate(
            id = "meditate",
            category = TemplateCategory.MIND,
            name = "Meditar",
            emoji = "🧘",
            color = PURPLE,
            summary = "10 minutos de calma con temporizador integrado.",
            target = 10,
            unit = "min",
            step = 5,
            timeOfDay = TimeOfDay.MORNING,
            cue = "Antes del café",
            timerMinutes = 10,
            keywords = listOf("mindfulness", "calma", "ansiedad", "respirar"),
            featured = true,
        ),
        SmartTemplate(
            id = "breathing",
            category = TemplateCategory.MIND,
            name = "Respiración consciente",
            emoji = "🌿",
            color = TEAL,
            summary = "Pausa breve de 5 minutos para bajar pulsaciones.",
            target = 5,
            unit = "min",
            step = 5,
            timerMinutes = 5,
            keywords = listOf("estrés", "calma", "ansiedad", "pausa"),
        ),
        SmartTemplate(
            id = "gratitude",
            category = TemplateCategory.MIND,
            name = "Anotar gratitud",
            emoji = "✍️",
            color = CYAN,
            summary = "Cierra el día reconociendo algo positivo en 1 minuto.",
            target = 1,
            timeOfDay = TimeOfDay.EVENING,
            cue = "Antes de dormir",
            keywords = listOf("diario", "agradecer", "bienestar"),
        ),
        SmartTemplate(
            id = "no_phone_bed",
            category = TemplateCategory.MIND,
            name = "Sin móvil en la cama",
            emoji = "📵",
            color = INDIGO,
            summary = "Desconexión digital 30 minutos antes de dormir.",
            target = 1,
            timeOfDay = TimeOfDay.EVENING,
            cue = "30 min antes de dormir",
            keywords = listOf("pantallas", "descanso", "sueño", "desconexión"),
        ),
        SmartTemplate(
            id = "walk_no_phone",
            category = TemplateCategory.MIND,
            name = "Paseo sin pantallas",
            emoji = "☀️",
            color = AMBER,
            summary = "20 minutos al aire libre para despejar la cabeza.",
            target = 20,
            unit = "min",
            step = 5,
            timeOfDay = TimeOfDay.AFTERNOON,
            timerMinutes = 20,
            keywords = listOf("sol", "aire libre", "desconectar"),
        ),
        SmartTemplate(
            id = "social_connect",
            category = TemplateCategory.MIND,
            name = "Llamar a alguien querido",
            emoji = "❤️",
            color = ROSE,
            summary = "Mantén el contacto 2 días a la semana con familia o amigos.",
            target = 2,
            goalType = GoalType.WEEKLY,
            keywords = listOf("amigos", "familia", "social", "vínculos"),
        ),

        // ── LECTURA Y ESTUDIO ──────────────────────────────────────────
        SmartTemplate(
            id = "read_chapters",
            category = TemplateCategory.LEARNING,
            name = "Leer capítulos",
            emoji = "📖",
            color = GREEN,
            summary = "Avanza por capítulos con progreso del libro actual y fecha estimada.",
            target = 1,
            unit = "capítulos",
            mode = TrackingMode.READING,
            timeOfDay = TimeOfDay.EVENING,
            projectName = "Mi libro actual",
            projectTarget = 12,
            keywords = listOf("libro", "lectura", "capítulo", "leer"),
            featured = true,
        ),
        SmartTemplate(
            id = "read_pages",
            category = TemplateCategory.LEARNING,
            name = "Leer páginas",
            emoji = "📚",
            color = TEAL,
            summary = "20 páginas al día (+5 por toque) con seguimiento de libro de 300 págs.",
            target = 20,
            unit = "págs",
            step = 5,
            mode = TrackingMode.READING,
            timeOfDay = TimeOfDay.EVENING,
            cue = "En la cama",
            projectName = "Mi libro actual",
            projectTarget = 300,
            keywords = listOf("leer", "páginas", "novela", "ensayo"),
        ),
        SmartTemplate(
            id = "read_minutes",
            category = TemplateCategory.LEARNING,
            name = "Leer 15 minutos",
            emoji = "🕯️",
            color = BROWN,
            summary = "Lectura tranquila por tiempo con temporizador integrado.",
            target = 15,
            unit = "min",
            step = 5,
            mode = TrackingMode.READING,
            timeOfDay = TimeOfDay.EVENING,
            timerMinutes = 15,
            keywords = listOf("lectura", "temporizador", "noche"),
        ),
        SmartTemplate(
            id = "study_focus",
            category = TemplateCategory.LEARNING,
            name = "Estudiar / Oposiciones",
            emoji = "🎓",
            color = INDIGO,
            summary = "Sesiones de enfoque con saltos de 15 min y temporizador Pomodoro de 25m.",
            target = 60,
            unit = "min",
            step = 15,
            timerMinutes = 25,
            keywords = listOf("estudio", "universidad", "pomodoro", "concentración"),
        ),
        SmartTemplate(
            id = "language_practice",
            category = TemplateCategory.LEARNING,
            name = "Practicar idioma",
            emoji = "🗣️",
            color = BLUE,
            summary = "15 minutos diarios de inglés u otro idioma con temporizador.",
            target = 15,
            unit = "min",
            step = 5,
            timeOfDay = TimeOfDay.MORNING,
            timerMinutes = 15,
            keywords = listOf("inglés", "idiomas", "duolingo", "hablar"),
        ),
        SmartTemplate(
            id = "instrument",
            category = TemplateCategory.LEARNING,
            name = "Practicar instrumento",
            emoji = "🎵",
            color = PURPLE,
            summary = "20 minutos de música al día con temporizador.",
            target = 20,
            unit = "min",
            step = 5,
            timerMinutes = 20,
            keywords = listOf("guitarra", "piano", "música", "ensayar"),
        ),
        SmartTemplate(
            id = "online_course",
            category = TemplateCategory.LEARNING,
            name = "Formación / Curso",
            emoji = "💻",
            color = SLATE,
            summary = "Dedica 3 días por semana a aprender una nueva habilidad.",
            target = 3,
            goalType = GoalType.WEEKLY,
            keywords = listOf("programar", "curso", "aprender", "clases"),
        ),

        // ── REDUCIR Y CONTROLAR ────────────────────────────────────────
        SmartTemplate(
            id = "screen_time",
            category = TemplateCategory.REDUCE,
            name = "Tiempo de pantalla",
            emoji = "📱",
            color = AMBER,
            summary = "Límite diario de móvil con registro por horas y franjas pico.",
            target = 60,
            goalType = GoalType.MAXIMUM,
            unit = "min",
            step = 15,
            trackTimes = true,
            keywords = listOf("móvil", "redes", "tiktok", "instagram", "reducir"),
            featured = true,
        ),
        SmartTemplate(
            id = "reduce_alcohol",
            category = TemplateCategory.REDUCE,
            name = "Reducir alcohol",
            emoji = "🍷",
            color = ROSE,
            summary = "Control preciso por hora exacta, tiempo de aguante y ahorro estimado.",
            target = 2,
            goalType = GoalType.MAXIMUM,
            unit = "ud",
            trackTimes = true,
            keywords = listOf("cerveza", "vino", "copas", "beber", "dejar", "consumo"),
        ),
        SmartTemplate(
            id = "reduce_smoking",
            category = TemplateCategory.REDUCE,
            name = "Reducir tabaco / vapeo",
            emoji = "🚭",
            color = SLATE,
            summary = "Mide cuánto aguantas entre cada vez y retrasa la 1.ª hora del día.",
            target = 5,
            goalType = GoalType.MAXIMUM,
            unit = "ud",
            trackTimes = true,
            keywords = listOf("fumar", "cigarros", "vaper", "nicotina", "dejar"),
        ),
        SmartTemplate(
            id = "reduce_coffee",
            category = TemplateCategory.REDUCE,
            name = "Reducir cafeína",
            emoji = "☕",
            color = BROWN,
            summary = "Límite de 2 tazas al día con control de horario para dormir mejor.",
            target = 2,
            goalType = GoalType.MAXIMUM,
            unit = "tazas",
            trackTimes = true,
            keywords = listOf("café", "té", "energética", "cafeína"),
        ),
        SmartTemplate(
            id = "reduce_sugar",
            category = TemplateCategory.REDUCE,
            name = "Menos azúcar / dulces",
            emoji = "🍬",
            color = TERRACOTTA,
            summary = "Registra antojos con su hora para detectar en qué franja aparecen.",
            target = 1,
            goalType = GoalType.MAXIMUM,
            unit = "ud",
            trackTimes = true,
            keywords = listOf("chocolate", "bollería", "refresco", "dieta"),
        ),
        SmartTemplate(
            id = "impulse_spending",
            category = TemplateCategory.REDUCE,
            name = "Compras impulsivas",
            emoji = "🛒",
            color = GOLD,
            summary = "Observa cuándo compras por impulso y controla el gasto.",
            target = 0,
            goalType = GoalType.MAXIMUM,
            unit = "compras",
            trackTimes = true,
            keywords = listOf("dinero", "ahorro", "finanzas", "gastar"),
        ),

        // ── HOGAR Y PRODUCTIVIDAD ──────────────────────────────────────
        SmartTemplate(
            id = "morning_routine",
            category = TemplateCategory.PRODUCTIVITY,
            name = "Rutina de mañana",
            emoji = "🌅",
            color = GOLD,
            summary = "Empieza con orden mediante un checklist de 3 pasos sencillos.",
            target = 1,
            timeOfDay = TimeOfDay.MORNING,
            subtasks = listOf("Hacer la cama", "Ventilar la habitación", "Beber un vaso de agua"),
            keywords = listOf("despertar", "mañana", "checklist", "orden"),
        ),
        SmartTemplate(
            id = "tidy_10",
            category = TemplateCategory.PRODUCTIVITY,
            name = "Ordenar 10 minutos",
            emoji = "🧹",
            color = TEAL,
            summary = "Recoge casa con temporizador de 10 min sin agobios.",
            target = 10,
            unit = "min",
            step = 5,
            timeOfDay = TimeOfDay.EVENING,
            timerMinutes = 10,
            keywords = listOf("limpiar", "casa", "hogar", "orden"),
        ),
        SmartTemplate(
            id = "plan_day",
            category = TemplateCategory.PRODUCTIVITY,
            name = "Planificar el día",
            emoji = "📅",
            color = BLUE,
            summary = "Define tus 3 prioridades cada mañana en 2 minutos.",
            target = 1,
            timeOfDay = TimeOfDay.MORNING,
            cue = "Al sentarme a trabajar",
            keywords = listOf("agenda", "tareas", "trabajo", "enfoque"),
        ),
        SmartTemplate(
            id = "cook_home",
            category = TemplateCategory.PRODUCTIVITY,
            name = "Cocinar en casa",
            emoji = "🍳",
            color = GREEN,
            summary = "Prepara tu comida 5 días a la semana para comer mejor y ahorrar.",
            target = 5,
            goalType = GoalType.WEEKLY,
            keywords = listOf("comida", "ahorrar", "recetas", "cena"),
        ),
        SmartTemplate(
            id = "monthly_finances",
            category = TemplateCategory.PRODUCTIVITY,
            name = "Revisar finanzas",
            emoji = "💰",
            color = GOLD,
            summary = "Meta mensual de 4 días al mes para revisar cuentas y ahorro.",
            target = 4,
            goalType = GoalType.MONTHLY,
            keywords = listOf("dinero", "presupuesto", "ahorro", "mensual"),
        ),
        SmartTemplate(
            id = "weekly_cleaning",
            category = TemplateCategory.PRODUCTIVITY,
            name = "Limpieza semanal",
            emoji = "🧺",
            color = CYAN,
            summary = "Checklist semanal de hogar para repartir tareas sin estrés.",
            target = 1,
            goalType = GoalType.WEEKLY,
            subtasks = listOf("Cocina", "Baño", "Aspirar / fregar"),
            keywords = listOf("colada", "casa", "hogar", "lavadora"),
        ),
    )

    val FEATURED: List<SmartTemplate> = ALL.filter { it.featured }

    fun filter(query: String, category: TemplateCategory?): List<SmartTemplate> =
        ALL.filter { (category == null || it.category == category) && it.matches(query) }
}

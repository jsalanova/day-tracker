# Día a Día (`day-tracker`)

Aplicación Android de seguimiento de hábitos construida con **Kotlin**, **Jetpack Compose**, **Room** y **Jetpack Glance**.

## Características principales

- **Seguimiento flexible de hábitos:** metas diarias (mínimo / reducir máximo), semanales, mensuales y cada *N* días, tira interactiva de 7 días, subtareas, temporizador integrado, escudos de racha, pausas individuales y modo vacaciones.
- **Registro horario y aguante:** registra la hora exacta de cada toma (incluido registro retroactivo) para medir cuánto tiempo aguantas entre tomas, tu aguante medio y las franjas horarias pico.
- **Modos especializados:**
  - 📖 **Lectura / Proyectos:** seguimiento por capítulos o páginas con fecha estimada de finalización.
  - 🏃 **Cardio:** registro de distancia y duración con cálculo de ritmo (`min/km`).
  - 🏋️ **Fuerza:** rutinas rotativas (A/B/C), ejercicios, series, repeticiones y progresión de peso.
- **44 plantillas inteligentes:** catálogo buscable por categorías con creación rápida o personalización.
- **🌿 Jardín japonés vivo:** tu constancia hace florecer un jardín interactivo estilo ilustrado con estanque koi, estaciones, acompañantes y estructuras personalizables.
- **🎲 Hoja de personaje estilo Dungeons & Dragons:** los 6 atributos clásicos (*Fuerza, Destreza, Constitución, Inteligencia, Sabiduría y Carisma*), gráfico radar hexagonal, clases dinámicas, misiones y progresión equilibrada a largo plazo.
- **🧩 Widgets moldeables (Todo en uno):** diseñador visual WYSIWYG con bloques activables y reordenables (progreso, KPIs, hábitos interactivos, tira de 7 días, jardín, accesos rápidos y frase diaria).
- **🎨 26 temas visuales:** paletas adaptativas al sistema, claras y oscuras (incluyendo *Medianoche OLED*, *Kanagawa*, *Catppuccin*, *Sakura*, *Nord*, *Gruvbox* y más) con contraste WCAG AA.
- **🔒 Privacidad y copias cifradas:** bloqueo biométrico, diario de estado de ánimo, cápsulas del tiempo, exportación a PDF/CSV y copias de seguridad cifradas locales y automáticas.

## Compilación y pruebas

```bash
# Tests unitarios
./gradlew testDebugUnitTest

# Tests E2E aislados en emulador/dispositivo (sin tocar los datos de la app principal)
./gradlew -PisolatedE2E connectedDebugAndroidTest

# Instalar APK debug
./gradlew installDebug
```

## Publicar una nueva release (GitHub Actions)

Al subir un tag semántico (`vX.Y.Z`), el workflow `.github/workflows/release.yml` ejecuta los tests unitarios, compila y firma el APK de release y crea la GitHub Release automáticamente (la app detecta las nuevas releases desde **Ajustes → Actualizaciones** y una vez al día al abrirla):

```bash
git tag v1.0.0
git push origin v1.0.0
```


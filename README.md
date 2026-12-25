# FLUX

# Архитектура (Clean + MVI)
app/            MainActivity, DI
core/design/    тема, LiquidGlass
core/gl/        общие GL-утилиты
domain/         Project, Layer, Keyframe, EffectParams, use cases (чистый Kotlin)
data/           хранение проектов, доступ к медиа
media/preview/  ExoPlayer
media/export/   Transformer
media/audio/    AudioAnalyzer
effects/glitch/ GlitchSync (GlEffect + GLSL)
effects/tracking/ трекер и отрисовка
feature/editor/ EditorScreen, ViewModel, state, intents

Поток: Intent -> ViewModel -> StateFlow<State> -> Compose.
Звук и трекинг анализируются один раз заранее, поэтому превью и экспорт берут одни и те же данные по времени.

## Зависимости
androidx.media3: media3-exoplayer, media3-effect, media3-transformer, media3-common (одна версия)
io.github.kyant0:backdrop:1.0.6 (Apache 2.0; нужен Compose 1.10+)
androidx.compose.material:material-icons-extended
org.opencv:opencv:4.10.0 (перед использованием OpenCVLoader.initLocal())

## Подключение
preview: player.setVideoEffects(listOf(GlitchEffect(timeline) { state.value.glitch }))
export: EditedMediaItem.Builder(item).setEffects(Effects(emptyList(), listOf(effect)))
Проверьте на устройстве смещение presentationTimeUs в превью относительно позиции плеера.

Оберните экраны в MaterialTheme(colorScheme = darkColorScheme()).

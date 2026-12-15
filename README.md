# Xattot AI

Ovozni matnga aylantirish.

Расшифровка речи в текст прямо на телефоне, без интернета. Kotlin + Jetpack Compose, распознавание на Rust: [tinyasr](https://github.com/dkaraush/tinyasr) и tinylid.

- Диктовка с живым текстом, паузой и работой в фоне
- Расшифровка аудио и видео: из приложения или через «Поделиться»
- Дизайн в стиле iOS: свой набор компонентов в `app/.../ui/kit`, без сторонних библиотек
- Языки загружаются по одному (каждый тянет свою модель на 31–40 МБ, иногда вместе с соседними языками)
- Автоопределение языка; узбекский латиницей, кириллицей и вперемешку с русским
- История с поиском, плеер с подсветкой слова, правка, экспорт TXT и SRT

APK: 2,2–3 МБ, Android 8+. Модели уже квантованы в int4.

![Экраны](screenshots/design.png)

## Сборка

Нужны JDK 17+, Android SDK (platform 37.2, build-tools 37, NDK 30) и Rust с целями Android:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
```

```bash
./gradlew assembleRelease
```

```bash
adb install -r app/build/outputs/apk/release/app-arm64-v8a-release.apk
```

Путь к SDK задаётся в `local.properties` (`sdk.dir=...`). Release подписан debug-ключом: для публикации нужен свой.

## Модули

| Модуль | Что внутри |
| --- | --- |
| `core` | Чистый Kotlin: интерфейсы и логика (диктовка, расшифровка файлов, выбор языка, экспорт), тесты |
| `engine` | JNI-обёртка над tinyasr (`engine/rust`) и реализация `SpeechEngine` |
| `data` | Каталог и загрузка моделей, заметки, настройки, микрофон, декодер файлов |
| `app` | Интерфейс, сборка зависимостей (`AppContainer`), фоновый сервис |

## Как добавить новое

| Задача | Где |
| --- | --- |
| Экран | описать `Screen` и добавить в `screens` (`app/.../ui/Screen.kt`); с иконкой он появится в верхней панели «Записей» |
| Элемент интерфейса | собрать из `ui/kit` (`LargeTitleScreen`, `group`, `Cell`, `IosSwitch`, `SegmentedControl`, `Alert`, `Sheet`, `Menu`); цвета и шрифты в `ui/theme/Theme.kt` |
| Действие с записью (перевод, конспект и т. п.) | `noteActions` в `app/.../ui/note/NoteActions.kt` |
| Формат экспорта | реализовать `Exporter` и добавить в `exporters` (`core/.../Export.kt`) |
| Обработка текста | реализовать `TextProcessor` и подключить в `Settings.textProcessors` |
| Другой движок или сервер | реализовать `SpeechEngine` и подставить в `AppContainer` |
| Другой источник звука | реализовать `Microphone` |
| Модель или своё зеркало | `data/src/main/assets/models.json` (`baseUrl`, `models`) |

## Тесты

```bash
./gradlew :core:test
```

## Лицензия

GPL-3.0 (`LICENSE`). tinyasr и tinylid распространяются по GPL-3.0, поэтому при раздаче приложения нужно открывать его исходный код.

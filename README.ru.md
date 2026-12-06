<div align="center">

<img src="docs/media/icon.png" alt="Melo" width="112" height="112" />

# Melo

**Нативный музыкальный плеер для Android и Desktop с локальным стримингом, встроенным ByeDPI и интерфейсом Material 3 Expressive**

[English](README.md) | Русский

[![Последний релиз](https://img.shields.io/github/v/release/Bebrazui/Melo?style=for-the-badge&color=00875a&label=Release)](https://github.com/Bebrazui/Melo/releases/latest)
[![Скачивания](https://img.shields.io/github/downloads/Bebrazui/Melo/total?style=for-the-badge&color=1a73e8&label=Downloads)](https://github.com/Bebrazui/Melo/releases)
[![Лицензия](https://img.shields.io/github/license/Bebrazui/Melo?style=for-the-badge&color=444746&label=License)](LICENSE)
[![Звёзды](https://img.shields.io/github/stars/Bebrazui/Melo?style=for-the-badge&color=fbbc04&label=Stars)](https://github.com/Bebrazui/Melo/stargazers)

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3ddc84?style=flat-square&logo=android&logoColor=white)](https://github.com/Bebrazui/Melo/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7f52ff?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285f4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Media3](https://img.shields.io/badge/AndroidX-Media3%20ExoPlayer-00875a?style=flat-square)](https://developer.android.com/media/media3)

<br />

[![Скачать APK](https://img.shields.io/badge/%D0%A1%D0%BA%D0%B0%D1%87%D0%B0%D1%82%D1%8C_APK-00875a?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Bebrazui/Melo/releases/latest)
[![Сообщить об ошибке](https://img.shields.io/badge/%D0%A1%D0%BE%D0%BE%D0%B1%D1%89%D0%B8%D1%82%D1%8C_%D0%BE_%D0%B1%D0%B0%D0%B3%D0%B5-444746?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Bebrazui/Melo/issues/new)

</div>

---

## О проекте

Melo — открытый музыкальный плеер для Android (плюс десктопный модуль на Compose Desktop). Поиск треков, извлечение аудиопотоков, DSP-обработка и кэширование происходят прямо на устройстве пользователя без сторонних прокси-серверов.

---

## Основные возможности

### Интерфейс Material 3 Expressive
- Пружинные анимации (`MotionScheme.expressive()`), морфинг кнопок и плавные переходы между экранами.
- Режим вращающейся виниловой пластинки и полноэкранный плеер с палитрой под обложку трека.
- Настраиваемый масштаб интерфейса (75%–135%) для телефонов, планшетов и автомобильных магнитол.

### Локальный стриминг и стабильная сеть
- Извлечение потоков YouTube Music и SoundCloud прямо на устройстве через NewPipe Extractor и InnerTube.
- Автоматическое переключение резервных форматов/CDN (`altAudioUrls`) при сетевых ошибках и кэширование потоков в Room.
- Встроенный нативный **ByeDPI** (C/JNI SOCKS5-прокси) с DNS-over-HTTPS (IPv4 с ротацией адресов) и перезапуском при смене сети Wi-Fi / LTE.

### Аудиодвижок и эффекты
- Плавный равномощностный **кроссфейд** между треками (`0–12 сек`) с предзагрузкой и единым управлением AudioFocus.
- 10-полосный эквалайзер, пресеты, **Pure Acoustic**, 3D Surround, басс-буст, смещение тональности и скорости.

### Медиатека, синхронизация и статистика
- **Синхронизация с YouTube Music**: импорт понравившихся треков (`VLLM`) и личных плейлистов через InnerTube.
- **Облачная синхронизация**: опциональная синхронизация плейлистов и избранного через Appwrite.
- **Офлайн-режим**: фоновый загрузчик с уведомлениями и автосохранением любимых треков.
- **Синхронизированные тексты песен**: караоке-подсветка с перемоткой по клику на строку.
- **Итоги года и Музыкальная карта**: статистика прослушиваний, топ артистов и треков, профиль вкуса.

---

## Скриншоты

<div align="center">
  <img src="docs/media/year_review.png" alt="Итоги года" width="260" />
  <img src="docs/media/year_review_artists.png" alt="Топ артистов" width="260" />
  <img src="docs/media/year_review_tracks.png" alt="Топ треков" width="260" />
</div>

---

## Стек технологий

| Слой | Технологии |
|---|---|
| Интерфейс | Jetpack Compose, Material 3 Expressive, Compose Navigation, Coil |
| Воспроизведение | AndroidX Media3 (ExoPlayer), `MediaSessionService`, кастомный `AudioProcessor` |
| Аудиоэффекты | Equalizer, Virtualizer, двухплеерный кроссфейд |
| Экстракция | NewPipe Extractor, InnerTube API |
| Сеть | OkHttp 4, DNS-over-HTTPS, кастомный `ProxySelector`, IPv4 round-robin |
| Нативный слой | C, CMake, Android NDK, встроенный ByeDPI |
| База данных | Room SQLite, SharedPreferences |
| Десктоп | Compose Multiplatform Desktop (модуль `:desktop`) |

---

## Сборка из исходников

### Требования
- JDK 17+
- Android SDK (Platform 35, Build-Tools 35.0.0)
- Android NDK 27 и CMake 3.22+ (для нативного ByeDPI)

### Команды

```bash
git clone https://github.com/Bebrazui/Melo.git
cd Melo

# Запуск юнит-тестов
./gradlew :app:testGoogleDebugUnitTest

# Сборка debug APK
./gradlew :app:assembleGoogleDebug

# Сборка release APK (Google и RuStore)
./gradlew :app:assembleGoogleRelease :app:assembleRuStoreRelease
```

### Установка через ADB

```bash
adb install -r app/build/outputs/apk/google/release/app-google-release.apk
```

---

## Приватность

Melo выполняет поиск, извлечение потоков и подсчёт статистики локально на устройстве. В приложении нет рекламных SDK и сторонних трекеров.

---

## Лицензия

Проект распространяется под лицензией **GNU Affero General Public License v3.0 (AGPL-3.0)**. Подробнее в файле [LICENSE](LICENSE).

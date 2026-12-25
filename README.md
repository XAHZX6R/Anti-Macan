<div align="center">

<img src="docs/banner.png" alt="Анти-Макан — системный фильтр исполнителей для Android и автомагнитол" width="100%"/>

<br/>

[![Release](https://img.shields.io/github/v/release/XAHZX6R/Anti-Macan?style=for-the-badge&label=APK%20Release&color=198754)](https://github.com/XAHZX6R/Anti-Macan/releases)
[![CI](https://img.shields.io/github/actions/workflow/status/XAHZX6R/Anti-Macan/ci.yml?branch=main&style=for-the-badge&label=Tests%20%26%20Build)](https://github.com/XAHZX6R/Anti-Macan/actions/workflows/ci.yml)
[![Android](https://img.shields.io/badge/Android-8.0%E2%80%9315%20(API%2026%2B)-3DD598?style=for-the-badge&logo=android&logoColor=white)](#установка)
[![APK Size](https://img.shields.io/badge/APK-~37%20KB-2F81F7?style=for-the-badge)](#сборка-из-исходников)
[![Zero Internet](https://img.shields.io/badge/Network-0%20Permissions-E5534B?style=for-the-badge)](#приватность-и-безопасность)
[![License: MIT](https://img.shields.io/badge/License-MIT-F0F6FC?style=for-the-badge)](LICENSE)

**То самое приложение из Reels.**  
Системный фильтр медиасессий для **автомобильных головных устройств (Android ГУ)** и **Android-смартфонов**: как только из любого источника включается трек или фит выбранного исполнителя — приложение мгновенно (`0 мс`) жмёт `Next`, пока не заиграет кто-то другой.

[**📥 Скачать готовый APK (Releases)**](https://github.com/XAHZX6R/Anti-Macan/releases) · [**⚙️ Как установить в машину / на телефон**](#установка) · [**📋 История версий**](CHANGELOG.md)

</div>

---

## ✨ Возможности

- **Огромный тумблер в один тап** — идеально попадать пальцем на ходу на экране автомагнитолы (`1920×720` / `1280×720`) и на обычном смартфоне.
- **Предпрописан `MACAN`, но список полностью ваш** — добавляйте, редактируйте или удаляйте любых исполнителей с клавиатуры; кнопка **«Сброс: MACAN»** возвращает дефолт в одно касание.
- **Ловит в любом регистре, раскладке и на фитах**:
  - `MACAN`, `Macan`, `macan`, `Макан`, `МАКАН` и даже смешанные кириллические/латинские буквы (`MАCАN`);
  - сольные треки, дуэты и гостевые куплеты (`Jakone, A.V.G, MACAN`, `Три дня дождя feat. Macan`, `MACAN & ...`, теги в заголовке `MACAN - ASPHALT 8`);
  - строгое сравнение по границам слов — **ноль ложных срабатываний** на похожие слова (`Macaroni Union` играет спокойно).
- **Проматывает хоть целый альбом подряд за `0 мс`** — автомат `TrackSkipGuard` переключает каждый новый заблокированный трек мгновенно, учитывает задержку обновления тегов Bluetooth AVRCP (`1.2 с`) и сам ставит плеер на паузу, если трек зациклен на `Repeat-1`.
- **Автозапуск с зажиганием и энергонезависимая память** — стартует на раннем `LOCKED_BOOT_COMPLETED` (Direct Boot), хранит состояние тумблера, список артистов и счётчик отбитых треков в `Device-Protected Storage` и удерживает привязку через лёгкий сторожевой сервис против агрессивных штатных киллеров ГУ (Changan, Geely, Haval, Teyes, Topway и др.).
- **Чистый нативный код (~37 КБ APK)** — `0` сторонних библиотек, `0` рекламы, `0` сетевых разрешений (в манифесте физически отсутствует `INTERNET`).

---

## 🎧 Поддерживаемые источники музыки

Фильтр работает на системном уровне через `MediaSessionManager`, поэтому перехватывает управление **независимо от того, откуда идёт звук**:

| Источник | Где работает | Как переключает трек |
| :--- | :--- | :--- |
| **Bluetooth с телефона (A2DP / AVRCP)** | Автомагнитолы ГУ (iPhone / Android пассажира по BT) | Команда `AVRCP Skip Next` прямо в телефон |
| **Яндекс Музыка / Spotify / VK Музыка** | Смартфоны и Android ГУ | `MediaController.TransportControls.skipToNext()` |
| **YouTube Music / Apple Music / Звук / МТС Музыка** | Смартфоны и Android ГУ | `skipToNext()` + резервный `KEYCODE_MEDIA_NEXT` |
| **Apple CarPlay / Android Auto** (`ZLink`, `AutoKit`, `DiPlay`) | Автомагнитолы ГУ | Проброс медиа-команды `Next` в активную сессию |
| **Локальные плееры (`Poweramp`, `AIMP`, `VLC`, USB-флешка, Telegram)** | Смартфоны и Android ГУ | Системный транспорт + аппаратный медиа-ключ |

---

## 🖥️ Интерфейс (Автомагнитола ГУ + Смартфон)

Начиная с версии **v1.2.0**, экран автоматически адаптируется под форм-фактор устройства:
- **Широкий экран ГУ / планшет / ландшафт** — двухколоночная приборная панель.
- **Смартфон (портрет)** — удобная вертикальная раскладка одной колонкой.

<div align="center">
  <img src="docs/ui-preview.png" alt="Интерфейс Анти-Макан на экране автомагнитолы ГУ и на смартфоне" width="100%"/>
</div>

---

## 🚀 Установка

### Вариант 1. На любой Android-смартфон (Android 8.0+)
1. Скачайте свежий **`Anti-Macan.apk`** из раздела [**Releases**](https://github.com/XAHZX6R/Anti-Macan/releases) и установите его.
2. Откройте **«Анти-Макан»**.
3. Нажмите на жёлтую плашку **«⚠ Нажмите сюда один раз, чтобы разрешить чтение медиасессий»** и включите тумблер напротив **«Анти-Макан»** в системном меню *Доступ к уведомлениям*.
4. Готово — включите любой трек `MACAN` в Яндекс Музыке / Spotify / VK Музыке и наблюдайте мгновенный скип.

### Вариант 2. В автомобиль на Android ГУ (Changan, Geely, Haval, Teyes и др.)
1. Установите APK с флешки или по ADB с ноутбука:
   ```bash
   adb install -r Anti-Macan.apk
   ```
2. Выдайте разрешение на чтение медиасессий:
   - либо нажатием на жёлтую плашку внутри приложения;
   - либо **одной командой через ADB** (очень удобно на штатных ГУ, где производитель скрыл системные настройки Android):
     ```bash
     adb shell cmd notification allow_listener com.changan.antimacan/com.changan.antimacan.MediaWatchListenerService
     ```
3. Запустите приложение один раз — автозапуск и память состояний включатся автоматически:
   ```bash
   adb shell am start -n com.changan.antimacan/.MainActivity
   ```

---

## 🛠️ Сборка из исходников

Проект написан на чистой Java без Gradle-монстров и внешних зависимостей — собирается напрямую инструментами Android SDK (`javac`, `aapt2`, `d8`, `zipalign`, `apksigner`) за **2 секунды**, предварительно прогоняя весь набор модульных тестов с флагами `-Xlint:all -Werror`.

### Требования
- **JDK 17** (или JDK 11–21)
- **Android SDK** (`build-tools` и `platforms/android-28+`, переменная `ANDROID_SDK_ROOT` или стандартный путь SDK)

### Запуск тестов и сборка APK одной командой
```bash
git clone https://github.com/XAHZX6R/Anti-Macan.git
cd Anti-Macan
./build.sh
```

Готовый подписанный пакет появится в `dist/Anti-Macan-v1.2.1.apk` (и `dist/Anti-Macan.apk`).

Для подписи собственным релизным ключом передайте переменные окружения:
```bash
KEYSTORE_PATH=/path/to/release.jks \
KEYSTORE_PASS=your_store_pass \
KEY_ALIAS=your_alias \
KEY_PASS=your_key_pass \
./build.sh
```

---

## 🔒 Приватность и безопасность

- **Нет разрешения `android.permission.INTERNET`** — приложение в принципе не имеет доступа в интернет и никуда не отправляет ни список ваших треков, ни аналитику.
- Разрешение `BIND_NOTIFICATION_LISTENER_SERVICE` используется **исключительно** для вызова `MediaSessionManager.getActiveSessions(...)` и чтения тегов текущего трека (`ARTIST` / `ALBUM_ARTIST` / `TITLE`) с отправкой команды `skipToNext()`. Текст личных сообщений и мессенджеров **не читается и не сохраняется**.

---

## 📂 Структура проекта

```text
Anti-Macan/
├── build.sh                                   # Модульные тесты (-Werror) + сборка APK за 2 с
├── CHANGELOG.md                               # История релизов (v1.0.0 -> v1.2.0)
├── docs/                                      # Векторные баннеры и превью интерфейса
└── src/
    ├── main/
    │   ├── AndroidManifest.xml                # Direct Boot, NotificationListener, 0 сетевых прав
    │   ├── res/                               # Векторная адаптивная иконка и ресурсы
    │   └── java/com/changan/antimacan/
    │       ├── MainActivity.java              # Адаптивный UI (ГУ 2 колонки / смартфон 1 колонка)
    │       ├── MediaWatchListenerService.java # Перехват MediaSession + транспортный/аппаратный скип
    │       ├── AntiMacanBootService.java      # Фоновый сторож и авто-rebind (15 с)
    │       ├── BootReceiver.java              # Автостарт по LOCKED_BOOT_COMPLETED / BOOT_COMPLETED
    │       ├── PrefsRepo.java                 # Энергонезависимое хранилище в Device-Protected Storage
    │       └── core/
    │           ├── AntiMacanConfig.java       # Иммутабельная модель конфигурации и миграций
    │           ├── ArtistBlockMatcher.java    # Токен-матчер, гомоглифы, фиты, MACAN <-> Макан
    │           ├── MediaSourceFormatter.java  # Определение названия плеера/источника по пакету
    │           ├── TrackSkipGuard.java        # Автомат мгновенного скипа и защиты от Repeat-1
    │           └── UiLayoutAdvisor.java       # Расчёт геометрии экрана (ГУ / планшет / смартфон)
    └── test/java/com/changan/antimacan/core/
        └── AntiMacanCoreTest.java             # Модульные тесты ядра (96 проверок)
```

---

<details>
<summary><b>🌐 English Summary</b></summary>

**Anti-Macan** is an ultra-lightweight (~30 KB, zero dependencies, zero internet permissions) Android system media-session filter built for both **Android Car Head Units** (`1920×720` / `1280×720`) and **Android Smartphones** (Android 8.0–15).  
Whenever any blocked artist (pre-configured with `MACAN` by default, fully customizable list, case-insensitive, homoglyph-aware, catches solo tracks & features across Bluetooth AVRCP, Spotify, Yandex Music, YouTube Music, Apple Music, VK Music, CarPlay, and Android Auto) starts playing, it instantaneously (`0 ms`) skips to the next track until an allowed artist plays.

Build & run all unit tests in 2 seconds: `./build.sh`.
</details>

---

## 📄 Лицензия

Распространяется под лицензией [MIT](LICENSE). Делайте форки, ставьте друзьям в машины и берегите уши.

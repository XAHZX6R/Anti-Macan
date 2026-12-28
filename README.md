<div align="center">

# АНТИ-МАКАН

**Системный фильтр исполнителей для Android-автомагнитол и смартфонов.**  
Перехватывает треки и фиты выбранных артистов из любого плеера, CarPlay, Android Auto и по Bluetooth AVRCP — и мгновенно (`0 мс`) переключает на следующий.

[![Release](https://img.shields.io/github/v/release/XAHZX6R/Anti-Macan?style=flat-square&label=Release&color=FF5722)](https://github.com/XAHZX6R/Anti-Macan/releases)
[![CI](https://img.shields.io/github/actions/workflow/status/XAHZX6R/Anti-Macan/ci.yml?branch=main&style=flat-square&label=Build%20%26%20Tests)](https://github.com/XAHZX6R/Anti-Macan/actions/workflows/ci.yml)
[![Android](https://img.shields.io/badge/Android-8.0%E2%80%9315%20(API%2026%2B)-1A1C20?style=flat-square)](#установка-на-автомобиль-и-смартфон)
[![APK](https://img.shields.io/badge/APK-~229%20KB-1A1C20?style=flat-square)](#сборка-из-исходников)
[![Permissions](https://img.shields.io/badge/Network-0%20permissions-1A1C20?style=flat-square)](#приватность-и-безопасность)
[![License: MIT](https://img.shields.io/badge/License-MIT-1A1C20?style=flat-square)](LICENSE)

[**Скачать APK**](https://github.com/XAHZX6R/Anti-Macan/releases/latest) · [**Онлайн-установщик (WebADB)**](https://xahzx6r.github.io/Anti-Macan/) · [**История изменений**](CHANGELOG.md)

</div>

---

## Живые скриншоты (`v1.5.1`)

Настоящие снимки интерфейса из Android Emulator (`1920×1080` Android TV, `1920×720` ГУ и `1080×2340` смартфон) — без макетов и рендеров.

### Android TV / Яндекс ТВ (`1920×1080`) — тема `Карбон Gold` + `Титан Sport Line`
![Интерфейс Анти-Макан GT Edition на Android TV 1920x1080](docs/screen-tv-gt.png)

### Менеджер мульти-пресетов («С девушкой» + «С родителями» + готовые GT-паки)
![Анти-Макан — экран мульти-пресетов](docs/screen-presets.png)

### Автомагнитола / головное устройство (`1920×720`)
![Интерфейс Анти-Макан на экране автомагнитолы 1920x720](docs/screen-headunit.png)

### Смартфон: пульт, карточки итогов (классика и GT Edition) и «Настройки и журнал»
<table>
  <tr>
    <td width="50%" align="center"><img src="docs/screen-phone-light.png" alt="Анти-Макан на смартфоне — светлая тема" width="260"/><br/><sub>Пульт (день)</sub></td>
    <td width="50%" align="center"><img src="docs/screen-phone-dark.png" alt="Анти-Макан на смартфоне — тёмная тема" width="260"/><br/><sub>Пульт (ночь)</sub></td>
  </tr>
  <tr>
    <td width="50%" align="center"><img src="docs/screen-share-card.png" alt="Анти-Макан — карточка итогов (классика)" width="260"/><br/><sub>Карточка итогов (классика)</sub></td>
    <td width="50%" align="center"><img src="docs/screen-share-card-gt.png" alt="Анти-Макан GT Edition — карточка итогов Карбон Gold" width="260"/><br/><sub>Карточка GT Edition (Карбон Gold)</sub></td>
  </tr>
  <tr>
    <td colspan="2" align="center"><img src="docs/screen-settings-phone.png" alt="Анти-Макан — настройки, GT Edition и пресеты" width="260"/><br/><sub>Настройки, GT Edition (код устройства) и пресеты</sub></td>
  </tr>
</table>

---

## Возможности

- **Тактильная приборная клавиша-переключатель** — легко попадать на ходу боковым зрением, физический ход и виброотклик, светодиодный индикатор статуса, поддержка кнопок руля и шайбы ГУ (`DPAD` / `Enter`).
- **Компактные чипы блок-листа с `Undo`** — по умолчанию добавлен `MACAN`, но список полностью ваш: добавление, редактирование по тапу на чип, удаление с отменой в течение 5 секунд и кнопка «Сброс: MACAN».
- **Умный поиск без ложных срабатываний**:
  - `MACAN`, `Macan`, `macan`, `Макан`, `МАКАН` и смешанные кириллические/латинские гомоглифы (`MАCАN`);
  - сольные треки и фиты (`Jakone, A.V.G, MACAN`, `feat. Macan`, заголовки `MACAN - ASPHALT 8`);
  - строгие границы слов (`Macaroni Union` играет спокойно).
- **Мгновенный пропуск подряд и защита от `Repeat-1`** — `TrackSkipGuard` листает весь альбом запрещённого артиста за `0 мс`, учитывает задержку обновления тегов Bluetooth AVRCP (`1.2 с`) и ставит трек на паузу, если он зациклен.
- **Автозапуск с зажиганием и защита от киллеров ГУ** — `LOCKED_BOOT_COMPLETED` (Direct Boot), хранение всех состояний в `Device-Protected Storage` и сторожевой `requestRebind` каждые 15 с.
- **Автовыдача доступа с подсказкой для скрытых меню** — кнопка 1-шаговой настройки открывает прямой экран доступа к уведомлениям; если производитель ГУ вырезал его, прямо внутри приложения раскрывается готовая ADB-команда с кнопкой копирования.
- **Чистый пульт и отдельный раздел «Настройки и журнал»** — на главном экране только клавиша, быстрая пауза, живое OLED-табло и блок-лист; всё остальное (автозагрузка, плитка в шторку, виджет, фильтры версий, щелчок реле, обмен списком, тема и журнал) вынесено в `Настройки`.
- **«+ В блок» в 1 тап** — прямо с OLED-табло текущего трека добавляет исполнителя (или даёт выбрать участника фита) и сразу скипает песню.
- **Временная пауза для пассажира** — `1 трек`, `15 мин` или `30 мин` с обратным отсчётом и автовозвратом защиты.
- **Плитка в шторке Android (`Quick Settings Tile`) и виджет `2×1`** — переключение фильтра и счётчик прямо с рабочего стола ГУ или из шторки.
- **Фильтры версий треков** — `Sped Up / Nightcore`, `Slowed + Reverb`, `Remix / Ремиксы`, `Live`.
- **Обмен списками кодом `ANTIMACAN1:...` и карточка итогов PNG (`1080×1350`)** — отправка списка и красивой статистики в Stories/Telegram через системный `ACTION_SEND` без интернета.
- **Тихий щелчок реле (`32 мс`)** — опциональное звуковое подтверждение срабатывания (по умолчанию выключено).
- **Поддержка Android TV / Яндекс ТВ / Google TV** — один универсальный APK работает на автомагнитолах, смартфонах и телевизорах (`LEANBACK_LAUNCHER`, ТВ-баннер `320×180`, крупный `10-foot` фокус пульта ДУ).
- **Мульти-пресеты поверх личного списка (`PresetsActivity`)** — личный список не затирается; можно создавать свои профили (`С девушкой`, `С родителями`, `С детьми` и др.), редактировать состав и включать сразу несколько слоёв одновременно.
- **GT Edition (поддержка автора чаевыми, 1 ключ на 3 устройства)** — палитры `Карбон Gold`, `Кобальт Sport` и `Ламповый Hi-Fi`, стили клавиши `Карбон GT` и `Титан Sport Line`, готовые подборки по `18` артистов и именной шильдик на карточке итогов.
- **Честные цифры**: чистая Java без внешних библиотек, **~229 КБ APK**, `0` рекламы, `0` сетевых разрешений (`INTERNET` отсутствует в манифесте).

---

<a id="gt-edition"></a>
## GT Edition (поддержка автора за чаевые)

Базовый фильтр **«Анти-Макан» бесплатен навсегда**. Если приложение оказалось полезным, можно поддержать автора чаевыми и получить оффлайн-ключ **`AMGT1`**, который активирует **GT Edition сразу на 3 устройствах** (машина + телефон + ТВ):
- **Темы:** `Карбон Gold`, `Кобальт Sport`, `Ламповый Hi-Fi`.
- **Стили главной клавиши:** `Карбон GT` и `Титан Sport Line` (шлифованный титан + световая линия).
- **Готовые подборки (по 18 артистов):** `Кальян & Пацанский чарт`, `Попса & ТикТок-радио`, `Трэп & Автотюн`, `Без Sped Up, Slowed и ремиксов` + одновременное включение любых своих профилей.
- **Именная карточка итогов:** ваш шильдик (например, модель авто) и цвет выбранной темы.

Как активировать: откройте **Настройки → GT Edition**, скопируйте код устройства (`AM-XXXX-XXXX`) и укажите его при отправке чаевых. Полученный ключ вставляется из буфера обмена, из текстового файла или вручную — без интернета и без регистрации.

> Для публикации в RuStore (смартфоны + Android TV), AppGallery, GetApps и F-Droid подготовлен пакет [`store/STORE_LISTING_RU.md`](store/STORE_LISTING_RU.md) и ТВ-баннер [`docs/tv-banner-320x180.png`](docs/tv-banner-320x180.png).

---

## Поддерживаемые источники

Работает на уровне `MediaSessionManager`, поэтому управляет **любым** активным плеером:

| Источник | Платформа | Механизм пропуска |
| :--- | :--- | :--- |
| **Bluetooth A2DP / AVRCP с телефона** | Android ГУ (iPhone / Android пассажира) | `AVRCP Skip Next` в телефон |
| **Яндекс Музыка / Spotify / VK Музыка** | Смартфоны и Android ГУ | `TransportControls.skipToNext()` |
| **YouTube Music / Apple Music / Звук / МТС Музыка** | Смартфоны и Android ГУ | `skipToNext()` + резервный `KEYCODE_MEDIA_NEXT` |
| **Apple CarPlay / Android Auto** (`ZLink`, `AutoKit`, `DiPlay`) | Android ГУ | Команда `Next` в активную сессию |
| **Poweramp / AIMP / VLC / USB / Telegram** | Смартфоны и Android ГУ | Системный транспорт + медиа-ключ |

---

## Установка на автомобиль и смартфон

### Способ 1. Веб-установщик «в 1 клик» по кабелю USB / Android OTG
Без установки программ на компьютер — откройте [**xahzx6r.github.io/Anti-Macan**](https://xahzx6r.github.io/Anti-Macan/) (или локальный `installer/web/index.html`) в **Chrome, Edge или Яндекс.Браузере** с ноутбука или Android-смартфона по кабелю OTG:
1. Выберите свою марку авто в списке (**Changan, Geely, Haval/Tank, Chery/Exeed/Omoda/Jaecoo, Lixiang/Voyah/BYD/Zeekr, Teyes/Topway/FYT**) — появятся точные шаги включения ADB.
2. Нажмите **«Подключить магнитолу и установить»** — браузер сам зальёт APK, выдаст `allow_listener` (не затирая соседние сервисы ГУ через безопасный fallback в `Settings.Secure`), добавит в белый список энергосбережения и запустит фильтр.

Ключи авторизации ADB генерируются эфемерно в оперативной памяти вкладки (WebCrypto RSA-2048) и никуда не сохраняются.

### Способ 2. По Wi-Fi без кабеля (автопоиск IP магнитолы `:5555`)
В папке [`installer/desktop/`](installer/desktop/) лежат готовые 1-клик скрипты, которые сами находят магнитолу в точке доступа телефона/Wi-Fi без ручного ввода IP:
- **Windows:** `Install-Anti-Macan-Windows.bat`
- **macOS:** `Install-Anti-Macan-macOS.command`
- **Linux / CLI:** `./installer/desktop/install-antimacan.sh`

### Способ 3. Обычный смартфон или открытые ГУ (Teyes / Topway / FYT)
1. Скачайте **`Anti-Macan.apk`** из [**Releases**](https://github.com/XAHZX6R/Anti-Macan/releases/latest) и установите.
2. Откройте приложение и нажмите **«Разрешить доступ»** (1 шаг).

### Ручные команды ADB (для опытных)
```bash
adb install -r Anti-Macan.apk
adb shell cmd notification allow_listener com.changan.antimacan/com.changan.antimacan.MediaWatchListenerService
adb shell dumpsys deviceidle whitelist +com.changan.antimacan
adb shell am start -n com.changan.antimacan/.MainActivity
```

---

## Сборка из исходников

Собирается напрямую инструментами Android SDK (`javac`, `aapt2`, `d8`, `zipalign`, `apksigner`) с флагами `-Xlint:all -Werror`, без Gradle и сторонних зависимостей:

```bash
git clone https://github.com/XAHZX6R/Anti-Macan.git
cd Anti-Macan
./scripts/privacy-gate.sh
./build.sh
```

`build.sh` запускает **135** модульных проверок Java-ядра, **5** тестов протокола и безопасности авто-инсталлятора (`node --test`), fail-closed проверку отсутствия сетевых разрешений в APK (`aapt2 dump permissions`) и собирает подписанный пакет в `dist/Anti-Macan-v1.3.0.apk`.

### Строгая релизная сборка (подпись официальным ключом)
```bash
KEYSTORE_PATH=/path/to/antimacan_public_release.jks \
KEY_ALIAS=your_alias \
KEYSTORE_PASS=your_store_pass \
KEY_PASS=your_key_pass \
./build.sh --release
```
В режиме `--release` сборка завершается с ошибкой, если ключ отсутствует или SHA-256 сертификата не совпадает с официальным отпечатком релизов `v1.1.0–v1.2.1` (защита от `INSTALL_FAILED_UPDATE_INCOMPATIBLE`).

---

## Приватность и безопасность

- В Android-приложении **физически отсутствует разрешение `INTERNET`** — проверяется автоматически на каждой сборке и в CI.
- `BIND_NOTIFICATION_LISTENER_SERVICE` используется только для чтения тегов текущего трека (`ARTIST` / `ALBUM_ARTIST` / `TITLE`) и вызова `skipToNext()`. Сообщения мессенджеров не читаются и не сохраняются.
- Веб-инсталлятор работает со строгим CSP (`default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'`), без внешних CDN, аналитики, `localStorage` и inline-скриптов.
- Проверки приватности и CSP вынесены в [`scripts/privacy-gate.sh`](scripts/privacy-gate.sh).

---

## Структура проекта

```text
Anti-Macan/
├── build.sh                          # Тесты (-Werror), permission-gate, сборка и --release проверка подписи
├── scripts/privacy-gate.sh           # Fail-closed гейт приватности, ключей и строгого CSP
├── docs/                             # Реальные скриншоты интерфейса (ГУ + смартфон)
├── installer/
│   ├── web/                          # Автономный WebADB-установщик (USB/OTG, 6 марок авто, строгий CSP)
│   ├── desktop/                      # 1-клик Wi-Fi/USB автосканер (Windows .bat / macOS .command / .sh)
│   └── test/adb-installer.test.mjs   # Тесты ADB-протокола, RSA-2048 подписи и активации
└── src/
    ├── main/java/com/changan/antimacan/
    │   ├── MainActivity.java         # Приборный UI 1A (ГУ + смартфон, Undo, онбординг доступа)
    │   ├── ui/                       # TactileRockerView (Canvas-клавиша) + FlowChipLayout
    │   ├── MediaWatchListenerService.java
    │   ├── AntiMacanBootService.java
    │   ├── BootReceiver.java
    │   ├── PrefsRepo.java
    │   └── core/                     # Чистое ядро + UiThemeTokens + UiLayoutAdvisor
    └── test/java/com/changan/antimacan/core/AntiMacanCoreTest.java
```

## Лицензия

[MIT](LICENSE)

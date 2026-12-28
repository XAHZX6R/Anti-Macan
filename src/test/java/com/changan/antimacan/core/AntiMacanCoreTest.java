package com.changan.antimacan.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Модульные тесты ядра «Анти-Макан»:
 * - регистронезависимый матч MACAN / macan / Macan / Макан / МАКАН / гомоглифы и фиты;
 * - отсутствие ложных срабатываний на похожих словах (Macaroni и др.);
 * - серия мгновенных скипов подряд по плейлисту до первого разрешённого артиста;
 * - редактирование, замена, удаление и сериализация списка исполнителей.
 */
public final class AntiMacanCoreTest {
    private static int passed = 0;

    public static void main(String[] args) {
        testMacanAllCasesHomoglyphsAndFeats();
        testNoFalsePositivesOnOtherArtists();
        testEditableListAddReplaceRemoveAndPersistence();
        testConsecutivePlaylistSkippingUntilAllowedArtist();
        testToggleOffAndStuckRepeatOneProtection();
        testFullLastStateMemoryAndLegacyMigration();
        testMediaSourceFormatterAllKnownAndEdgeCases();
        testUiLayoutAdvisorHeadUnitAndSmartphoneModes();
        testThemeModePersistenceAndUndoInsert();
        testUiThemeTokensContrastAndCockpitDefaults();
        testTrackVersionFilterAndArtistExtraction();
        testBlocklistCodecRoundtripAndFailClosed();
        testTempPauseHistoryTopHitsAndMigration();
        testGtLicenseAndSecurityFailClosed();
        testAllGtThemesContrastAndEffectiveFallback();
        testPresetsAndCustomProfileLimit();
        testTelevisionModeAdvisor();
        System.out.println("ALL ANTI-MACAN TESTS PASSED: " + passed + " checks OK");
    }

    private static void testMacanAllCasesHomoglyphsAndFeats() {
        List<String> def = AntiMacanConfig.defaults().getBlockedArtists();
        assertEquals(1, def.size(), "По умолчанию 1 предпрописанный артист");
        assertEquals("MACAN", def.get(0), "Предпрописан MACAN");

        String[] mustBlockArtists = {
                "MACAN", "macan", "Macan", "mAcAn",
                "МАКАН", "Макан", "макан",
                "MАCАN", // смешанные кириллические А/С и латинские M/N
                "Jakone, A.V.G, MACAN",
                "MACAN & Ramil'",
                "Три дня дождя feat. Macan",
                "X / макан"
        };
        for (String artist : mustBlockArtists) {
            String hit = ArtistBlockMatcher.findMatchedArtist(def, artist, "", "", "Песня");
            assertEquals("MACAN", hit, "Обязан блокировать исполнителя: " + artist);
        }

        // Фиты или название трека в поле title (напр. YouTube / MP3 без тега artist)
        assertEquals("MACAN",
                ArtistBlockMatcher.findMatchedArtist(def, "Unknown", "", "", "MACAN - ASPHALT 8"),
                "Артист в заголовке трека");
        assertEquals("MACAN",
                ArtistBlockMatcher.findMatchedArtist(def, "Баста", "", "", "Трек (feat. Макан)"),
                "Фит в заголовке трека");
    }

    private static void testNoFalsePositivesOnOtherArtists() {
        List<String> def = AntiMacanConfig.defaults().getBlockedArtists();
        assertTrue(ArtistBlockMatcher.findMatchedArtist(def, "OG Buda, GUF", "", "", "1709") == null,
                "OG Buda, GUF не блокируется");
        assertTrue(ArtistBlockMatcher.findMatchedArtist(def, "Mag Luzi", "", "", "монамур") == null,
                "Mag Luzi не блокируется");
        assertTrue(ArtistBlockMatcher.findMatchedArtist(def, "Macaroni Union", "", "", "Weightless") == null,
                "Подстрока внутри длинного слова Macaroni не должна ложно срабатывать");
    }

    private static void testEditableListAddReplaceRemoveAndPersistence() {
        AntiMacanConfig cfg = AntiMacanConfig.defaults()
                .addArtist("  Инстасамка ")
                .addArtist("Анна Асти")
                .addArtist("macan"); // дубль в другом регистре игнорируется
        assertEquals(3, cfg.getBlockedArtists().size(), "3 уникальных артиста в списке");

        assertEquals("Инстасамка",
                ArtistBlockMatcher.findMatchedArtist(cfg.getBlockedArtists(), "ИНСТАСАМКА", "", "", "За деньги да"),
                "Матч добавленного русского артиста в верхнем регистре");
        assertEquals("Анна Асти",
                ArtistBlockMatcher.findMatchedArtist(cfg.getBlockedArtists(), "Филипп Киркоров, анна асти", "", "", "Хобби"),
                "Матч второго артиста из списка в дуэте");

        // Замена дефолтного MACAN на другого исполнителя
        AntiMacanConfig replaced = cfg.replaceArtist(0, "Егор Крид");
        assertTrue(ArtistBlockMatcher.findMatchedArtist(replaced.getBlockedArtists(), "MACAN", "", "", "Кино") == null,
                "После замены MACAN больше не блокируется");
        assertEquals("Егор Крид",
                ArtistBlockMatcher.findMatchedArtist(replaced.getBlockedArtists(), "егор крид", "", "", "Самая самая"),
                "Новый заменённый исполнитель блокируется");

        // Полная очистка списка сохраняется как пустой список (не сбрасывается насильно)
        AntiMacanConfig emptied = AntiMacanConfig.defaults().removeArtistAt(0);
        assertEquals(0, emptied.getBlockedArtists().size(), "Список очищен");
        Map<String, String> savedEmpty = emptied.toMap();
        AntiMacanConfig reloadedEmpty = AntiMacanConfig.fromMap(savedEmpty);
        assertEquals(0, reloadedEmpty.getBlockedArtists().size(), "Очищенный список сохраняется после перезагрузки");

        // Сброс обратно к MACAN
        AntiMacanConfig reset = reloadedEmpty.resetToDefaultMacan();
        assertEquals(Collections.singletonList("MACAN"), reset.getBlockedArtists(), "Возврат дефолтного MACAN");
    }

    private static void testConsecutivePlaylistSkippingUntilAllowedArtist() {
        TrackSkipGuard guard = new TrackSkipGuard();

        // Трек 1: MACAN - Asphalt 8 -> мгновенный SKIP_NEXT
        assertEquals(TrackSkipGuard.Decision.SKIP_NEXT,
                guard.evaluate(true, true, "bt|macan|asphalt 8", "MACAN", 1000L),
                "Трек 1 MACAN -> мгновенный скип");

        // Через 200 мс Bluetooth ещё не обновил метаданные того же Трека 1 -> ждём (NONE)
        assertEquals(TrackSkipGuard.Decision.NONE,
                guard.evaluate(true, true, "bt|macan|asphalt 8", "MACAN", 1200L),
                "Дебаунс того же самого трека 200 мс");

        // Через 350 мс включился Трек 2: MACAN - Кино -> МГНОВЕННЫЙ SKIP_NEXT без ожидания 1.2 с!
        assertEquals(TrackSkipGuard.Decision.SKIP_NEXT,
                guard.evaluate(true, true, "bt|macan|кино", "MACAN", 1350L),
                "Трек 2 MACAN -> мгновенный скип");

        // Через 600 мс включился Трек 3: Макан - Останься -> МГНОВЕННЫЙ SKIP_NEXT!
        assertEquals(TrackSkipGuard.Decision.SKIP_NEXT,
                guard.evaluate(true, true, "bt|макан|останься", "MACAN", 1600L),
                "Трек 3 Макан -> мгновенный скип");

        // Через 850 мс включился Трек 4: Баста - Сансара -> СТОП, играет нормально (NONE)!
        assertEquals(TrackSkipGuard.Decision.NONE,
                guard.evaluate(true, true, "bt|баста|сансара", null, 1850L),
                "Разрешённый артист -> играет спокойно");
    }

    private static void testToggleOffAndStuckRepeatOneProtection() {
        TrackSkipGuard guard = new TrackSkipGuard();
        assertEquals(TrackSkipGuard.Decision.NONE,
                guard.evaluate(false, true, "bt|macan|asphalt 8", "MACAN", 1000L),
                "Когда огромный тумблер ВЫКЛ — ничего не переключается");

        assertEquals(TrackSkipGuard.Decision.NONE,
                guard.evaluate(true, false, "bt|macan|asphalt 8", "MACAN", 1000L),
                "Трек на паузе не переключается");

        long t = 10_000L;
        for (int attempt = 1; attempt <= TrackSkipGuard.MAX_SAME_TRACK_RETRIES; attempt++) {
            assertEquals(TrackSkipGuard.Decision.SKIP_NEXT,
                    guard.evaluate(true, true, "bt|macan|repeat1", "MACAN", t),
                    "Попытка скипа #" + attempt);
            t += TrackSkipGuard.SAME_TRACK_RETRY_MS + 50L;
        }
        assertEquals(TrackSkipGuard.Decision.PAUSE_STUCK_REPEAT,
                guard.evaluate(true, true, "bt|macan|repeat1", "MACAN", t),
                "На 13-й попытке одного зацикленного трека ставится пауза");
    }

    private static void testFullLastStateMemoryAndLegacyMigration() {
        // 1) Миграция состояния v1.0.0 (без новых ключей autostart_enabled / last_skipped_info)
        Map<String, String> legacy = new HashMap<>();
        legacy.put(AntiMacanConfig.KEY_INITIALIZED, "true");
        legacy.put(AntiMacanConfig.KEY_ENABLED, "false");
        legacy.put(AntiMacanConfig.KEY_ARTISTS, "MACAN\nИнстасамка");
        legacy.put(AntiMacanConfig.KEY_SKIPPED_COUNT, "9");

        AntiMacanConfig migrated = AntiMacanConfig.fromMap(legacy);
        assertEquals(false, migrated.isEnabled(), "Восстановлен выключенный тумблер из v1.0.0");
        assertEquals(true, migrated.isAutostartEnabled(), "Автозапуск по умолчанию ВКЛ при миграции");
        assertEquals(Arrays.asList("MACAN", "Инстасамка"), migrated.getBlockedArtists(), "Восстановлен список из v1.0.0");
        assertEquals(9, migrated.getSkippedCount(), "Восстановлен счётчик скипов из v1.0.0");
        assertEquals(AntiMacanConfig.DEFAULT_LAST_SKIPPED, migrated.getLastSkippedInfo(), "Дефолтная строка последнего скипа");

        // 2) Полное сохранение и восстановление всех последних состояний после перезагрузки ГУ
        AntiMacanConfig updated = migrated
                .withEnabled(true)
                .addArtist("Егор Крид")
                .recordSkippedTrack("Пропущен: MACAN — Asphalt 8 (Bluetooth телефон)");

        AntiMacanConfig afterRebootOn = AntiMacanConfig.fromMap(updated.toMap());
        assertEquals(true, afterRebootOn.isEnabled(), "Тумблер ВКЛ сохранён после ребута");
        assertEquals(true, afterRebootOn.isAutostartEnabled(), "Автозапуск ВКЛ сохранён после ребута");
        assertEquals(Arrays.asList("MACAN", "Инстасамка", "Егор Крид"), afterRebootOn.getBlockedArtists(), "Весь список сохранён");
        assertEquals(10, afterRebootOn.getSkippedCount(), "Инкремент счётчика сохранён");
        assertEquals("Пропущен: MACAN — Asphalt 8 (Bluetooth телефон)", afterRebootOn.getLastSkippedInfo(),
                "Последний отбитый трек сохранён после ребута");

        // 3) Сохранение выключенного состояния тумблера и автозапуска
        AntiMacanConfig toggledOff = afterRebootOn.withEnabled(false).withAutostartEnabled(false);
        AntiMacanConfig afterRebootOff = AntiMacanConfig.fromMap(toggledOff.toMap());
        assertEquals(false, afterRebootOff.isEnabled(), "Выключенный тумблер не сбрасывается в ВКЛ после ребута");
        assertEquals(false, afterRebootOff.isAutostartEnabled(), "Флаг автозапуска сохраняется");
    }

    private static void testMediaSourceFormatterAllKnownAndEdgeCases() {
        assertEquals("Медиа", MediaSourceFormatter.friendlySource(null), "Null пакет -> Медиа");
        assertEquals("Медиа", MediaSourceFormatter.friendlySource("   "), "Пустой пакет -> Медиа");
        assertEquals("Bluetooth телефон", MediaSourceFormatter.friendlySource("com.android.bluetooth"), "A2DP/AVRCP Bluetooth");
        assertEquals("Bluetooth телефон", MediaSourceFormatter.friendlySource("com.incall.apps.btmusic"), "ГУ Bluetooth Музыка");
        assertEquals("Яндекс Музыка", MediaSourceFormatter.friendlySource("ru.yandex.music"), "Яндекс Музыка (смартфон)");
        assertEquals("Яндекс Музыка", MediaSourceFormatter.friendlySource("com.siren.player"), "Яндекс Музыка (siren)");
        assertEquals("Spotify", MediaSourceFormatter.friendlySource("com.spotify.music"), "Spotify");
        assertEquals("VK Музыка", MediaSourceFormatter.friendlySource("com.uma.musicvk"), "VK Музыка");
        assertEquals("VK Музыка", MediaSourceFormatter.friendlySource("com.vkontakte.android"), "Клиент VK");
        assertEquals("YouTube Music", MediaSourceFormatter.friendlySource("com.google.android.apps.youtube.music"), "YouTube Music");
        assertEquals("YouTube", MediaSourceFormatter.friendlySource("com.google.android.youtube"), "YouTube");
        assertEquals("Apple Music", MediaSourceFormatter.friendlySource("com.apple.android.music"), "Apple Music");
        assertEquals("Звук", MediaSourceFormatter.friendlySource("com.sberzvuk.app"), "СберЗвук / Звук");
        assertEquals("МТС Музыка", MediaSourceFormatter.friendlySource("ru.mts.music"), "МТС Музыка");
        assertEquals("Telegram", MediaSourceFormatter.friendlySource("org.telegram.messenger"), "Telegram плеер");
        assertEquals("CarPlay", MediaSourceFormatter.friendlySource("com.zjinnova.zlink"), "ZLink CarPlay");
        assertEquals("CarPlay", MediaSourceFormatter.friendlySource("cn.manstep.phonemirrorBox.autokit"), "AutoKit CarPlay");
        assertEquals("Android Auto", MediaSourceFormatter.friendlySource("com.google.android.projection.gearhead"), "Android Auto");
        assertEquals("Poweramp", MediaSourceFormatter.friendlySource("com.maxmpz.audioplayer.poweramp"), "Poweramp");
        assertEquals("AIMP", MediaSourceFormatter.friendlySource("com.aimp.player"), "AIMP");
        assertEquals("VLC", MediaSourceFormatter.friendlySource("org.videolan.vlc"), "VLC");
        assertEquals("org.custom.indieplayer", MediaSourceFormatter.friendlySource("  org.custom.indieplayer  "), "Неизвестный пакет сохраняется");
        assertEquals("Google", MediaSourceFormatter.friendlySource("com.google.android.googlequicksearchbox"), "Google Quick Search");
        assertEquals("BLUETOOTH", MediaSourceFormatter.badgeLabel("com.android.bluetooth"), "Короткий бейдж Bluetooth");
        assertEquals("Я.МУЗЫКА", MediaSourceFormatter.badgeLabel("ru.yandex.music"), "Короткий бейдж Яндекс Музыки");
        assertEquals("INDIEPLAYER", MediaSourceFormatter.badgeLabel("org.custom.indieplayer"), "Короткий бейдж из хвоста пакета");
        assertTrue(MediaSourceFormatter.badgeLabel("com.example.very.long.musicplayername").length() <= 14, "Ограничение длины бейджа");
    }

    private static void testUiLayoutAdvisorHeadUnitAndSmartphoneModes() {
        // Широкие экраны автомобильных ГУ и планшетов -> 2 колонки
        assertEquals(true, UiLayoutAdvisor.isTwoColumnDashboard(1920, 720), "ГУ Changan 1920x720 -> 2 колонки");
        assertEquals(true, UiLayoutAdvisor.isTwoColumnDashboard(1280, 720), "ГУ 1280x720 -> 2 колонки");
        assertEquals(true, UiLayoutAdvisor.isTwoColumnDashboard(680, 800), "Граница планшета 680dp -> 2 колонки");
        // Смартфоны в горизонтальном режиме -> 2 колонки от 560dp
        assertEquals(true, UiLayoutAdvisor.isTwoColumnDashboard(844, 390), "Смартфон горизонтально 844x390 -> 2 колонки");
        assertEquals(true, UiLayoutAdvisor.isTwoColumnDashboard(560, 360), "Граница 560x360 -> 2 колонки");
        assertEquals(false, UiLayoutAdvisor.isTwoColumnDashboard(559, 360), "Узкий ландшафт 559x360 -> 1 колонка");
        // Смартфоны в портретном режиме -> 1 колонка с прокруткой
        assertEquals(false, UiLayoutAdvisor.isTwoColumnDashboard(360, 800), "Смартфон портрет 360x800 -> 1 колонка");
        assertEquals(false, UiLayoutAdvisor.isTwoColumnDashboard(412, 915), "Смартфон портрет 412x915 -> 1 колонка");
        assertEquals(false, UiLayoutAdvisor.isTwoColumnDashboard(679, 900), "Граница 679x900 -> 1 колонка");
        assertEquals(false, UiLayoutAdvisor.isTwoColumnDashboard(0, 0), "Нулевые размеры безопасны");
        assertEquals(false, UiLayoutAdvisor.isTwoColumnDashboard(-100, -200), "Отрицательные размеры безопасны");

        // Рекомендованная высота огромного тумблера
        assertEquals(230, UiLayoutAdvisor.recommendedToggleHeightDp(true, 720), "ГУ 720dp -> тумблер 230dp");
        assertEquals(164, UiLayoutAdvisor.recommendedToggleHeightDp(true, 360), "Низкий ландшафт телефона -> тумблер 164dp");
        assertEquals(196, UiLayoutAdvisor.recommendedToggleHeightDp(false, 844), "Портрет смартфона -> тумблер 196dp");
        assertEquals(168, UiLayoutAdvisor.recommendedToggleHeightDp(false, 580), "Компактный портрет -> тумблер 168dp");
        assertEquals("000", UiLayoutAdvisor.formatOdometer(0), "Одометр 0 -> 000");
        assertEquals("007", UiLayoutAdvisor.formatOdometer(7), "Одометр 7 -> 007");
        assertEquals("042", UiLayoutAdvisor.formatOdometer(42), "Одометр 42 -> 042");
        assertEquals("1234", UiLayoutAdvisor.formatOdometer(1234), "Одометр 1234 -> 1234");
        assertEquals("000", UiLayoutAdvisor.formatOdometer(-5), "Отрицательный одометр безопасен");
        assertEquals(46, UiLayoutAdvisor.recommendedChipHeightDp(true), "Чип на ГУ 46dp");
        assertEquals(42, UiLayoutAdvisor.recommendedChipHeightDp(false), "Чип на смартфоне 42dp");

        // Разделение подписей: смартфон (портрет/ландшафт) vs автомагнитола ГУ
        assertEquals(false, UiLayoutAdvisor.isCarHeadUnit(390, 390, 844, false), "Смартфон портрет != ГУ");
        assertEquals(false, UiLayoutAdvisor.isCarHeadUnit(390, 844, 390, false), "Смартфон ландшафт != ГУ");
        assertEquals(true, UiLayoutAdvisor.isCarHeadUnit(720, 1920, 720, false), "ГУ 1920x720 sw=720 -> ГУ");
        assertEquals(true, UiLayoutAdvisor.isCarHeadUnit(720, 1280, 720, false), "ГУ 1280x720 sw=720 -> ГУ");
        assertEquals(true, UiLayoutAdvisor.isCarHeadUnit(390, 844, 390, true), "UI_MODE_TYPE_CAR -> ГУ");
        assertEquals(false, UiLayoutAdvisor.isCarHeadUnit(0, 412, 915, false), "Fallback без sw: узкий -> смартфон");
        assertEquals(true, UiLayoutAdvisor.isCarHeadUnit(0, 1280, 720, false), "Fallback без sw: широкий -> ГУ");
        assertEquals("Автозагрузка после перезагрузки", UiLayoutAdvisor.autostartLabel(false), "Подпись на смартфоне");
        assertEquals("Автозапуск со стартом ГУ и удержание в фоне", UiLayoutAdvisor.autostartLabel(true), "Подпись на ГУ");
        assertEquals("Настройки скрыты?", UiLayoutAdvisor.hiddenSettingsButtonLabel(false), "Кнопка на смартфоне");
        assertEquals("Меню скрыто на ГУ?", UiLayoutAdvisor.hiddenSettingsButtonLabel(true), "Кнопка на ГУ");

        // Подзаголовок главной клавиши для 0, 1, 2 и 100 исполнителей
        assertEquals("Добавьте исполнителя в блок-лист",
                UiLayoutAdvisor.formatActiveFilterSubtitle(Collections.emptyList()), "0 артистов");
        assertEquals("В блоке: MACAN  ·  мгновенный пропуск",
                UiLayoutAdvisor.formatActiveFilterSubtitle(Collections.singletonList("MACAN")), "1 артист");
        assertEquals("В блоке: MACAN, Егор Крид  ·  автопропуск",
                UiLayoutAdvisor.formatActiveFilterSubtitle(Arrays.asList("MACAN", "Егор Крид")), "2 коротких артиста");
        assertEquals("В блоке: Очень длинное имя… и ещё 1  ·  автопропуск",
                UiLayoutAdvisor.formatActiveFilterSubtitle(Arrays.asList("Очень длинное имя исполнителя", "Второй исполнитель")),
                "2 длинных артиста не ломают счётчик");

        // Проверка работы на списке из 100 синтетических исполнителей
        AntiMacanConfig big = AntiMacanConfig.defaults();
        for (int i = 2; i <= 100; i++) {
            big = big.addArtist(String.format(java.util.Locale.ROOT, "FAKE_Artist_%03d", i));
        }
        assertEquals(100, big.getBlockedArtists().size(), "100 уникальных исполнителей в блок-листе");
        assertEquals("В блоке: MACAN и ещё 99  ·  автопропуск",
                UiLayoutAdvisor.formatActiveFilterSubtitle(big.getBlockedArtists()), "Подпись на кнопке для 100 артистов");
        assertEquals("FAKE_Artist_100",
                ArtistBlockMatcher.findMatchedArtist(big.getBlockedArtists(), "fake_artist_100", "", "", "Test"),
                "Матч 100-го исполнителя в блок-листе");
        assertEquals(100, AntiMacanConfig.fromMap(big.toMap()).getBlockedArtists().size(),
                "Сериализация/восстановление 100 исполнителей");
        assertEquals(12, UiLayoutAdvisor.MOBILE_COLLAPSED_ARTIST_LIMIT, "Лимит свёрнутого списка на смартфоне");

        // Регрессия: подзаголовки главной клавиши не содержат штампов "0 мс" и "интернет"
        List<String> subtitles = Arrays.asList(
                UiLayoutAdvisor.formatActiveFilterSubtitle(Collections.emptyList()),
                UiLayoutAdvisor.formatActiveFilterSubtitle(Collections.singletonList("MACAN")),
                UiLayoutAdvisor.formatActiveFilterSubtitle(Arrays.asList("MACAN", "Егор Крид")),
                UiLayoutAdvisor.formatActiveFilterSubtitle(big.getBlockedArtists()));
        for (String sub : subtitles) {
            String low = sub.toLowerCase(java.util.Locale.ROOT);
            assertEquals(false, low.contains("0 мс"), "Нет '0 мс' в подзаголовке: " + sub);
            assertEquals(false, low.contains("интернет"), "Нет 'интернет' в подзаголовке: " + sub);
        }

        // Русское склонение числительных для карточки итогов и текста шеринга
        int[] nums = {0, 1, 2, 4, 5, 11, 12, 14, 21, 22, 25, 101, 112};
        String[] expected = {"раз", "раз", "раза", "раза", "раз", "раз", "раз", "раз", "раз", "раза", "раз", "раз", "раз"};
        for (int i = 0; i < nums.length; i++) {
            assertEquals(expected[i], UiLayoutAdvisor.russianCountWord(nums[i], "раз", "раза", "раз"),
                    "Склонение для " + nums[i]);
        }
    }

    private static void testThemeModePersistenceAndUndoInsert() {
        AntiMacanConfig def = AntiMacanConfig.defaults();
        assertEquals(AntiMacanConfig.ThemeMode.AUTO, def.getThemeMode(), "По умолчанию тема AUTO");
        assertEquals(AntiMacanConfig.ThemeMode.DARK, def.nextThemeMode().getThemeMode(), "AUTO -> DARK");
        assertEquals(AntiMacanConfig.ThemeMode.LIGHT, def.nextThemeMode().nextThemeMode().getThemeMode(), "DARK -> LIGHT");
        assertEquals(AntiMacanConfig.ThemeMode.AUTO, def.nextThemeMode().nextThemeMode().nextThemeMode().getThemeMode(), "LIGHT -> AUTO");

        // Обратная совместимость со старыми сохранениями без theme_mode
        Map<String, String> legacy = new HashMap<>();
        legacy.put(AntiMacanConfig.KEY_INITIALIZED, "true");
        legacy.put(AntiMacanConfig.KEY_ARTISTS, "MACAN");
        assertEquals(AntiMacanConfig.ThemeMode.AUTO, AntiMacanConfig.fromMap(legacy).getThemeMode(), "Миграция без theme_mode -> AUTO");
        legacy.put(AntiMacanConfig.KEY_THEME_MODE, "BROKEN");
        assertEquals(AntiMacanConfig.ThemeMode.AUTO, AntiMacanConfig.fromMap(legacy).getThemeMode(), "Неизвестная тема -> AUTO");

        AntiMacanConfig lightSaved = def.withThemeMode(AntiMacanConfig.ThemeMode.LIGHT);
        assertEquals(AntiMacanConfig.ThemeMode.LIGHT, AntiMacanConfig.fromMap(lightSaved.toMap()).getThemeMode(), "LIGHT сохраняется");

        // Undo вставка на исходную позицию без дублей
        AntiMacanConfig list = AntiMacanConfig.defaults().addArtist("Инстасамка").addArtist("Егор Крид");
        AntiMacanConfig removed = list.removeArtistAt(1);
        AntiMacanConfig restored = removed.insertArtistAt(1, "Инстасамка");
        assertEquals(Arrays.asList("MACAN", "Инстасамка", "Егор Крид"), restored.getBlockedArtists(), "Undo возвращает артиста на место");
        assertEquals(3, restored.insertArtistAt(0, "инстасамка").getBlockedArtists().size(), "Undo не плодит дубли в другом регистре");
    }

    private static void testUiThemeTokensContrastAndCockpitDefaults() {
        // AUTO: на экране ГУ всегда ночная антибликовая тема, на смартфоне — следует ОС
        assertEquals(true, UiLayoutAdvisor.resolveDarkTheme(AntiMacanConfig.ThemeMode.AUTO, false, true), "ГУ AUTO днём -> DARK");
        assertEquals(false, UiLayoutAdvisor.resolveDarkTheme(AntiMacanConfig.ThemeMode.AUTO, false, false), "Смартфон AUTO днём -> LIGHT");
        assertEquals(true, UiLayoutAdvisor.resolveDarkTheme(AntiMacanConfig.ThemeMode.AUTO, true, false), "Смартфон AUTO ночью -> DARK");
        assertEquals(false, UiLayoutAdvisor.resolveDarkTheme(AntiMacanConfig.ThemeMode.LIGHT, true, true), "Принудительно LIGHT");
        assertEquals(true, UiLayoutAdvisor.resolveDarkTheme(AntiMacanConfig.ThemeMode.DARK, false, false), "Принудительно DARK");

        UiThemeTokens dark = UiThemeTokens.dark();
        UiThemeTokens light = UiThemeTokens.light();
        assertTrue(dark.dark && !light.dark, "Флаги тем корректны");
        assertTrue(dark.chassisBg != light.chassisBg, "Фоны тем различаются");

        // WCAG AA контраст основного и вторичного текста >= 4.5:1
        assertTrue(UiThemeTokens.contrastRatio(dark.textPrimary, dark.panelBg) >= 4.5, "Dark textPrimary contrast");
        assertTrue(UiThemeTokens.contrastRatio(dark.textSecondary, dark.panelBg) >= 4.5, "Dark textSecondary contrast");
        assertTrue(UiThemeTokens.contrastRatio(dark.oledTextPrimary, dark.oledWellBg) >= 4.5, "Dark OLED primary contrast");
        assertTrue(UiThemeTokens.contrastRatio(dark.rockerTextOn, dark.rockerFaceOn) >= 4.5, "Dark rocker ON contrast");
        assertTrue(UiThemeTokens.contrastRatio(dark.onSignalText, dark.signalActive) >= 4.5, "Dark button text contrast");
        assertTrue(UiThemeTokens.contrastRatio(light.textPrimary, light.panelBg) >= 4.5, "Light textPrimary contrast");
        assertTrue(UiThemeTokens.contrastRatio(light.textSecondary, light.panelBg) >= 4.5, "Light textSecondary contrast");
        assertTrue(UiThemeTokens.contrastRatio(light.oledTextPrimary, light.oledWellBg) >= 4.5, "Light OLED primary contrast");
        assertTrue(UiThemeTokens.contrastRatio(light.rockerTextOn, light.rockerFaceOn) >= 4.5, "Light rocker ON contrast");
        assertTrue(UiThemeTokens.contrastRatio(light.rockerTextOff, light.rockerFaceOff) >= 4.5, "Light rocker OFF contrast");
        assertTrue(UiThemeTokens.contrastRatio(light.onSignalText, light.signalActive) >= 3.5, "Light accent button contrast");
    }

    private static void testTrackVersionFilterAndArtistExtraction() {
        assertEquals("Sped Up", TrackVersionFilter.findMatchedVersionLabel(true, false, false, false, "Song (Sped Up)", ""), "Sped Up");
        assertEquals("Sped Up", TrackVersionFilter.findMatchedVersionLabel(true, false, false, false, "Nightcore Mix", ""), "Nightcore");
        assertTrue(TrackVersionFilter.findMatchedVersionLabel(true, false, false, false, "Speedway", "") == null, "Speedway не ложный");
        assertEquals("Slowed", TrackVersionFilter.findMatchedVersionLabel(false, true, false, false, "Track (slowed + reverb)", ""), "Slowed");
        assertEquals("Remix", TrackVersionFilter.findMatchedVersionLabel(false, false, true, false, "Track [Phonk Remix]", ""), "Remix");
        assertEquals("Remix", TrackVersionFilter.findMatchedVersionLabel(false, false, true, false, "Трек (ремикс)", ""), "Ремикс");
        assertEquals("Live", TrackVersionFilter.findMatchedVersionLabel(false, false, false, true, "Track (Live)", ""), "Live в скобках");
        assertEquals("Live", TrackVersionFilter.findMatchedVersionLabel(false, false, false, true, "Track - Live at Arena", ""), "Live after dash");
        assertTrue(TrackVersionFilter.findMatchedVersionLabel(false, false, false, true, "Live Forever", "") == null, "Live Forever не ложный");
        assertTrue(TrackVersionFilter.findMatchedVersionLabel(false, false, false, true, "Alive", "") == null, "Alive не ложный");
        assertTrue(TrackVersionFilter.findMatchedVersionLabel(false, false, false, false, "Song (Sped Up Remix Live)", "") == null, "Флаги выкл");

        List<String> solo = ArtistBlockMatcher.extractIndividualArtists("FAKE_Solo", "Track");
        assertEquals(Collections.singletonList("FAKE_Solo"), solo, "Соло исполнитель");
        List<String> feat = ArtistBlockMatcher.extractIndividualArtists("FAKE_One, FAKE_Two feat. FAKE_Three & FAKE_Four", "Track");
        assertEquals(Arrays.asList("FAKE_One", "FAKE_Two", "FAKE_Three", "FAKE_Four"), feat, "Фит-артисты");
        List<String> fromTitle = ArtistBlockMatcher.extractIndividualArtists("Неизв. исполнитель", "FAKE_TitleArtist — My Song");
        assertEquals(Collections.singletonList("FAKE_TitleArtist"), fromTitle, "Извлечение из заголовка");
    }

    private static void testBlocklistCodecRoundtripAndFailClosed() {
        AntiMacanConfig big = AntiMacanConfig.defaults();
        for (int i = 2; i <= 100; i++) {
            big = big.addArtist("FAKE_Pack_" + i);
        }
        String code = BlocklistCodec.encode(big.getBlockedArtists());
        assertTrue(code.startsWith(BlocklistCodec.PREFIX), "Префикс кода");
        List<String> decoded = BlocklistCodec.decode("Мой список: " + code + " бери!");
        assertEquals(100, decoded.size(), "100 артистов из кода внутри текста");
        assertEquals("MACAN", decoded.get(0), "Первый артист сохранён");
        assertEquals("FAKE_Pack_100", decoded.get(99), "Сотый артист сохранён");

        List<String> plain = BlocklistCodec.decode("FAKE_A, FAKE_B\nfake_a; FAKE_C");
        assertEquals(Arrays.asList("FAKE_A", "FAKE_B", "FAKE_C"), plain, "Обычный текст с дедупликацией");
        assertEquals(0, BlocklistCodec.decode("ANTIMACAN1:%%%INVALID%%%").size(), "Битый код отклоняется fail-closed");
        assertEquals(0, BlocklistCodec.decode("   ").size(), "Пустая строка -> пустой список");
    }

    private static void testTempPauseHistoryTopHitsAndMigration() {
        long now = 1_700_000_000_000L;
        AntiMacanConfig paused = AntiMacanConfig.defaults().withTempPauseMinutes(15, now);
        assertEquals(true, paused.isTempTimedPauseActive(now + 1000L), "Таймер 15 мин активен");
        assertEquals(900, paused.remainingTempPauseSeconds(now), "900 секунд осталось");
        assertEquals(false, paused.isTempTimedPauseActive(now + 15 * 60_000L), "Таймер истёк");
        assertEquals(false, paused.isTempTimedPauseActive(now - 30L * 3600_000L), "Защита от скачка часов >24 ч");

        AntiMacanConfig oneTrack = AntiMacanConfig.defaults().withAllowOneTrack("pkg|macan|song");
        assertEquals(true, oneTrack.isAllowOneTrackActive(), "Режим 1 трека активен");
        assertEquals(false, oneTrack.withClearedTempPause().isAllowOneTrackActive(), "Сброс 1 трека");

        AntiMacanConfig hist = AntiMacanConfig.defaults()
                .withRelayClickEnabled(true)
                .withVersionFilters(true, true, false, true);
        for (int i = 1; i <= 25; i++) {
            String key = (i % 3 == 0) ? "Sped Up" : "MACAN";
            hist = hist.recordSkippedEvent("skip " + i, key, "12:0" + (i % 10) + " · FAKE_" + i);
        }
        assertEquals(25, hist.getSkippedCount(), "Счётчик 25");
        assertEquals(AntiMacanConfig.MAX_HISTORY_ITEMS, hist.getSkipHistory().size(), "Журнал ограничен 20");
        assertEquals("12:05 · FAKE_25", hist.getSkipHistory().get(0), "Последнее событие сверху");
        List<Map.Entry<String, Integer>> top = hist.topHits(2);
        assertEquals("MACAN", top.get(0).getKey(), "Топ 1 — MACAN");
        assertEquals(17, (int) top.get(0).getValue(), "17 срабатываний MACAN");
        assertEquals("Sped Up", top.get(1).getKey(), "Топ 2 — Sped Up");

        AntiMacanConfig reloaded = AntiMacanConfig.fromMap(hist.toMap());
        assertEquals(true, reloaded.isRelayClickEnabled(), "Реле сохранено");
        assertEquals(true, reloaded.isBlockSpedUp(), "SpedUp сохранён");
        assertEquals(true, reloaded.isBlockSlowed(), "Slowed сохранён");
        assertEquals(false, reloaded.isBlockRemix(), "Remix сохранён");
        assertEquals(true, reloaded.isBlockLive(), "Live сохранён");
        assertEquals(20, reloaded.getSkipHistory().size(), "История сохранена");
        assertEquals(17, (int) reloaded.getHitCounts().get("MACAN"), "Хиты сохранены");

        AntiMacanConfig cleared = reloaded.clearStatistics();
        assertEquals(0, cleared.getSkippedCount(), "Статистика очищена");
        assertEquals(0, cleared.getSkipHistory().size(), "История очищена");
        assertEquals(0, cleared.getHitCounts().size(), "Топ очищен");
        assertEquals(Collections.singletonList("MACAN"), cleared.getBlockedArtists(), "Блок-лист сохранён при очистке");
    }

    private static void testGtLicenseAndSecurityFailClosed() {
        String code1 = GtLicenseVerifier.computeDeviceCode("900000001_fake_hu");
        String code2 = GtLicenseVerifier.computeDeviceCode("900000001_fake_hu");
        String codeOther = GtLicenseVerifier.computeDeviceCode("900000002_fake_tv");
        assertTrue(code1.startsWith("AM-") && code1.length() == 12, "Формат кода устройства AM-XXXX-XXXX");
        assertEquals(code1, code2, "Код устройства детерминирован");
        assertTrue(!code1.equals(codeOther), "Разные ANDROID_ID дают разные коды");
        assertEquals(GtLicenseVerifier.normalizeDevice8(code1),
                GtLicenseVerifier.normalizeDevice8(code1.toLowerCase(java.util.Locale.ROOT).replace("-", "")),
                "Нормализация регистра и дефисов");

        // Генерируем тестовую пару ключей EC P-256 в памяти (без касания боевого ключа)
        try {
            java.security.KeyPairGenerator kpg = java.security.KeyPairGenerator.getInstance("EC");
            kpg.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
            java.security.KeyPair kp = kpg.generateKeyPair();
            String pubB64 = java.util.Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());

            String d8 = GtLicenseVerifier.normalizeDevice8(code1);
            String payload = "v1|" + d8 + "|1766900000|CHANGAN UNI-V";
            byte[] payloadBytes = payload.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            java.security.Signature signer = java.security.Signature.getInstance("SHA256withECDSA");
            signer.initSign(kp.getPrivate());
            signer.update(payloadBytes);
            byte[] sigBytes = signer.sign();

            java.util.Base64.Encoder urlEnc = java.util.Base64.getUrlEncoder().withoutPadding();
            String validKey = "AMGT1." + urlEnc.encodeToString(payloadBytes) + "." + urlEnc.encodeToString(sigBytes);

            GtLicenseVerifier.VerificationResult ok =
                    GtLicenseVerifier.verifyWithPublicKey(validKey, code1, pubB64);
            assertEquals(true, ok.isValid(), "Валидный ключ EC P-256 принят");
            assertEquals("CHANGAN UNI-V", ok.getBadge(), "Шильдик извлечён");
            assertEquals(code1, ok.getDeviceCode(), "Код совпал");

            // Чужое устройство отклоняется
            GtLicenseVerifier.VerificationResult wrong =
                    GtLicenseVerifier.verifyWithPublicKey(validKey, codeOther, pubB64);
            assertEquals(false, wrong.isValid(), "Чужое устройство отклонено");
            assertTrue(wrong.getMessage().contains(code1), "Понятное сообщение о другом устройстве");

            // Подмена подписи отклоняется
            byte[] tamperedSig = sigBytes.clone();
            tamperedSig[tamperedSig.length - 1] ^= 0x01;
            String badKey = "AMGT1." + urlEnc.encodeToString(payloadBytes) + "." + urlEnc.encodeToString(tamperedSig);
            assertEquals(false, GtLicenseVerifier.verifyWithPublicKey(badKey, code1, pubB64).isValid(),
                    "Подменённая подпись отклонена");

            // Подмена payload (шильдика) отклоняется
            String forgedPayload = "v1|" + d8 + "|1766900000|FORGED";
            String forgedKey = "AMGT1." + urlEnc.encodeToString(forgedPayload.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    + "." + urlEnc.encodeToString(sigBytes);
            assertEquals(false, GtLicenseVerifier.verifyWithPublicKey(forgedKey, code1, pubB64).isValid(),
                    "Подменённый payload отклонён");

            // Мусорные входы fail-closed
            assertEquals(false, GtLicenseVerifier.verifyWithPublicKey("", code1, pubB64).isValid(), "Пустой ключ");
            assertEquals(false, GtLicenseVerifier.verifyWithPublicKey("AMGT1.bad.key", code1, pubB64).isValid(), "Мусорный ключ");
            assertEquals(false, GtLicenseVerifier.verifyWithPublicKey("INVALID", code1, pubB64).isValid(), "Без префикса");
        } catch (Exception e) {
            throw new AssertionError("Ошибка теста EC P-256: " + e.getMessage(), e);
        }
    }

    private static void testAllGtThemesContrastAndEffectiveFallback() {
        for (AntiMacanConfig.GtTheme gt : AntiMacanConfig.GtTheme.values()) {
            for (boolean dark : new boolean[] {true, false}) {
                UiThemeTokens t = UiThemeTokens.resolve(dark, gt);
                String tag = gt.name() + (dark ? "/dark" : "/light");
                assertTrue(UiThemeTokens.contrastRatio(t.textPrimary, t.panelBg) >= 4.5,
                        tag + " textPrimary contrast");
                assertTrue(UiThemeTokens.contrastRatio(t.textSecondary, t.panelBg) >= 4.5,
                        tag + " textSecondary contrast");
                assertTrue(UiThemeTokens.contrastRatio(t.onSignalText, t.signalActive) >= 4.5,
                        tag + " onSignalText contrast");
                assertTrue(UiThemeTokens.contrastRatio(t.oledTextPrimary, t.oledWellBg) >= 7.0,
                        tag + " oledTextPrimary contrast");
            }
        }

        AntiMacanConfig cfg = AntiMacanConfig.defaults()
                .withGtTheme(AntiMacanConfig.GtTheme.CARBON_GOLD)
                .withRockerStyle(AntiMacanConfig.RockerStyle.TITAN_LINE)
                .withGtCustomBadge("CHANGAN UNI-V");
        // Без валидной лицензии эффективно откатывается к классике
        assertEquals(AntiMacanConfig.GtTheme.BRAUN, cfg.effectiveGtTheme(false), "Без GT тема = BRAUN");
        assertEquals(AntiMacanConfig.RockerStyle.CLASSIC, cfg.effectiveRockerStyle(false), "Без GT клавиша = CLASSIC");
        // С активной лицензией применяются GT-настройки
        assertEquals(AntiMacanConfig.GtTheme.CARBON_GOLD, cfg.effectiveGtTheme(true), "С GT тема = CARBON_GOLD");
        assertEquals(AntiMacanConfig.RockerStyle.TITAN_LINE, cfg.effectiveRockerStyle(true), "С GT клавиша = TITAN_LINE");
        // Миграция устаревшего VU_METER -> TITAN_LINE
        assertEquals(AntiMacanConfig.RockerStyle.TITAN_LINE,
                AntiMacanConfig.RockerStyle.parse("VU_METER"), "Миграция VU_METER -> TITAN_LINE");

        AntiMacanConfig restored = AntiMacanConfig.fromMap(cfg.toMap());
        assertEquals(AntiMacanConfig.GtTheme.CARBON_GOLD, restored.getGtTheme(), "GtTheme сохранена");
        assertEquals(AntiMacanConfig.RockerStyle.TITAN_LINE, restored.getRockerStyle(), "RockerStyle сохранён");
        assertEquals("CHANGAN UNI-V", restored.getGtCustomBadge(), "Шильдик сохранён");
    }

    private static void testPresetsAndCustomProfileLimit() {
        List<ArtistPreset> builtIn = ArtistPreset.builtInPresets();
        assertEquals(4, builtIn.size(), "4 встроенных GT-пака");
        assertEquals(18, builtIn.get(0).getArtists().size(), "В чарт-паке 18 артистов");
        assertEquals(true, builtIn.get(0).isRequiresGt(), "GT-пак помечен requiresGt");
        assertEquals(true, builtIn.get(3).isBlockSpedUp(), "Пак без ускорений включает Sped Up");

        // Сценарий владельца: личный список MACAN не затирается, включаем С девушкой + С родителями + GT-пак!
        AntiMacanConfig cfg = AntiMacanConfig.defaults()
                .addCustomPreset("С девушкой", Arrays.asList("FAKE_GIRL_1", "MACAN"), false, false, false, false, 1700000001000L, true, true)
                .addCustomPreset("С родителями", Arrays.asList("FAKE_PARENTS_1", "FAKE_PARENTS_2"), false, false, true, false, 1700000002000L, true, true)
                .togglePresetEnabled("gt-pure-originals", true);

        // Личный список не затёрт!
        assertEquals(Collections.singletonList("MACAN"), cfg.getBlockedArtists(), "Личный список не затирается пресетами");
        assertEquals(2, cfg.getCustomPresets().size(), "2 пользовательских профиля");
        assertEquals(3, cfg.effectiveEnabledPresets(true).size(), "В GT активны все 3 слоя одновременно");
        List<String> mergedGt = cfg.effectiveBlockedArtists(true);
        assertEquals(4, mergedGt.size(), "Объединение без дубликатов: MACAN, FAKE_GIRL_1, FAKE_PARENTS_1, FAKE_PARENTS_2");
        assertEquals(true, cfg.effectiveBlockRemix(true), "Remix активен от пресета С родителями");
        assertEquals(true, cfg.effectiveBlockSpedUp(true), "Sped Up активен от GT-пака");

        // В бесплатном режиме: GT-пак не подмешивается, активен максимум 1 свой профиль
        assertEquals(1, cfg.effectiveEnabledPresets(false).size(), "Без GT активен 1 свой профиль");
        assertEquals(2, cfg.effectiveBlockedArtists(false).size(), "Без GT: MACAN + 1-й свой профиль");
        assertEquals(false, cfg.effectiveBlockSpedUp(false), "Без GT Sped Up от GT-пака не активен");

        // Выключаем "С родителями" -> остаются MACAN + "С девушкой" + gt-pure-originals (Remix ещё true от GT-пака)
        String parentsId = cfg.getCustomPresets().get(1).getId();
        String girlId = cfg.getCustomPresets().get(0).getId();
        AntiMacanConfig withoutParents = cfg.togglePresetEnabled(parentsId, true);
        assertEquals(2, withoutParents.effectiveBlockedArtists(true).size(), "После выключения осталось 2 артиста");
        assertEquals(true, withoutParents.effectiveBlockRemix(true), "Remix активен от gt-pure-originals");
        AntiMacanConfig withoutPure = withoutParents.togglePresetEnabled("gt-pure-originals", true);
        assertEquals(false, withoutPure.effectiveBlockRemix(true), "После выключения gt-pure-originals Remix = false");
        assertEquals(false, withoutPure.effectiveBlockSpedUp(true), "После выключения gt-pure-originals Sped Up = false");

        // Редактирование состава профиля сохраняет id и включённость
        AntiMacanConfig edited = withoutParents.updateCustomPreset(
                girlId, "С женой", Arrays.asList("FAKE_WIFE_1", "FAKE_WIFE_2"), true, false, false, false);
        assertEquals("С женой", edited.getCustomPresets().get(0).getName(), "Имя профиля обновлено");
        assertTrue(edited.effectiveBlockedArtists(true).contains("FAKE_WIFE_2"), "Новый артист из профиля активен");
        assertEquals(true, edited.isPresetEnabled(girlId, true), "Состояние ВКЛ сохранилось при редактировании");

        // Сохранение и восстановление из Map
        AntiMacanConfig reloaded = AntiMacanConfig.fromMap(edited.toMap());
        assertEquals(2, reloaded.getCustomPresets().size(), "Свои профили восстановлены");
        assertEquals(2, reloaded.effectiveEnabledPresets(true).size(), "Активные слои восстановлены");
        assertTrue(reloaded.effectiveBlockedArtists(true).contains("FAKE_WIFE_1"), "Эффективный список восстановлен");

        // Проверка лимита 12 пользовательских пресетов
        AntiMacanConfig many = reloaded;
        for (int i = 3; i <= 15; i++) {
            many = many.saveCurrentAsCustomPreset("Пресет " + i, 1700000002000L + i);
        }
        assertEquals(ArtistPreset.MAX_CUSTOM_PRESETS, many.getCustomPresets().size(),
                "Лимит пользовательских пресетов = 12");

        AntiMacanConfig removed = reloaded.removeCustomPreset(girlId);
        assertEquals(1, removed.getCustomPresets().size(), "Удаление профиля");
        assertEquals(false, removed.isPresetEnabled(girlId, true), "Удалённый профиль выключен");
    }

    private static void testTelevisionModeAdvisor() {
        assertEquals(true, UiLayoutAdvisor.isTelevision(true, false), "TV UI mode");
        assertEquals(true, UiLayoutAdvisor.isTelevision(false, true), "Leanback feature");
        assertEquals(false, UiLayoutAdvisor.isTelevision(false, false), "Не ТВ");
        assertEquals("Автозапуск при включении ТВ и удержание в фоне",
                UiLayoutAdvisor.autostartLabel(false, true), "Подпись автозапуска на ТВ");
        assertEquals("Меню скрыто на ТВ?",
                UiLayoutAdvisor.hiddenSettingsButtonLabel(false, true), "Подпись скрытого меню на ТВ");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAIL: " + msg);
        }
        passed++;
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAIL: " + msg + " | expected=" + expected + ", actual=" + actual);
        }
        passed++;
    }
}

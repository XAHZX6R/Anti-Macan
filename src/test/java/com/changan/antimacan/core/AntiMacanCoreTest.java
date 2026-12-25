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

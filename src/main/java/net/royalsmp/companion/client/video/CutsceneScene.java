package net.royalsmp.companion.client.video;

/**
 * Pure-Java cinematic cutscene definition inspired by Vanilla Progression: Deep Freeze
 * and Story Cutscenes (MIT). Zero native dependencies — safe on Android ARM64 & PC.
 */
public final class CutsceneScene {
    public final String id;
    public final String title;
    public final String subtitle;
    public final String caption;
    public final long durationMs;
    public final long flashAtMs;
    public final long shakeAtMs;
    public final float shakeStrength;
    public final boolean letterbox;
    public final int accentRgb;
    public final boolean skippable;

    public CutsceneScene(
            String id,
            String title,
            String subtitle,
            String caption,
            long durationMs,
            long flashAtMs,
            long shakeAtMs,
            float shakeStrength,
            boolean letterbox,
            int accentRgb
    ) {
        this(id, title, subtitle, caption, durationMs, flashAtMs, shakeAtMs, shakeStrength, letterbox, accentRgb, false);
    }

    public CutsceneScene(
            String id,
            String title,
            String subtitle,
            String caption,
            long durationMs,
            long flashAtMs,
            long shakeAtMs,
            float shakeStrength,
            boolean letterbox,
            int accentRgb,
            boolean skippable
    ) {
        this.id = sanitizeId(id);
        this.title = sanitizeText(title, 64);
        this.subtitle = sanitizeText(subtitle, 96);
        this.caption = sanitizeText(caption, 140);
        this.durationMs = Math.max(1_500L, Math.min(durationMs, 120_000L));
        this.flashAtMs = flashAtMs;
        this.shakeAtMs = shakeAtMs;
        this.shakeStrength = Math.max(0.0f, Math.min(shakeStrength, 16.0f));
        this.letterbox = letterbox;
        this.accentRgb = accentRgb & 0xFFFFFF;
        this.skippable = skippable;
    }

    public static CutsceneScene builtIn(String rawId, long overrideDurationMs) {
        String id = sanitizeId(rawId);
        return switch (id) {
            case "df_act1_chase" -> new CutsceneScene(
                    "df_act1_chase",
                    "",
                    "",
                    "",
                    overrideDurationMs > 0 ? overrideDurationMs : 5_600L,
                    -1L,
                    -1L,
                    0.0f,
                    true,
                    0x38BDF8,
                    true
            );
            case "df_act2_jump" -> new CutsceneScene(
                    "df_act2_jump",
                    "",
                    "",
                    "",
                    overrideDurationMs > 0 ? overrideDurationMs : 5_000L,
                    -1L,
                    3_800L,
                    5.0f,
                    true,
                    0x60A5FA,
                    true
            );
            case "df_act3_orb" -> new CutsceneScene(
                    "df_act3_orb",
                    "",
                    "",
                    "",
                    overrideDurationMs > 0 ? overrideDurationMs : 5_000L,
                    4_400L,
                    3_600L,
                    6.5f,
                    true,
                    0x7DD3FC,
                    true
            );
            case "df_act4_void_hello" -> new CutsceneScene(
                    "df_act4_void_hello",
                    "HELLO.",
                    "",
                    "",
                    overrideDurationMs > 0 ? overrideDurationMs : 2_600L,
                    -1L,
                    -1L,
                    0.0f,
                    false,
                    0x0F172A,
                    true
            );
            case "df_act4_void_ask" -> new CutsceneScene(
                    "df_act4_void_ask",
                    "WOULD YOU LIKE TO TRY AGAIN?",
                    "",
                    "",
                    overrideDurationMs > 0 ? overrideDurationMs : 3_200L,
                    -1L,
                    -1L,
                    0.0f,
                    false,
                    0x0F172A,
                    true
            );
            case "df_act5_skydive" -> new CutsceneScene(
                    "df_act5_skydive",
                    "",
                    "",
                    "",
                    overrideDurationMs > 0 ? overrideDurationMs : 6_200L,
                    5_600L,
                    -1L,
                    0.0f,
                    true,
                    0xF59E0B,
                    true
            );
            case "boss_intro" -> new CutsceneScene(
                    "boss_intro",
                    "THE GUARDIAN",
                    "It has waited a long time for you",
                    "Prepare your squad — the ground begins to tremble.",
                    overrideDurationMs > 0 ? overrideDurationMs : 9_500L,
                    4_500L,
                    4_400L,
                    7.5f,
                    true,
                    0xEF4444,
                    false
            );
            case "area_reveal" -> new CutsceneScene(
                    "area_reveal",
                    "A NEW LAND",
                    "Royal SMP Frontier",
                    "Nobody has walked here for a hundred years.",
                    overrideDurationMs > 0 ? overrideDurationMs : 12_000L,
                    -1L,
                    -1L,
                    0.0f,
                    true,
                    0xF59E0B,
                    false
            );
            case "altar_awakening" -> new CutsceneScene(
                    "altar_awakening",
                    "ALTAR AWAKENED",
                    "Ancient Energy Rising",
                    "The sky fractures as the seal breaks apart...",
                    overrideDurationMs > 0 ? overrideDurationMs : 10_000L,
                    3_800L,
                    3_500L,
                    10.0f,
                    true,
                    0xA855F7,
                    false
            );
            default -> new CutsceneScene(
                    id,
                    "ROYAL SMP",
                    "Companion Link Active",
                    "Adaptive Cinematic Sequence: " + id,
                    overrideDurationMs > 0 ? overrideDurationMs : 8_000L,
                    -1L,
                    -1L,
                    0.0f,
                    true,
                    0x38BDF8,
                    false
            );
        };
    }

    public static String sanitizeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return "tutorial_intro";
        }
        String cleaned = raw.replaceAll("[^a-zA-Z0-9_-]", "");
        if (cleaned.isEmpty()) {
            return "tutorial_intro";
        }
        return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
    }

    public static String sanitizeText(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replace("|", " ").replace("\n", " ").replace("\r", " ").trim();
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) : cleaned;
    }
}

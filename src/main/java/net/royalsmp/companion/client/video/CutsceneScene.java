package net.royalsmp.companion.client.video;

/**
 * Pure-Java cinematic cutscene definition inspired by Story Cutscenes (MIT)
 * and Soulrend Act 1 ("Awoken But Lost").
 * Zero native dependencies — safe on both Android ARM64 (MojoLauncher) and PC.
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
        this.id = sanitizeId(id);
        this.title = sanitizeText(title, 64);
        this.subtitle = sanitizeText(subtitle, 96);
        this.caption = sanitizeText(caption, 140);
        this.durationMs = Math.max(2_000L, Math.min(durationMs, 120_000L));
        this.flashAtMs = flashAtMs;
        this.shakeAtMs = shakeAtMs;
        this.shakeStrength = Math.max(0.0f, Math.min(shakeStrength, 16.0f));
        this.letterbox = letterbox;
        this.accentRgb = accentRgb & 0xFFFFFF;
    }

    public static CutsceneScene builtIn(String rawId, long overrideDurationMs) {
        String id = sanitizeId(rawId);
        return switch (id) {
            case "story_act1_chase" -> new CutsceneScene(
                    "story_act1_chase",
                    "ACT I — RUN",
                    "Something Hunts You in the Dark",
                    "Keep moving... the sanctum door is just ahead.",
                    overrideDurationMs > 0 ? overrideDurationMs : 5_200L,
                    -1L,
                    1_200L,
                    3.0f,
                    true,
                    0xEF4444
            );
            case "story_act2_relic" -> new CutsceneScene(
                    "story_act2_relic",
                    "ACT II — THE RELIC",
                    "An Ancient Seal Pulses",
                    "You reach out and touch the glowing core...",
                    overrideDurationMs > 0 ? overrideDurationMs : 5_000L,
                    -1L,
                    2_600L,
                    4.5f,
                    true,
                    0xA855F7
            );
            case "story_act3_fracture" -> new CutsceneScene(
                    "story_act3_fracture",
                    "AWOKEN BUT LOST",
                    "The Realms of Soulrendia",
                    "The floor shatters into light — hold on!",
                    overrideDurationMs > 0 ? overrideDurationMs : 4_600L,
                    2_100L,
                    600L,
                    12.0f,
                    true,
                    0xF59E0B
            );
            case "story_opening" -> new CutsceneScene(
                    "story_opening",
                    "THE REALMS",
                    "Awoken But Lost",
                    "You've found yourself in a world of treasures and danger.",
                    overrideDurationMs > 0 ? overrideDurationMs : 13_500L,
                    8_800L,
                    7_200L,
                    10.5f,
                    true,
                    0xF59E0B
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
                    0xEF4444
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
                    0xF59E0B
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
                    0xA855F7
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
                    0x38BDF8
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

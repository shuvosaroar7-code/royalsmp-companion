package net.royalsmp.companion.client.updater;

/**
 * Modular configuration placeholder for v1.1 Encrypted Asset Sync (AES-256-GCM)
 * and Silent PreLaunch Updates.
 *
 * SECURITY RULE: NEVER place a GitHub Private Repo token inside the client JAR.
 * All tokens stay strictly inside server-side CompanionBridge.kite.kts config.
 */
public final class SilentUpdaterConfig {
    private SilentUpdaterConfig() {}

    /** Enabled in v1.1 once manifest endpoint & asset CDN are live. */
    public static final boolean AUTO_ASSET_SYNC_ENABLED = false;

    /** Maximum cache size for local downloaded encrypted media bundles (in MB). */
    public static final int MAX_LOCAL_CACHE_MB = 64;

    /** Local folder relative to .minecraft/config/royalsmp_companion/ */
    public static final String ASSET_FOLDER_NAME = "assets";

    /**
     * Detects Android/ARM64 environments (such as MojoLauncher / PojavLauncher)
     * so media decoding and resolution automatically scale down for smooth FPS.
     */
    public static boolean isMobileEnvironment() {
        String arch = System.getProperty("os.arch", "").toLowerCase();
        String vmName = System.getProperty("java.vm.name", "").toLowerCase();
        String pojavEnv = System.getenv("POJAV_RENDERER");
        String mojoEnv = System.getenv("MOJO_RENDERER");
        return arch.contains("aarch64")
                || arch.contains("arm")
                || vmName.contains("dalvik")
                || pojavEnv != null
                || mojoEnv != null;
    }

    public static String getPlatformTag() {
        return isMobileEnvironment() ? "mobile" : "pc";
    }

    public static String getSafeArch() {
        String arch = System.getProperty("os.arch", "unknown");
        return arch.replaceAll("[^a-zA-Z0-9._-]", "");
    }
}

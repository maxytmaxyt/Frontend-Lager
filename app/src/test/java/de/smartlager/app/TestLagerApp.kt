package de.smartlager.app

/**
 * Robolectric test Application subclass that preserves [LagerApp.getContext]
 * while skipping WorkManager scheduling and background asset DB initialization.
 */
class TestLagerApp : LagerApp() {
    override fun onInitializeBackgroundServices() {
        // Intentionally disabled in local unit/Robolectric tests
    }
}

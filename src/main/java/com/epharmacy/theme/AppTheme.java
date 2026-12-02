
package com.epharmacy.theme;

import com.epharmacy.util.ThemeManager;

public final class AppTheme {

    private AppTheme() {
        // Prevent instantiation.
    }

    public static void setup() {
        ThemeManager.setTheme("CLAIR");
    }
}

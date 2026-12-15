package com.signboard.design;

import java.util.Locale;
import java.util.regex.Pattern;

/** sRGB hex colours and WCAG 2 contrast ratios. */
public final class Contrast {
    private Contrast() {}

    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");

    /** "#1f6a19" or "1F6A19" → "#1F6A19"; anything else → null. */
    public static String normalise(String hex) {
        if (hex == null) return null;
        String h = hex.strip();
        if (!h.startsWith("#")) h = "#" + h;
        return HEX.matcher(h).matches() ? h.toUpperCase(Locale.ROOT) : null;
    }

    public static boolean isHex(String hex) {
        return hex != null && HEX.matcher(hex).matches();
    }

    /** WCAG relative luminance. */
    public static double luminance(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + i * 2, 3 + i * 2), 16) / 255.0;
            c[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    /** WCAG contrast ratio, 1 to 21. */
    public static double ratio(String a, String b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Body text needs 4.5:1 (WCAG AA). */
    public static final double TEXT = 4.5;
    /** Large text and the edges of controls need 3:1. */
    public static final double UI = 3.0;
}

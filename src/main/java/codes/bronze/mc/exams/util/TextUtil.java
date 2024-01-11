package codes.bronze.mc.exams.util;

import java.util.regex.Pattern;

public final class TextUtil {

    private TextUtil() {
        throw new IllegalStateException("Cannot instantiate static utility class");
    }
    private static final Pattern AMPERSAND_PATTERN = Pattern.compile("&[0-9A-FL]", Pattern.CASE_INSENSITIVE);

    public static boolean isLegacy(final String text) {
        return AMPERSAND_PATTERN.matcher(text).find();
    }

}

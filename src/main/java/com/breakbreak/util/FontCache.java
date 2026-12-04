package main.java.com.breakbreak.util;

import java.awt.Font;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class FontCache {

    private static final Map<String, Font> CACHE = new HashMap<>();

    private FontCache() {
    }

    public static Font getFont(String path) {
        if (path == null) {
            return null;
        }
        if (CACHE.containsKey(path)) {
            return CACHE.get(path);
        }
        try (InputStream is = FontCache.class.getResourceAsStream(path)) {
            if (is != null) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, is);
                CACHE.put(path, font);
                return font;
            }
        } catch (Exception e) {
            System.err.println("No se pudo cargar la fuente " + path + ": " + e.getMessage());
        }
        return null;
    }
}
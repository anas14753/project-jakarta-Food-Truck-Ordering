package com.foodtruck.web;

import jakarta.servlet.ServletContext;

import java.net.MalformedURLException;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Maps a menu item name to its local photo under {@code /static/images/menu/}.
 * The item name is turned into a lowercase, hyphenated file name, and the
 * placeholder is used when no matching photo exists (for example for an item
 * added later in admin).
 */
public final class MenuImages {

    static final String FOLDER = "/static/images/menu/";
    static final String PLACEHOLDER = "placeholder.svg";

    private MenuImages() {
    }

    /**
     * JSTL function entry point: returns the context-relative image path for an item.
     */
    public static String imagePath(String itemName, ServletContext servletContext) {
        return resolve(itemName, fileName -> exists(servletContext, fileName));
    }

    static String resolve(String itemName, Predicate<String> fileExists) {
        String slug = slug(itemName);
        if (slug.isEmpty()) {
            return FOLDER + PLACEHOLDER;
        }
        String fileName = slug + ".jpg";
        return fileExists.test(FOLDER + fileName) ? FOLDER + fileName : FOLDER + PLACEHOLDER;
    }

    static String slug(String itemName) {
        if (itemName == null) {
            return "";
        }
        return itemName.toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    private static boolean exists(ServletContext servletContext, String path) {
        if (servletContext == null) {
            return false;
        }
        try {
            return servletContext.getResource(path) != null;
        } catch (MalformedURLException e) {
            return false;
        }
    }
}

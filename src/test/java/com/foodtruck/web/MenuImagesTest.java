package com.foodtruck.web;

import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuImagesTest {

    private static final Set<String> SEEDED_FILES = Set.of(
            "/static/images/menu/cheeseburger.jpg",
            "/static/images/menu/classic-burger.jpg",
            "/static/images/menu/veggie-burger.jpg",
            "/static/images/menu/fries.jpg",
            "/static/images/menu/onion-rings.jpg",
            "/static/images/menu/cola.jpg",
            "/static/images/menu/lemonade.jpg",
            "/static/images/menu/water.jpg"
    );

    @Test
    void slugConvertsItemNameToLowercaseHyphenatedFileStem() {
        assertEquals("cheeseburger", MenuImages.slug("Cheeseburger"));
        assertEquals("classic-burger", MenuImages.slug("  Classic Burger  "));
        assertEquals("veggie-burger", MenuImages.slug("Veggie Burger!"));
        assertEquals("onion-rings", MenuImages.slug("Onion   Rings"));
        assertEquals("", MenuImages.slug(null));
        assertEquals("", MenuImages.slug("  --  "));
    }

    @Test
    void resolveFindsSeededItemPhoto() {
        assertEquals("/static/images/menu/classic-burger.jpg",
                MenuImages.resolve("Classic Burger", SEEDED_FILES::contains));
        assertEquals("/static/images/menu/cheeseburger.jpg",
                MenuImages.resolve("Cheeseburger", SEEDED_FILES::contains));
    }

    @Test
    void resolveFallsBackToPlaceholderWhenFileIsMissingOrItemIsNew() {
        assertEquals("/static/images/menu/placeholder.svg",
                MenuImages.resolve("Spicy Jackfruit Wrap", SEEDED_FILES::contains));
        assertEquals("/static/images/menu/placeholder.svg",
                MenuImages.resolve("", SEEDED_FILES::contains));
        assertEquals("/static/images/menu/placeholder.svg",
                MenuImages.resolve(null, SEEDED_FILES::contains));
        assertEquals("/static/images/menu/placeholder.svg",
                MenuImages.resolve("Classic Burger", path -> false));
    }

    @Test
    void imagePathChecksServletContextResourceAndFallsBack() throws Exception {
        ServletContext context = mock(ServletContext.class);
        when(context.getResource(anyString())).thenReturn(null);
        when(context.getResource("/static/images/menu/classic-burger.jpg"))
                .thenReturn(new URL("file:/classic-burger.jpg"));

        assertEquals("/static/images/menu/classic-burger.jpg",
                MenuImages.imagePath("Classic Burger", context));
        assertEquals("/static/images/menu/placeholder.svg",
                MenuImages.imagePath("New Admin Item", context));
        assertEquals("/static/images/menu/placeholder.svg",
                MenuImages.imagePath("Classic Burger", null));
    }
}

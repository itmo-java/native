package org.example.binding;

import org.example.ExampleLibrary;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");
    private final ExampleLibrary library = Native.load(EXAMPLE, ExampleLibrary.class);

    @Test
    void callsFunctionsByNameWithMixedAndFixedWidthTypes() {
        assertEquals(16.0, library.calculate(2, 3.5, 4.0f));
        assertEquals(-2.5, library.calculate(-1, 0.75, -2.0f));
        assertEquals(5_000_000_000L, library.identity64(5_000_000_000L));
        assertEquals(Long.MIN_VALUE, library.identity64(Long.MIN_VALUE));
        assertEquals(-1.25f, library.half(-2.5f));
    }

    @Test
    void usesNativeNamesForVoidAndNoArgumentMethods() {
        library.store(42);
        assertEquals(42, library.read());
        library.store(-17);
        assertEquals(-17, library.read());
    }

    @Test
    void passesNullTerminatedAsciiStrings() {
        assertEquals(5L, library.length("Hello"));
        assertEquals(0L, library.length(""));
        assertEquals(3L, library.length("\t\n\177"));
    }

    @Test
    void rejectsInvalidStringsBeforeTheNativeCall() {
        assertThrows(IllegalArgumentException.class, () -> library.length("ab\0cd"));
        assertThrows(IllegalArgumentException.class, () -> library.length("Привет"));
        assertThrows(IllegalArgumentException.class, () -> library.length(null));
        assertEquals(2L, library.length("OK"));
    }

    @Test
    void sharesOneProxyAcrossThreads() throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> library.length("Hello"));
            var second = pool.submit(() -> library.length("World!"));
            assertEquals(5L, first.get());
            assertEquals(6L, second.get());
        }
    }

    interface ExtendedLibrary extends ExampleLibrary {
        default float quarter(float value) {
            return half(half(value));
        }

        @Override
        String toString();
    }

    @Test
    void bindsInheritedMethodsAndKeepsJavaMethodsOnTheProxy() {
        ExtendedLibrary extended = Native.load(EXAMPLE, ExtendedLibrary.class);
        assertEquals(2.0f, extended.quarter(8.0f));
        assertTrue(extended.equals(extended));
        assertNotEquals(extended, library);
        assertEquals(System.identityHashCode(extended), extended.hashCode());
        assertTrue(extended.toString().contains(EXAMPLE));
    }
}

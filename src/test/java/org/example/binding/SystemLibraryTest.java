package org.example.binding;

import org.example.ExampleLibrary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs({OS.LINUX, OS.MAC})
class SystemLibraryTest {
    private static final boolean MAC = System.getProperty("os.name").startsWith("Mac");
    private static final String LIBC = MAC ? "/usr/lib/libSystem.B.dylib" : "libc.so.6";
    private static final String LIBM = MAC ? "/usr/lib/libSystem.B.dylib" : "libm.so.6";

    interface StandardLibrary {
        int abs(int value);

        @NativeName("getpid")
        int getProcessId();

        int strcmp(String left, String right);
    }

    interface MathLibrary {
        double sqrt(double value);

        double pow(double base, double exponent);
    }

    @Test
    void callsSystemAndExampleLibrariesInterchangeably() {
        StandardLibrary libc = Native.load(LIBC, StandardLibrary.class);
        ExampleLibrary example = Native.load(System.getProperty("example.library"), ExampleLibrary.class);
        MathLibrary math = Native.load(LIBM, MathLibrary.class);

        assertEquals(ProcessHandle.current().pid(), libc.getProcessId());
        assertEquals(4.0, math.sqrt(16));
        assertEquals(42, libc.abs(-42));
        assertEquals(10.0f, example.half(20.0f));
        assertEquals(1024.0, math.pow(2, 10));
        assertEquals(9, libc.abs(-9));
        assertEquals(5.0f, example.half(10.0f));
    }

    @Test
    void convertsAndValidatesBothStringArguments() {
        StandardLibrary libc = Native.load(LIBC, StandardLibrary.class);
        assertEquals(0, libc.strcmp("abc", "abc"));
        assertTrue(libc.strcmp("a", "ab") < 0);
        assertTrue(libc.strcmp("abc", "") > 0);
        assertThrows(IllegalArgumentException.class, () -> libc.strcmp("abc", "abc\0d"));
    }
}

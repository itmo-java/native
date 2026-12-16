package org.example.binding;

import org.example.ExampleLibrary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class NativeErrorsTest {
    private static final String EXAMPLE = System.getProperty("example.library");

    @Test
    void reportsMissingAndInvalidLibraries(@TempDir Path temp) throws IOException {
        Path file = temp.resolve(System.mapLibraryName("broken"));
        var missing = assertThrows(IllegalArgumentException.class,
                () -> Native.load(file.toString(), ExampleLibrary.class));
        assertTrue(missing.getMessage().contains(file.toString()));

        Files.writeString(file, "invalid library");
        var invalid = assertThrows(IllegalArgumentException.class,
                () -> Native.load(file.toString(), ExampleLibrary.class));
        assertTrue(invalid.getMessage().contains(file.toString()));
        assertNotNull(invalid.getCause());
    }

    @Test
    void rejectsClassesAndEmptyLibraryNames() {
        assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, String.class));
        assertThrows(IllegalArgumentException.class, () -> Native.load(" ", ExampleLibrary.class));
    }

    interface MissingFunction {
        @NativeName("missing_function")
        int missingFunction();
    }

    @Test
    void reportsTheSymbolMethodAndLibraryAtLoadTime() {
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, MissingFunction.class));
        assertTrue(error.getMessage().contains("missing_function"));
        assertTrue(error.getMessage().contains("missingFunction"));
        assertTrue(error.getMessage().contains(EXAMPLE));
    }

    interface EmptyName {
        @NativeName(" ")
        float half(float value);
    }

    @Test
    void rejectsBlankNativeName() {
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, EmptyName.class));
        assertTrue(error.getMessage().contains("@NativeName"));
    }

    interface BoxedArgument {
        float half(Float value);
    }

    interface StringResult {
        String identity64(long value);
    }

    @Test
    void rejectsUnsupportedParameterAndReturnTypesAtLoadTime() {
        var parameter = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, BoxedArgument.class));
        assertTrue(parameter.getMessage().contains("java.lang.Float"));
        assertTrue(parameter.getMessage().contains("half"));

        var result = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, StringResult.class));
        assertTrue(result.getMessage().contains("java.lang.String"));
        assertTrue(result.getMessage().contains("identity64"));
    }
}

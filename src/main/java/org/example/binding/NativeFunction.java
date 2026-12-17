package org.example.binding;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static java.lang.foreign.ValueLayout.*;

record NativeFunction(MethodHandle handle, List<Integer> stringParameters) {
    private static final Map<Class<?>, MemoryLayout> PRIMITIVES = Map.of(
            int.class, JAVA_INT,
            long.class, JAVA_LONG,
            float.class, JAVA_FLOAT,
            double.class, JAVA_DOUBLE
    );

    static NativeFunction bind(String library, SymbolLookup lookup, Method method) {
        NativeName annotation = method.getAnnotation(NativeName.class);
        String name = annotation == null ? method.getName() : annotation.value();
        if (name.isBlank()) {
            throw new IllegalArgumentException("Пустое имя функции в @NativeName у метода " + method);
        }

        Class<?>[] types = method.getParameterTypes();
        MemoryLayout[] parameters = new MemoryLayout[types.length];
        List<Integer> strings = new ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            if (types[i] == String.class) {
                parameters[i] = ADDRESS;
                strings.add(i);
            } else {
                parameters[i] = layout(types[i], method);
            }
        }
        Class<?> result = method.getReturnType();
        FunctionDescriptor signature = result == void.class
                ? FunctionDescriptor.ofVoid(parameters)
                : FunctionDescriptor.of(layout(result, method), parameters);

        var address = lookup.find(name).orElseThrow(() -> new IllegalArgumentException(
                "Функция " + name + " для метода " + method + " не найдена в библиотеке " + library));
        MethodHandle handle = Linker.nativeLinker().downcallHandle(address, signature);
        return new NativeFunction(handle, List.copyOf(strings));
    }

    private static MemoryLayout layout(Class<?> type, Method method) {
        MemoryLayout layout = PRIMITIVES.get(type);
        if (layout == null) {
            throw new IllegalArgumentException("Неподдерживаемый тип " + type.getTypeName() + " в методе " + method);
        }
        return layout;
    }

    Object invoke(Object[] args) throws Throwable {
        if (stringParameters.isEmpty()) {
            return handle.invokeWithArguments(args);
        }
        try (Arena arena = Arena.ofConfined()) {
            for (int index : stringParameters) {
                String text = (String) args[index];
                if (text == null || text.chars().anyMatch(c -> c == 0 || c > 127)) {
                    throw new IllegalArgumentException("Аргумент " + (index + 1)
                            + " должен быть ASCII-строкой без нулевых символов");
                }
                args[index] = arena.allocateFrom(text);
            }
            return handle.invokeWithArguments(args);
        }
    }
}

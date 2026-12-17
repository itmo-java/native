package org.example.binding;

import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class Native {
    private Native() {
    }

    public static <T> T load(String library, Class<T> type) {
        if (type == null || !type.isInterface() || type.isSealed()) {
            throw new IllegalArgumentException("Для создания прокси нужен незапечатанный интерфейс, получен " + type);
        }
        SymbolLookup lookup = open(library);
        Map<Method, NativeFunction> functions = new HashMap<>();
        for (Method method : type.getMethods()) {
            if (Modifier.isAbstract(method.getModifiers()) && !isObjectMethod(method)) {
                functions.put(method, NativeFunction.bind(library, lookup, method));
            }
        }

        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> type.getName() + " (" + library + ")";
                    default -> throw new AssertionError(method);
                };
            }
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return functions.get(method).invoke(args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static SymbolLookup open(String library) {
        if (library == null || library.isBlank()) {
            throw new IllegalArgumentException("Укажите имя или путь к библиотеке");
        }
        try {
            return SymbolLookup.libraryLookup(library, Arena.ofAuto());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Не удалось загрузить библиотеку " + library, e);
        }
    }

    private static boolean isObjectMethod(Method method) {
        return switch (method.getName()) {
            case "equals" -> method.getParameterCount() == 1 && method.getParameterTypes()[0] == Object.class;
            case "hashCode", "toString" -> method.getParameterCount() == 0;
            default -> false;
        };
    }
}

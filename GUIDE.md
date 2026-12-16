# Вызов нативных функций из Java

## Сборка и запуск

Нужны JDK 25 и Clang. В проект включён Gradle Wrapper. При первой сборке нужен доступ к Gradle и Maven Central.

```bash
./gradlew clean build
./gradlew run
```

Задача `buildExample` компилирует [example.c](src/test/native/example.c) перед тестами и запуском. На Linux получается `build/native/libexample.so`, на macOS — `build/native/libexample.dylib`. Gradle передаёт абсолютный путь в свойстве `example.library` и добавляет параметр JVM `--enable-native-access=ALL-UNNAMED`.

[Main](src/main/java/org/example/Main.java) загружает [ExampleLibrary](src/main/java/org/example/ExampleLibrary.java) и вызывает все шесть функций. Вызов `store` возвращает `void`, поэтому его результат проверяется через `read`.

```text
calculate(2, 3.5, 4.0f) = 16.0
identity64(5000000000) = 5000000000
half(-2.5f) = -1.25
read() после store(42) = 42
length("Hello") = 5
```

## Как подключить новую функцию

Функция `double hypot(double x, double y)` вычисляет длину гипотенузы. В [MathExample.java](examples/MathExample.java) метод назван `distance`, поэтому имя функции задано через `@NativeName`. Если назвать метод `hypot`, аннотацию можно убрать.

```java
interface MathLibrary {
    @NativeName("hypot")
    double distance(double x, double y);
}
```

Пример лежит отдельно от Gradle-проекта и использует готовый JAR. После сборки выполните команду из корня репозитория с JDK 25. Вызов `math.distance(3, 4)` выведет `5.0`.

```bash
java --enable-native-access=ALL-UNNAMED -cp build/libs/native.jar examples/MathExample.java
```

Если на macOS команда `java -version` показывает другую установленную версию, выбрать JDK 25 для текущего терминала можно так.

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
export PATH="$JAVA_HOME/bin:$PATH"
```

## Как устроен вызов

1. [Native.load](src/main/java/org/example/binding/Native.java) открывает библиотеку через `SymbolLookup.libraryLookup` и обходит абстрактные методы интерфейса, включая унаследованные.
2. [NativeFunction.bind](src/main/java/org/example/binding/NativeFunction.java) выбирает имя символа, строит `FunctionDescriptor` по [таблице типов](README.md#преобразование-типов-и-ограничения) и находит адрес функции. Например, для `calculate` результат имеет тип `JAVA_DOUBLE`, а параметры по порядку — `JAVA_INT`, `JAVA_DOUBLE` и `JAVA_FLOAT`. Для `store` используется `FunctionDescriptor.ofVoid(JAVA_INT)`.
3. `Linker.nativeLinker().downcallHandle` связывает адрес с сигнатурой с учётом ABI платформы. Каждый прокси хранит собственную таблицу методов и подготовленных вызовов. Повторный вызов не требует поиска символа.
4. При вызове метода прокси передаёт аргументы в `MethodHandle.invokeWithArguments`. Методы `equals`, `hashCode` и `toString` обрабатываются в Java. Для `default`-методов используется `InvocationHandler.invokeDefault`.

## Память и ограничения

У каждой загрузки своя `Arena.ofAuto()`. Связанные функции удерживают адреса в этой арене. После того как прокси и его функции станут недостижимы, JVM сможет освободить ресурсы. Явной операции выгрузки нет.

Для строк создаётся отдельная `Arena.ofConfined()` на время вызова. После проверки ASCII метод `allocateFrom` записывает байты строки и завершающий ноль. В C передаётся адрес буфера. При выходе из `try` арена закрывается, поэтому нативная функция не должна сохранять этот адрес. Для числовых аргументов временная арена не нужна.

Имена системных библиотек зависят от ОС. В примере и тестах для Linux с glibc используются `libm.so.6` и `libc.so.6`, для macOS — `/usr/lib/libSystem.B.dylib`. Имена и типы функций задаёт пользователь. По адресу символа библиотека не может проверить, соответствует ли Java-метод объявлению на C.

## Проверка

```bash
./gradlew test
```

- [DemoTest](src/test/java/org/example/DemoTest.java) проверяет экспорт символов из тестовой библиотеки.
- [NativeTest](src/test/java/org/example/binding/NativeTest.java) проверяет числовые типы, строки, вызовы без аргументов, `void`, наследование и использование прокси из разных потоков.
- [SystemLibraryTest](src/test/java/org/example/binding/SystemLibraryTest.java) чередует вызовы системных и тестовой библиотек. Для проверки двух строк используется `strcmp`, для проверки `getpid` — идентификатор текущего процесса Java.
- [NativeErrorsTest](src/test/java/org/example/binding/NativeErrorsTest.java) проверяет ошибки загрузки, поиска символов и описания интерфейса.

HTML-отчёт находится в `build/reports/tests/test/index.html`. [GitHub Actions](.github/workflows/gradle.yml) запускает сборку, тесты и демо на Ubuntu и macOS.

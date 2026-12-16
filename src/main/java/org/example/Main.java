package org.example;

import org.example.binding.Native;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        ExampleLibrary library = Native.load(System.getProperty("example.library"), ExampleLibrary.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + library.calculate(2, 3.5, 4.0f));
        System.out.println("identity64(5000000000) = " + library.identity64(5_000_000_000L));
        System.out.println("half(-2.5f) = " + library.half(-2.5f));
        library.store(42);
        System.out.println("read() после store(42) = " + library.read());
        System.out.println("length(\"Hello\") = " + library.length("Hello"));
    }
}

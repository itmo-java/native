package org.example;

import org.example.binding.NativeName;

public interface ExampleLibrary {
    double calculate(int a, double b, float c);

    long identity64(long value);

    float half(float value);

    @NativeName("store_value")
    void store(int value);

    @NativeName("read_value")
    int read();

    @NativeName("ascii_length")
    long length(String text);
}

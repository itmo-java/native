import org.example.binding.Native;
import org.example.binding.NativeName;

interface MathLibrary {
    @NativeName("hypot")
    double distance(double x, double y);
}

void main() {
    boolean mac = System.getProperty("os.name").startsWith("Mac");
    String library = mac ? "/usr/lib/libSystem.B.dylib" : "libm.so.6";
    MathLibrary math = Native.load(library, MathLibrary.class);
    System.out.println(math.distance(3, 4));
}

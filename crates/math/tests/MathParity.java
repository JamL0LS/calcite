import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.SplittableRandom;
import java.util.function.DoubleUnaryOperator;

public class MathParity {
    public static void main(String[] args) throws IOException {
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(System.out), 1 << 16);
        SplittableRandom random = new SplittableRandom(12345L);
        int count = Integer.parseInt(args[0]);
        String name = args.length > 1 ? args[1] : "log";
        if (name.equals("atan2")) {
            atan2(out, random, count);
            return;
        }
        DoubleUnaryOperator function = switch (name) {
            case "sin" -> Math::sin;
            case "cos" -> Math::cos;
            case "pow_e" -> x -> Math.pow(Math.E, x);
            case "pow43" -> x -> Math.pow(x, 1.3333333333333333);
            case "pow23" -> x -> Math.pow(x, 0.6666666666666666);
            case "asin" -> Math::asin;
            case "acos" -> Math::acos;
            case "log1p" -> Math::log1p;
            default -> Math::log;
        };
        boolean trigonometric = name.equals("sin") || name.equals("cos");
        boolean inverse = name.equals("asin") || name.equals("acos");
        String prefix = inverse || name.equals("log1p") ? "" : "~";
        for (int i = 0; i < count; i++) {
            double x = name.equals("pow_e")
                ? switch (i % 4) {
                    case 0 -> -random.nextDouble() * 30.0;
                    case 1 -> (random.nextDouble() - 0.5) * 20.0;
                    case 2 -> -random.nextInt(2000) / 16.0 - 0.015625;
                    default -> (random.nextDouble() - 0.5) * 1400.0;
                }
                : inverse
                ? switch (i % 4) {
                    case 0 -> random.nextDouble() * 2.0 - 1.0;
                    case 1 -> 1.0 - Math.pow(random.nextDouble(), 8);
                    case 2 -> (random.nextDouble() - 0.5) * 1.0E-6;
                    default -> (random.nextDouble() - 0.5) * 4.0;
                }
                : name.equals("log1p")
                ? switch (i % 4) {
                    case 0 -> random.nextDouble() * 2000.0;
                    case 1 -> (random.nextDouble() - 0.5) * 1.0E-6;
                    case 2 -> random.nextDouble() * 2.0 - 1.0;
                    default -> Double.longBitsToDouble(random.nextLong(0x0010000000000000L, 0x7FF0000000000000L));
                }
                : trigonometric
                ? switch (i % 4) {
                    case 0 -> random.nextDouble() * Math.PI;
                    case 1 -> (random.nextDouble() - 0.5) * 4.0 * Math.PI;
                    case 2 -> (random.nextDouble() - 0.5) * 2000.0;
                    default -> (float) (random.nextFloat() * (float) Math.PI);
                }
                : switch (i % 4) {
                    case 0 -> random.nextDouble();
                    case 1 -> Math.pow(random.nextDouble(), 8);
                    case 2 -> 1.0 + random.nextDouble() * 1000.0;
                    default -> Double.longBitsToDouble(random.nextLong(0x0010000000000000L, 0x7FF0000000000000L));
                };
            out.write(prefix + name + " " + Long.toString(Double.doubleToRawLongBits(x)) + "=" + Double.doubleToLongBits(function.applyAsDouble(x)));
            out.newLine();
        }
        for (double x : new double[]{0.0, -0.0, 1.0, -1.0, Double.MIN_VALUE, Double.MAX_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN, Math.E}) {
            out.write(name + " " + Long.toString(Double.doubleToRawLongBits(x)) + "=" + Double.doubleToLongBits(function.applyAsDouble(x)));
            out.newLine();
        }
        out.flush();
    }

    private static void atan2(BufferedWriter out, SplittableRandom random, int count) throws IOException {
        double[] special = {0.0, -0.0, 1.0, -1.0, 0.5, Double.MIN_VALUE, Double.MAX_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};
        for (double y : special) {
            for (double x : special) {
                atan2Line(out, y, x);
            }
        }
        for (int i = 0; i < count; i++) {
            double scale = switch (i % 4) {
                case 0 -> 1.0;
                case 1 -> 0.01;
                case 2 -> 1000.0;
                default -> Math.pow(2.0, random.nextInt(-1000, 1000));
            };
            double y = (random.nextDouble() * 2.0 - 1.0) * scale;
            double x = i % 8 == 5 ? (random.nextDouble() * 2.0 - 1.0) : (random.nextDouble() * 2.0 - 1.0) * scale;
            atan2Line(out, y, x);
        }
        out.flush();
    }

    private static void atan2Line(BufferedWriter out, double y, double x) throws IOException {
        out.write("atan2 " + Double.doubleToRawLongBits(y) + " " + Double.doubleToRawLongBits(x) + "=" + Double.doubleToLongBits(Math.atan2(y, x)));
        out.newLine();
    }
}

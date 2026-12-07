import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class DecimalParity {
    public static void main(String[] args) throws Exception {
        DecimalFormat format = new DecimalFormat("#", DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setMaximumFractionDigits(15);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            double value = line.startsWith("f ")
                ? Float.intBitsToFloat(Integer.parseUnsignedInt(line.substring(2), 16))
                : Double.longBitsToDouble(Long.parseUnsignedLong(line.substring(2), 16));
            out.append(line).append('=').append(format.format(value)).append('\n');
        }
        System.out.print(out);
    }
}

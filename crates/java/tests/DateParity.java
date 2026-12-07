import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class DateParity {
    private static final long WINTER = 1767268800000L;
    private static final long SUMMER = 1782907200000L;

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
        SimpleDateFormat shared = format();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            if (line.startsWith("instant ")) {
                Instant instant = Instant.ofEpochMilli(Long.parseLong(line.substring(8)));
                out.append(line).append('=').append(instant).append(' ').append(instant.hashCode()).append('\n');
                continue;
            }
            out.append("fresh ").append(line).append('=').append(attempt(format(), line)).append('\n');
            out.append("shared ").append(line).append('=').append(attempt(shared, line)).append('\n');
        }
        System.out.print(out);
    }

    private static SimpleDateFormat format() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT);
    }

    private static String attempt(SimpleDateFormat format, String text) {
        String parsed;
        try {
            Date date = format.parse(text);
            parsed = date.getTime() + " " + format.format(date);
        } catch (ParseException e) {
            parsed = "fail";
        }
        return parsed + " zone " + format.getTimeZone().getID() + " winter " + format.format(new Date(WINTER)) + " summer " + format.format(new Date(SUMMER));
    }
}

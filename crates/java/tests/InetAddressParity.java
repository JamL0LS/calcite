import com.google.common.net.InetAddresses;
import java.util.ArrayList;
import java.util.List;

public class InetAddressParity {
    public static void main(String[] args) {
        List<String> inputs = new ArrayList<>(List.of("1.2.3.4", "255.255.255.255", "256.1.1.1", "01.2.3.4", "0.0.0.0", "1.2.3", "1.2.3.4.5", "::", "::1", "1::",
            ":1", "1:", "1:2:3:4:5:6:7:8", "1:2:3:4:5:6:7", "1::2:3:4:5:6:7:8", "::1:2:3:4:5:6:7", "1:2:3:4:5:6:7::", "::ffff:1.2.3.4", "::1.2.3.4",
            "1.2.3.4::", "fe80::1%eth0", "fe80::1%", "1.2.3.4%eth0", "::1%1.2.3.4", "fe80::1%eth0:x", "\uff11.2.3.4", "1.2.3.\uff14", "\uff10\uff11.2.3.4",
            "::\uff21", "12345::", "1:2:3:4:5:6:7:8:9", "", "%", "::%", ":::", "1:::2", "1::2::3", "localhost", "1.2.3.4 ", " 1.2.3.4", "::1.2.3",
            "::256.1.1.1", "a.b.c.d", "::0.0.0.0", "1:2:3:4:5:6:1.2.3.4", "1:2:3:4:5:6:7:1.2.3.4", "\u0661.2.3.4"));
        String alphabet = "0123456789abcdefABCDEF:.%g\uff11";
        long seed = 99;
        for (int i = 0; i < 20000; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int length = (int) ((seed >>> 59) % 20) + 1;
            StringBuilder text = new StringBuilder();
            for (int j = 0; j < length; j++) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                int pick = (int) ((seed >>> 33) % 40);
                char c = pick < alphabet.length() ? alphabet.charAt(pick) : (pick % 2 == 0 ? ':' : '.');
                text.append(c);
            }
            inputs.add(text.toString());
        }
        for (String input : inputs) {
            System.out.println(input + "\t" + InetAddresses.isInetAddress(input));
        }
    }
}

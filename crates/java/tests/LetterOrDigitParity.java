public class LetterOrDigitParity {
    public static void main(String[] args) {
        int start = -1;
        for (int unit = 0; unit <= 0x10000; unit++) {
            boolean inside = unit < 0x10000 && Character.isLetterOrDigit((char) unit);
            if (inside && start < 0) {
                start = unit;
            } else if (!inside && start >= 0) {
                System.out.println(String.format("0x%x 0x%x", start, unit - 1));
                start = -1;
            }
        }
    }
}

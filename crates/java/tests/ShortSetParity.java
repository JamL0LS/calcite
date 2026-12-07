import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;

public class ShortSetParity {
    public static void main(String[] args) {
        int[] sizes = {1, 2, 3, 23, 24, 25, 48, 49, 97, 300, 1000, 4096, 6000};
        for (int size : sizes) {
            long seed = size;
            ShortOpenHashSet set = new ShortOpenHashSet();
            for (int i = 0; i < size; i++) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                set.add((short) ((seed >>> 33) % 4096));
            }
            StringBuilder line = new StringBuilder("set ").append(size).append('=');
            boolean first = true;
            for (short key : set) {
                if (!first) {
                    line.append(',');
                }
                first = false;
                line.append(key);
            }
            System.out.println(line);
        }
    }
}

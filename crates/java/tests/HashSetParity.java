import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class HashSetParity {
    record Key(int x, int y, int z) {
        @Override
        public int hashCode() {
            return (y + z * 31) * 31 + x;
        }
    }

    static void print(String name, List<Key> keys) {
        HashSet<Key> set = new HashSet<>();
        for (Key key : keys) {
            set.add(key);
        }
        StringBuilder line = new StringBuilder(name).append('=');
        boolean first = true;
        for (Key key : set) {
            if (!first) {
                line.append(';');
            }
            first = false;
            line.append(key.x).append(',').append(key.y).append(',').append(key.z);
        }
        System.out.println(line);
    }

    public static void main(String[] args) {
        int[] sizes = {1, 9, 13, 50, 100, 700, 3000, 12000};
        for (int size : sizes) {
            long seed = size;
            List<Key> keys = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                int[] axes = new int[3];
                for (int axis = 0; axis < 3; axis++) {
                    seed = seed * 6364136223846793005L + 1442695040888963407L;
                    axes[axis] = (int) ((seed >>> 33) % 25) - 12;
                }
                keys.add(new Key(axes[0], axes[1], axes[2]));
            }
            print("random " + size, keys);
        }
        for (int width = 1; width <= 12; width++) {
            List<Key> keys = new ArrayList<>();
            for (int k = 0; k < width; k++) {
                for (int z = -5; z <= 5; z++) {
                    keys.add(new Key(2 * k - z, 2 * k, z));
                }
            }
            print("bucket " + width, keys);
        }
    }
}

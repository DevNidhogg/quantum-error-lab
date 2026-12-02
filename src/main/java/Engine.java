import java.util.Arrays;
import java.util.Map;
import java.util.Random;

/** Classical error-mask model of ideal quantum repetition codes. */
public final class Engine {
    private Engine() {}

    static String run(Map<String, String> parameters) {
        int d = Integer.parseInt(parameters.getOrDefault("d", "3"));
        int mask = Integer.parseInt(parameters.getOrDefault("mask", "1"));
        int logical = Integer.parseInt(parameters.getOrDefault("logical", "0"));
        double p = Double.parseDouble(parameters.getOrDefault("p", "0.1"));
        int shots = Integer.parseInt(parameters.getOrDefault("shots", "10000"));
        long seed = Long.parseLong(parameters.getOrDefault("seed", "42"));
        if (!(d == 3 || d == 5 || d == 7) || mask < 0 || mask >= (1 << d) ||
            logical < 0 || logical > 1 || !Double.isFinite(p) || p < 0 || p > 1 ||
            shots < 1 || shots > 200_000) {
            throw new IllegalArgumentException("Invalid experiment parameters.");
        }
        int syndrome = syndrome(d, mask);
        int correction = maskFor(d, syndrome);
        int residual = mask ^ correction;
        Trial trial = simulate(d, p, shots, seed);
        return "{\"d\":" + d + ",\"mask\":" + mask + ",\"syndrome\":" + syndrome +
            ",\"correction\":" + correction + ",\"residual\":" + residual +
            ",\"decoded\":" + (logical ^ (residual == 0 ? 0 : 1)) + ",\"p\":" + p +
            ",\"shots\":" + shots + ",\"fail\":" + trial.failures + ",\"bare\":" + trial.bare +
            ",\"theory\":" + theory(p, d) + ",\"hist\":" + Arrays.toString(trial.histogram) +
            ",\"curve\":" + curve() + "}";
    }

    /** Each syndrome bit is the XOR of adjacent error bits. */
    static int syndrome(int d, int mask) {
        return (mask ^ (mask >>> 1)) & ((1 << (d - 1)) - 1);
    }

    /** Reconstruct one candidate with bit zero fixed, then choose the lighter complement. */
    static int maskFor(int d, int s) {
        int candidate = 0;
        for (int i = 0; i < d - 1; i++) {
            candidate |= (((candidate >>> i) ^ (s >>> i)) & 1) << (i + 1);
        }
        return Integer.bitCount(candidate) <= d / 2 ? candidate : candidate ^ ((1 << d) - 1);
    }

    private record Trial(int failures, int bare, int[] histogram) {}

    private static Trial simulate(int d, double p, int shots, long seed) {
        Random random = new Random(seed);
        int failures = 0, bare = 0;
        int[] histogram = new int[1 << (d - 1)];
        for (int t = 0; t < shots; t++) {
            int fault = 0;
            for (int i = 0; i < d; i++) {
                if (random.nextDouble() < p) fault |= 1 << i;
            }
            if ((fault & 1) != 0) bare++;
            if (Integer.bitCount(fault) > d / 2) failures++;
            histogram[syndrome(d, fault)]++;
        }
        return new Trial(failures, bare, histogram);
    }

    static double theory(double p, int d) {
        double sum = 0;
        for (int k = d / 2 + 1; k <= d; k++) {
            int choose = 1;
            for (int i = 1; i <= k; i++) choose = choose * (d - i + 1) / i;
            sum += choose * Math.pow(p, k) * Math.pow(1 - p, d - k);
        }
        return sum;
    }

    private static String curve() {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i <= 50; i++) {
            double p = i / 100.0;
            if (i > 0) out.append(',');
            out.append('[').append(p).append(',').append(theory(p, 3)).append(',')
                .append(theory(p, 5)).append(',').append(theory(p, 7)).append(']');
        }
        return out.append(']').toString();
    }
}

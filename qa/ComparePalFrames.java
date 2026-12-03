import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;

/**
 * Run with Java 21: java qa/ComparePalFrames.java <fabric captures> <neoforge captures>
 *
 * Prepare disposable flat replay worlds with prepare-pal-fixture.mcfunction. Use
 * matching equipment, graphics options and resource packs. Give the vanilla
 * vignette the same value on both clients, and sample the same tick and partial tick.
 *
 * Each directory contains phase-tick.png files. Phases 0–3 are first person and
 * phases 4–7 repeat the same sequence in third person. Each phase has 34 samples.
 */
class ComparePalFrames {
    private static final String[] ACTIONS = {"parry", "kick", "weapon finisher", "fist finisher"};
    private static final int SAMPLES = 34;

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: java qa/ComparePalFrames.java <fabric captures> <neoforge captures>");
            System.exit(2);
        }

        Path fabric = Path.of(args[0]);
        Path neoForge = Path.of(args[1]);
        int identical = 0;
        int phases = ACTIONS.length * 2;
        for (int phase = 0; phase < phases; phase++) {
            int phaseMatches = 0;
            int peakDifference = 0;
            String firstMismatch = null;
            for (int tick = 1; tick <= SAMPLES; tick++) {
                String name = "%d-%02d.png".formatted(phase, tick);
                int difference = differingPixels(fabric.resolve(name), neoForge.resolve(name));
                if (difference == 0) {
                    phaseMatches++;
                } else {
                    if (firstMismatch == null) firstMismatch = name;
                    peakDifference = Math.max(peakDifference, difference);
                }
            }

            String view = phase < ACTIONS.length ? "First person" : "Third person";
            String details = firstMismatch == null ? "" :
                " (first mismatch %s, peak %d differing pixels)".formatted(firstMismatch, peakDifference);
            System.out.printf("%s %s  %d/%d identical%s%n",
                view, ACTIONS[phase % ACTIONS.length], phaseMatches, SAMPLES, details);
            identical += phaseMatches;
        }

        int total = phases * SAMPLES;
        System.out.printf("Total  %d/%d identical%n", identical, total);
        if (identical != total) System.exit(1);
    }

    private static int differingPixels(Path fabric, Path neoForge) throws IOException {
        if (!Files.isRegularFile(fabric)) throw new IOException("Missing Fabric frame " + fabric);
        if (!Files.isRegularFile(neoForge)) throw new IOException("Missing NeoForge frame " + neoForge);
        var left = ImageIO.read(fabric.toFile());
        var right = ImageIO.read(neoForge.toFile());
        if (left == null) throw new IOException("Unreadable Fabric frame " + fabric);
        if (right == null) throw new IOException("Unreadable NeoForge frame " + neoForge);
        int width = left.getWidth();
        int height = left.getHeight();
        if (right.getWidth() != width || right.getHeight() != height) {
            throw new IOException("Frame dimensions differ for " + fabric.getFileName());
        }
        int[] leftPixels = left.getRGB(0, 0, width, height, null, 0, width);
        int[] rightPixels = right.getRGB(0, 0, width, height, null, 0, width);
        if (Arrays.equals(leftPixels, rightPixels)) return 0;

        int differences = 0;
        for (int pixel = 0; pixel < leftPixels.length; pixel++) {
            if (leftPixels[pixel] != rightPixels[pixel]) differences++;
        }
        return differences;
    }
}

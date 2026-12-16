import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/**
 * Makes the seed item textures.
 *
 * java tools/SeedTextures.java <dynamictreesafc seed folder> <dttfc seed folder>
 *
 * Most seeds are the hand-drawn ones from Dynamic Trees AFC by Tdino48 (MIT, see THIRD_PARTY_NOTICES.md), renamed
 * where AFC renamed the tree. Trees AFC added later get a recoloured Dynamic Trees TFC seed (MIT) of a similar tree.
 */
public class SeedTextures {
    // our tree -> Dynamic Trees AFC seed file name (without _seed.png), where they differ
    static final Map<String, String> RENAMED = Map.of(
        "eucalyptus", "blue_gum",
        "ironwood", "king_ironwood",
        "fig", "rusty_fig",
        "cypress", "slender_cypress",
        "teak", "true_teak");

    // our tree -> source, hue shift (degrees), saturation and brightness factors.
    // Source "dttfc:x" is Dynamic Trees TFC's x.png, "dtafc:x" is Dynamic Trees AFC's x_seed.png.
    record Recolor(String source, float hue, float sat, float bri) {}
    static final Map<String, Recolor> RECOLORED = Map.ofEntries(
        Map.entry("araucaria", new Recolor("dttfc:spruce", 0, 0.8f, 0.85f)),
        Map.entry("columnar_araucaria", new Recolor("dttfc:spruce", 10, 0.9f, 1.0f)),
        Map.entry("parana", new Recolor("dttfc:spruce", -10, 1.1f, 0.75f)),
        Map.entry("kauri", new Recolor("dttfc:sequoia", 15, 0.9f, 1.1f)),
        Map.entry("huangshan_pine", new Recolor("dttfc:pine", 20, 1.2f, 1.0f)),
        Map.entry("dawn_redwood", new Recolor("dttfc:sequoia", -15, 1.2f, 0.9f)),
        Map.entry("hardy_chestnut", new Recolor("dttfc:chestnut", 15, 0.9f, 0.9f)),
        Map.entry("chinquapin", new Recolor("dttfc:chestnut", 25, 1.1f, 0.8f)),
        Map.entry("beech", new Recolor("dttfc:sycamore", 0, 1.0f, 1.05f)),
        Map.entry("rauli_beech", new Recolor("dttfc:sycamore", -10, 1.2f, 0.85f)),
        Map.entry("black_beech", new Recolor("dttfc:sycamore", 0, 0.6f, 0.6f)),
        Map.entry("ginkgo", new Recolor("dttfc:white_cedar", 15, 1.3f, 1.1f)),
        Map.entry("mahoe", new Recolor("dttfc:hickory", 20, 0.9f, 1.0f)),
        Map.entry("juniper", new Recolor("dtafc:redcedar", 0, 0.8f, 0.7f)));

    public static void main(String[] args) throws Exception {
        File dtafc = new File(args[0]), dttfc = new File(args[1]);
        File out = new File("src/main/resources/assets/arbordynamica/textures/item/seed");
        out.mkdirs();
        List<String> trees = Files.readAllLines(new File("tools/trees.txt").toPath()).stream()
            .filter(l -> !l.isBlank()).map(l -> l.split(" ")[0]).toList();
        int copied = 0, recolored = 0;
        for (String tree : trees) {
            File target = new File(out, tree + ".png");
            Recolor r = RECOLORED.get(tree);
            if (r != null) {
                String[] src = r.source.split(":");
                File in = src[0].equals("dttfc") ? new File(dttfc, src[1] + ".png") : new File(dtafc, src[1] + "_seed.png");
                ImageIO.write(recolor(ImageIO.read(in), r), "png", target);
                recolored++;
            } else {
                File in = new File(dtafc, RENAMED.getOrDefault(tree, tree) + "_seed.png");
                if (!in.exists()) throw new IllegalStateException("No seed texture for " + tree);
                Files.copy(in.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        }
        System.out.println(copied + " copied, " + recolored + " recoloured");
    }

    static BufferedImage recolor(BufferedImage in, Recolor r) {
        BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
        float[] hsb = new float[3];
        for (int y = 0; y < in.getHeight(); y++) {
            for (int x = 0; x < in.getWidth(); x++) {
                int argb = in.getRGB(x, y);
                int a = argb >>> 24;
                Color.RGBtoHSB((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, hsb);
                float h = hsb[0] + r.hue / 360f;
                float s = Math.min(1f, hsb[1] * r.sat);
                float b = Math.min(1f, hsb[2] * r.bri);
                out.setRGB(x, y, (a << 24) | (Color.HSBtoRGB(h - (float) Math.floor(h), s, b) & 0xFFFFFF));
            }
        }
        return out;
    }
}

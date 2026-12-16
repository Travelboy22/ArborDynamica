import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

/**
 * Makes the 48x48 "_thick" end-grain textures Dynamic Trees uses for trunks wider than one block, for the logs in
 * tools/thick.txt that don't have one yet (Dynamic Trees TFC ships kapok, sequoia and spruce).
 *
 * java tools/ThickRings.java <extracted afc jar> <extracted tfc jar> <extracted dttfc jar>
 *
 * Each one is drawn from the log's own 16x16 end texture: its rings repeat outwards and its two outer bark rings
 * stay on the edge, so the colours and pixel noise are the log's own.
 */
public class ThickRings {
    public static void main(String[] args) throws Exception {
        File afc = new File(args[0]), tfc = new File(args[1]), dttfc = new File(args[2]);
        List<String> ids = Files.readAllLines(new File("tools/thick.txt").toPath()).stream().filter(l -> !l.isBlank()).toList();
        int made = 0;
        for (String id : ids) {
            String ns = id.split(":")[0], path = id.split(":")[1];
            String rel = "assets/" + ns + "/textures/" + path;
            if (new File(dttfc, rel + "_thick.png").exists()) continue;
            File src = new File(ns.equals("afc") ? afc : tfc, rel + ".png");
            File out = new File("src/main/resources/" + rel + "_thick.png");
            out.getParentFile().mkdirs();
            ImageIO.write(thick(ImageIO.read(src)), "png", out);
            made++;
        }
        System.out.println(made + " thick textures made");
    }

    static BufferedImage thick(BufferedImage in) {
        int n = in.getWidth(); // 16
        double c16 = (n - 1) / 2.0, c48 = 23.5;
        BufferedImage out = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 48; y++) {
            for (int x = 0; x < 48; x++) {
                double dx = x - c48, dy = y - c48;
                double d = Math.max(Math.abs(dx), Math.abs(dy));
                int ring48 = (int) Math.floor(d);             // 0..23
                int ring16;
                if (ring48 >= 22) ring16 = (n / 2 - 1) - (23 - ring48);   // two bark rings on the edge
                else if (ring48 == 0) ring16 = 0;
                else ring16 = 1 + (ring48 - 1) % (n / 2 - 3);            // inner rings repeat
                double scale = (ring16 + 0.5) / Math.max(d, 0.5);
                int sx = clamp((int) Math.floor(c16 + 0.5 + dx * scale), n);
                int sy = clamp((int) Math.floor(c16 + 0.5 + dy * scale), n);
                out.setRGB(x, y, in.getRGB(sx, sy));
            }
        }
        return out;
    }

    static int clamp(int v, int n) {
        return Math.max(0, Math.min(n - 1, v));
    }
}

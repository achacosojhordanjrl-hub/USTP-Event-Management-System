package forms;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;

/** Centralized image loading for both NetBeans runs and packaged JAR execution. */
public final class ImageAssets {
    private ImageAssets() {}

    public static BufferedImage load(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String n = name.trim().replace('\\', '/');
        String base = n.substring(n.lastIndexOf('/') + 1);
        String[] files = { n, "src/images/" + base, "images/" + base,
                "../src/images/" + base, "../images/" + base };
        for (String path : files) {
            try {
                File f = new File(path);
                if (f.isFile()) {
                    BufferedImage image = ImageIO.read(f);
                    if (image != null) return image;
                }
            } catch (Exception ignored) {}
        }
        String[] resources = n.startsWith("/")
                ? new String[]{n, "/images/" + base}
                : new String[]{"/" + n, "/images/" + n, "/images/" + base};
        for (String path : resources) {
            try {
                URL url = ImageAssets.class.getResource(path);
                if (url != null) {
                    BufferedImage image = ImageIO.read(url);
                    if (image != null) return image;
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    /** Loads the original USTP logo asset shipped in src/images; no redraw or replacement. */
    public static BufferedImage loadLogo() {
        String[] names = {"ustp_logo.png", "USTP LOGO.png", "Ustp final big logo.png",
                "small ustp logo.png", "small ustp logo not png.png"};
        for (String name : names) {
            BufferedImage image = load("/images/" + name);
            if (image != null) return image;
        }
        return null;
    }
}

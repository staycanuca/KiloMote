import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/**
 * Generates the KiloMote app icon as a multi-resolution Windows .ico, using the same
 * remote glyph as the tray icon (dark rounded body, green screen, blue OK on a D-pad ring).
 * The .ico is a PNG-per-size archive (Windows Vista+). Run with the project JDK:
 *   javac -d out desktop/tools/MakeIcon.java
 *   java  -cp out MakeIcon desktop/src/main/resources/kilomote.ico
 */
public class MakeIcon {
    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "kilomote.ico";
        int[] sizes = {16, 24, 32, 48, 64, 128, 256};
        BufferedImage[] imgs = new BufferedImage[sizes.length];
        for (int i = 0; i < sizes.length; i++) imgs[i] = draw(sizes[i]);
        writeIco(new File(out), imgs);
        System.out.println("Wrote " + out);
    }

    static BufferedImage draw(int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        float u = s / 32f; // design grid is 32 units

        // remote body
        g.setColor(new Color(0x1F293D));
        g.fill(new RoundRectangle2D.Float(6 * u, 1 * u, 20 * u, 30 * u, 8 * u, 8 * u));
        // subtle border for contrast on light backgrounds
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(Math.max(1f, 0.6f * u)));
        g.draw(new RoundRectangle2D.Float(6 * u, 1 * u, 20 * u, 30 * u, 8 * u, 8 * u));

        // "TV" screen (green)
        g.setColor(new Color(0x22C55E));
        g.fill(new RoundRectangle2D.Float(10 * u, 4 * u, 12 * u, 7 * u, 3 * u, 3 * u));

        // D-pad ring
        g.setColor(new Color(0x94A3B8));
        g.fillOval(Math.round(9.5f * u), Math.round(14 * u), Math.round(13 * u), Math.round(13 * u));
        // OK centre (blue)
        g.setColor(new Color(0xA8C7FA));
        g.fillOval(Math.round(14 * u), Math.round(18.5f * u), Math.round(4 * u), Math.round(4 * u));

        g.dispose();
        return img;
    }

    static void writeIco(File file, BufferedImage[] imgs) throws IOException {
        byte[][] pngs = new byte[imgs.length][];
        for (int i = 0; i < imgs.length; i++) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            ImageIO.write(imgs[i], "png", b);
            pngs[i] = b.toByteArray();
        }
        try (DataOutputStream d = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            // ICONDIR
            writeLE16(d, 0);            // reserved
            writeLE16(d, 1);            // type = icon
            writeLE16(d, imgs.length);  // count
            int offset = 6 + imgs.length * 16;
            for (int i = 0; i < imgs.length; i++) {
                int w = imgs[i].getWidth(), h = imgs[i].getHeight();
                d.writeByte(w >= 256 ? 0 : w);  // width (0 means 256)
                d.writeByte(h >= 256 ? 0 : h);  // height
                d.writeByte(0);   // palette
                d.writeByte(0);   // reserved
                writeLE16(d, 1);  // colour planes
                writeLE16(d, 32); // bits per pixel
                writeLE32(d, pngs[i].length);
                writeLE32(d, offset);
                offset += pngs[i].length;
            }
            for (byte[] png : pngs) d.write(png);
        }
    }

    static void writeLE16(DataOutputStream d, int v) throws IOException {
        d.writeByte(v & 0xFF); d.writeByte((v >> 8) & 0xFF);
    }
    static void writeLE32(DataOutputStream d, int v) throws IOException {
        d.writeByte(v & 0xFF); d.writeByte((v >> 8) & 0xFF);
        d.writeByte((v >> 16) & 0xFF); d.writeByte((v >> 24) & 0xFF);
    }
}

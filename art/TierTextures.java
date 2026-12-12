import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;

/**
 * Genera las texturas de las incubadoras mejoradas recoloreando la paleta metálica de la básica (art/textures.txt:
 * D, M, L, H). El cristal, el huevo y el resto de colores no cambian.
 * Uso: java art/TierTextures.java common/resources/assets/sf_cobblemon_incubator/textures/block
 */
public class TierTextures {
	private static final int D = 0x3A3F47, M = 0x6B737E, L = 0x9AA3AE, H = 0xC9D0D8;

	private static final Map<String, int[]> TIERS = Map.of(
			"iron", new int[] {0x55595F, 0xA8ADB3, 0xD3D7DB, 0xF2F4F6},
			"diamond", new int[] {0x1E5E63, 0x2FA8B0, 0x5CDCD4, 0xA6F4EC},
			"netherite", new int[] {0x1A1618, 0x3C3539, 0x5A5157, 0x7E747A});

	public static void main(String[] args) throws Exception {
		File dir = new File(args[0]);
		for (var tier : TIERS.entrySet()) {
			for (String face : new String[] {"front", "side", "top"}) {
				BufferedImage src = ImageIO.read(new File(dir, "incubator_" + face + ".png"));
				BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
				for (int y = 0; y < src.getHeight(); y++) {
					for (int x = 0; x < src.getWidth(); x++) {
						int argb = src.getRGB(x, y);
						int rgb = argb & 0xFFFFFF;
						int[] p = tier.getValue();
						int mapped = rgb == D ? p[0] : rgb == M ? p[1] : rgb == L ? p[2] : rgb == H ? p[3] : rgb;
						out.setRGB(x, y, (argb & 0xFF000000) | mapped);
					}
				}
				ImageIO.write(out, "png", new File(dir, tier.getKey() + "_incubator_" + face + ".png"));
			}
		}
		System.out.println("ok");
	}
}

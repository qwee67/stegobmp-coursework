import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Проверки встраивания и извлечения данных методом НЗБ. */
class StegoCodecJUnitTest {
    /** Проверяет восстановление Unicode и сохранность старших разрядов. */
    @Test void roundTripAndHigherBits() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        String text = "Проверка НЗБ: Ёж и 🚀\nВторая строка";
        BufferedImage encoded = StegoCodec.embed(image, text);
        assertEquals(text, StegoCodec.extract(encoded));
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                assertEquals(0, (image.getRGB(x,y) ^ encoded.getRGB(x,y)) & 0xFEFEFE);
        assertEquals("", StegoCodec.extract(StegoCodec.embed(image, "")));
    }

    /** Проверяет предел ёмкости и отказ при его превышении. */
    @Test void capacityLimit() throws Exception {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        String max = "A".repeat((int) StegoCodec.capacityBytes(image));
        assertEquals(max, StegoCodec.extract(StegoCodec.embed(image, max)));
        assertThrows(IOException.class, () -> StegoCodec.embed(image, max + "A"));
        assertThrows(IOException.class, () -> StegoCodec.embed(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), ""));
    }

    /** Проверяет отказ при отсутствии ожидаемой сигнатуры и повторное чтение BMP. */
    @Test void bmpAndMissingSignature(@TempDir Path temp) throws Exception {
        BufferedImage source = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        assertThrows(IOException.class, () -> StegoCodec.extract(source));
        Path output = temp.resolve("result.bmp");
        ImageIO.write(StegoCodec.embed(source, "Пример"), "bmp", output.toFile());
        assertEquals("Пример", StegoCodec.extract(ImageIO.read(output.toFile())));
    }

    /** Проверяет отказ при повреждённых длине и последовательности UTF-8. */
    @Test void rejectsDamagedPayload() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        BufferedImage badLength = StegoCodec.embed(image, "A");
        for (int i = 32; i < 64; i++) setBit(badLength, i, 1);
        assertThrows(IOException.class, () -> StegoCodec.extract(badLength));
        BufferedImage badUtf8 = StegoCodec.embed(image, "A");
        for (int i = 64; i < 72; i++) setBit(badUtf8, i, 1);
        assertThrows(IOException.class, () -> StegoCodec.extract(badUtf8));
    }

    /** Заменяет одну тестовую позицию в порядке R, G, B. */
    private static void setBit(BufferedImage image, int position, int value) {
        int pixel = position / 3;
        int x = pixel % image.getWidth();
        int y = pixel / image.getWidth();
        int shift = new int[] {16, 8, 0}[position % 3];
        int rgb = image.getRGB(x, y);
        image.setRGB(x, y, (rgb & ~(1 << shift)) | (value << shift));
    }
}

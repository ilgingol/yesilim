package com.yesilim.e2e.support;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.events.WebDriverListener;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Senaryo sırasında tarayıcının ekranını adım adım kaydeder: her sayfa açılışında ve her tıklamadan hemen önce
 * (tıklanacak öğe kırmızı çerçeveyle işaretlenir) bir kare, senaryonun sonunda da son durum. Karelerin altına adımın
 * ne olduğu yazılır. Kareler senaryo bitince {@link GifWriter} ile hareketli görüntüye dönüştürülür; böylece
 * penceresiz (headless) tarayıcının ne yaptığı CI'da da görülebilir.
 * <p>
 * Ekran görüntüsü olaylara bağlı olmayan asıl sürücüden alınır; kaydın kendisi yeni olay üretmez.
 */
public class BrowserRecorder implements WebDriverListener {

    static final int MAX_FRAMES = 80;
    static final int WIDTH = 800;
    static final int CAPTION_HEIGHT = 30;
    private static final int MAX_LABEL = 60;

    private final WebDriver driver;
    private final List<BufferedImage> frames = new ArrayList<>();
    private int steps;

    public BrowserRecorder(WebDriver driver) {
        this.driver = driver;
    }

    public List<BufferedImage> frames() {
        return List.copyOf(frames);
    }

    @Override
    public void afterGet(WebDriver decorated, String url) {
        capture("sayfa açıldı: " + path(url));
    }

    @Override
    public void beforeClick(WebElement element) {
        String previous = null;
        try {
            previous = (String) ((JavascriptExecutor) driver).executeScript(
                    "const o = arguments[0].style.outline; arguments[0].style.outline = '3px solid #e53935'; return o;",
                    element);
        } catch (RuntimeException e) {
            // Öğe çerçevelenemese de kare alınır.
        }
        capture("tıklanıyor: " + label(element));
        if (previous != null) {
            try {
                ((JavascriptExecutor) driver).executeScript("arguments[0].style.outline = arguments[1];", element,
                        previous);
            } catch (RuntimeException e) {
                // Sayfa değişmiş olabilir; çerçeve yeni sayfada zaten yoktur.
            }
        }
    }

    /** Senaryonun son durumu; testin sonucu karenin altına yazılır. */
    public void captureFinal(boolean passed) {
        capture(passed ? "senaryo bitti: geçti" : "senaryo bitti: BAŞARISIZ");
    }

    void capture(String caption) {
        if (frames.size() >= MAX_FRAMES) {
            return;
        }
        try {
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            BufferedImage shot = ImageIO.read(new ByteArrayInputStream(png));
            if (shot != null) {
                steps++;
                frames.add(frame(shot, steps + ". " + caption));
            }
        } catch (IOException | RuntimeException e) {
            // Tarayıcı kapanmış ya da sayfa geçişte olabilir; kayıt testi hiçbir zaman kırmaz.
        }
    }

    /** Ekran görüntüsünü küçültür ve altına adımın açıklamasını yazar. */
    static BufferedImage frame(BufferedImage shot, String caption) {
        int height = Math.max(1, shot.getHeight() * WIDTH / Math.max(1, shot.getWidth()));
        BufferedImage frame = new BufferedImage(WIDTH, height + CAPTION_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = frame.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.drawImage(shot, 0, 0, WIDTH, height, null);
            g.setColor(new Color(33, 33, 33));
            g.fillRect(0, height, WIDTH, CAPTION_HEIGHT);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
            g.drawString(caption, 10, height + 20);
        } finally {
            g.dispose();
        }
        return frame;
    }

    /** Tıklanan öğenin okunur adı: yazısı, etiketi ya da türü. */
    static String label(WebElement element) {
        String text = "";
        String tag = "";
        try {
            tag = element.getTagName();
            // Alanın içeriği (ör. şifre) yazılmaz; value yalnızca düğme biçimindeki input'un yazısıdır.
            String type = element.getAttribute("type");
            String buttonText = "input".equals(tag) && ("submit".equals(type) || "button".equals(type))
                    ? element.getAttribute("value") : null;
            text = firstNonBlank(element.getText(), element.getAttribute("aria-label"), buttonText,
                    element.getAttribute("name"));
        } catch (RuntimeException e) {
            // Bayat öğe: adı okunamıyor.
        }
        String flat = text.replaceAll("\\s+", " ").strip();
        if (flat.isEmpty()) {
            return tag.isBlank() ? "öğe" : "<" + tag + ">";
        }
        return "\"" + (flat.length() <= MAX_LABEL ? flat : flat.substring(0, MAX_LABEL - 1) + "…") + "\"";
    }

    /** Adresin yalnızca yolu ({@code http://localhost:8090/bitkiler?x=1} → {@code /bitkiler}). */
    static String path(String url) {
        try {
            String path = URI.create(url).getPath();
            return path == null || path.isEmpty() ? "/" : path;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }
}

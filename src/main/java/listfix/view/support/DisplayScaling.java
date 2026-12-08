package listfix.view.support;

import listfix.util.OperatingSystem;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scales the user interface on Linux to the scale of the desktop.
 * <p>
 * On Linux, Java only reads the scale from the {@code GDK_SCALE} environment variable or the
 * {@code sun.java2d.uiScale} system property. Without them, it draws the user interface at half size
 * on a desktop scaled to 200%. The desktop publishes its scale as the {@code Xft.dpi} X resource,
 * which this class reads to set {@code sun.java2d.uiScale}.
 */
public final class DisplayScaling
{
  private static final Logger _logger = LogManager.getLogger(DisplayScaling.class);

  private static final String UI_SCALE_PROPERTY = "sun.java2d.uiScale";

  private static final double DEFAULT_DPI = 96;

  private static final Pattern XFT_DPI = Pattern.compile("^Xft\\.dpi:\\s*(\\d+(?:\\.\\d+)?)\\s*$", Pattern.MULTILINE);

  private DisplayScaling()
  {
  }

  /**
   * Sets the scale of the user interface to the scale of the desktop.
   * Has to be called before anything initializes AWT or Swing.
   * Does nothing outside Linux, or when {@code GDK_SCALE} or {@code sun.java2d.uiScale} has been set.
   */
  public static void applyDesktopScale()
  {
    if (!OperatingSystem.isLinux() || System.getProperty(UI_SCALE_PROPERTY) != null || System.getenv("GDK_SCALE") != null)
    {
      return;
    }
    Optional<Double> dpi = readXResources().flatMap(DisplayScaling::parseXftDpi);
    if (dpi.isEmpty())
    {
      return;
    }
    int scale = scaleForDpi(dpi.get());
    if (scale > 1)
    {
      _logger.info("Scaling the user interface by {} to match the desktop at {} DPI", scale, dpi.get());
      System.setProperty(UI_SCALE_PROPERTY, Integer.toString(scale));
    }
  }

  /**
   * @param xResources Output of {@code xrdb -query}
   * @return The value of the {@code Xft.dpi} resource, if present
   */
  static Optional<Double> parseXftDpi(String xResources)
  {
    Matcher matcher = XFT_DPI.matcher(xResources);
    return matcher.find() ? Optional.of(Double.parseDouble(matcher.group(1))) : Optional.empty();
  }

  /**
   * Java scales the user interface on Linux by whole numbers only, so this rounds to the nearest one:
   * a desktop scaled to 150% is drawn at 2 rather than at 1, which keeps it readable.
   *
   * @param dpi The DPI of the desktop
   * @return The scale of the user interface, at least 1
   */
  static int scaleForDpi(double dpi)
  {
    return Math.max(1, (int) Math.round(dpi / DEFAULT_DPI));
  }

  private static Optional<String> readXResources()
  {
    try
    {
      Process process = new ProcessBuilder("xrdb", "-query")
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start();
      String output;
      try (InputStream inputStream = process.getInputStream())
      {
        output = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
      }
      if (!process.waitFor(2, TimeUnit.SECONDS))
      {
        process.destroy();
        return Optional.empty();
      }
      return process.exitValue() == 0 ? Optional.of(output) : Optional.empty();
    }
    catch (IOException e)
    {
      _logger.debug("Cannot read the X resources to determine the desktop scale", e);
      return Optional.empty();
    }
    catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();
      return Optional.empty();
    }
  }
}

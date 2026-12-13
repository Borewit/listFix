package listfix.view.support;

import listfix.util.OperatingSystem;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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
    return readOutput(Duration.ofSeconds(2), "xrdb", "-query");
  }

  /**
   * Runs a command, which is terminated if it takes too long.
   *
   * @param timeout Time the command gets to finish
   * @return The output of the command, empty if it failed or did not finish in time
   */
  static Optional<String> readOutput(Duration timeout, String... command)
  {
    final long deadline = System.nanoTime() + timeout.toNanos();
    Process process = null;
    try
    {
      process = new ProcessBuilder(command)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start();
      // Read while waiting: the command cannot finish if nobody reads its output, and reading does not end if the command hangs
      final InputStream inputStream = process.getInputStream();
      final FutureTask<String> output = new FutureTask<>(() -> new String(inputStream.readAllBytes(), StandardCharsets.UTF_8));
      final Thread reader = new Thread(output, "read-output");
      reader.setDaemon(true);
      reader.start();

      final String text = output.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
      final boolean finished = process.waitFor(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
      return finished && process.exitValue() == 0 ? Optional.of(text) : Optional.empty();
    }
    catch (IOException | ExecutionException | TimeoutException e)
    {
      _logger.debug("Cannot read the output of {}", command[0], e);
      return Optional.empty();
    }
    catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();
      return Optional.empty();
    }
    finally
    {
      if (process != null)
      {
        process.destroyForcibly();
      }
    }
  }
}

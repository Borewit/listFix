package listfix.view.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

public class DisplayScalingTests
{
  @Test
  public void parseXftDpi()
  {
    String xResources = "Xcursor.size:\t48\nXcursor.theme:\tAdwaita\nXft.antialias:\t1\nXft.dpi:\t192\nXft.hinting:\t1\n";
    assertEquals(Optional.of(192.0), DisplayScaling.parseXftDpi(xResources));
  }

  @Test
  public void parseFractionalXftDpi()
  {
    assertEquals(Optional.of(144.5), DisplayScaling.parseXftDpi("Xft.dpi: 144.5\n"));
  }

  @Test
  public void parseWithoutXftDpi()
  {
    assertEquals(Optional.empty(), DisplayScaling.parseXftDpi("Xcursor.size:\t24\nXft.antialias:\t1\n"));
    assertEquals(Optional.empty(), DisplayScaling.parseXftDpi(""));
  }

  @ParameterizedTest
  @CsvSource({
    "48, 1",
    "96, 1",
    "120, 1",
    "144, 2",
    "192, 2",
    "240, 3",
    "288, 3"
  })
  public void scaleForDpi(double dpi, int expectedScale)
  {
    assertEquals(expectedScale, DisplayScaling.scaleForDpi(dpi));
  }

  @Test
  @EnabledOnOs(OS.LINUX)
  public void readOutput()
  {
    assertEquals(Optional.of("Xft.dpi: 192\n"), DisplayScaling.readOutput(Duration.ofSeconds(10), "echo", "Xft.dpi: 192"));
    // More than fits in the buffer of a pipe
    assertEquals(Optional.of(500_000), DisplayScaling.readOutput(Duration.ofSeconds(10), "head", "-c", "500000", "/dev/zero").map(String::length));
  }

  @Test
  @EnabledOnOs(OS.LINUX)
  public void readOutputOfFailingCommand()
  {
    assertEquals(Optional.empty(), DisplayScaling.readOutput(Duration.ofSeconds(10), "sh", "-c", "echo text; exit 1"));
    assertEquals(Optional.empty(), DisplayScaling.readOutput(Duration.ofSeconds(10), "listfix-no-such-command"));
  }

  /**
   * A command which hangs, with its output open and with its output closed.
   */
  @ParameterizedTest
  @ValueSource(strings = {"echo text; exec sleep 20", "echo text; exec sleep 20 >&-"})
  @EnabledOnOs(OS.LINUX)
  public void doesNotWaitForCommandWhichHangs(String script)
  {
    Optional<String> output = assertTimeoutPreemptively(Duration.ofSeconds(10),
      () -> DisplayScaling.readOutput(Duration.ofMillis(300), "sh", "-c", script));
    assertEquals(Optional.empty(), output);
  }
}

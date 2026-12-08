package listfix.view.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}

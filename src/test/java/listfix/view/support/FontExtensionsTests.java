package listfix.view.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@DisplayName("Application font")
public class FontExtensionsTests
{
  private static final String LATIN = "Test 1.mp3";
  private static final String CYRILLIC = "\u0414\u043E\u0440\u043E\u0433\u0430.mp3";

  private static boolean canDisplay(Font font, String text)
  {
    return font.canDisplayUpTo(text) == -1;
  }

  @Test
  @DisplayName("shows characters which are not in the chosen font")
  public void showsCharactersWhichAreNotInFont()
  {
    assumeTrue(canDisplay(new Font(Font.DIALOG, Font.PLAIN, 11), CYRILLIC), "No installed font has these characters");
    Optional<Font> latinFont = Arrays.stream(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
      .map(family -> new Font(family, Font.PLAIN, 11))
      .filter(font -> canDisplay(font, LATIN) && !canDisplay(font, CYRILLIC))
      .findFirst();
    assumeTrue(latinFont.isPresent(), "All installed fonts have these characters");

    Font font = FontExtensions.withFallback(latinFont.get());

    assertTrue(canDisplay(font, CYRILLIC), () -> "Characters missing in " + font);
    assertEquals(latinFont.get().getFamily(), font.getFamily());
  }

  @Test
  @DisplayName("keeps the chosen style and size")
  public void keepsStyleAndSize()
  {
    Font font = FontExtensions.withFallback(new Font(Font.SANS_SERIF, Font.BOLD, 17));

    assertEquals(Font.BOLD, font.getStyle());
    assertEquals(17, font.getSize());
  }
}

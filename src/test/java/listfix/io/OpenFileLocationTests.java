package listfix.io;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class OpenFileLocationTests
{
  @Test
  public void explorerCommandKeepsTwoSpaces()
  {
    Path path = Path.of("Music", "Artist -  Title.mp3");

    assertEquals(List.of("explorer.exe", "/select,", "\"" + path + "\""), OpenFileLocation.explorerCommand(path));
  }

  @Test
  public void explorerCommandQuotesAPathWithAComma()
  {
    Path path = Path.of("Music", "AC,DC.mp3");

    assertEquals(List.of("explorer.exe", "/select,", "\"" + path + "\""), OpenFileLocation.explorerCommand(path));
  }
}

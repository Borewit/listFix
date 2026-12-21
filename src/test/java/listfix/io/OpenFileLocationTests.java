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
    Path path = Path.of("Music", "Track  two spaces.mp3");
    List<String> command = OpenFileLocation.explorerCommand(path);
    assertEquals(List.of("explorer.exe", "/select,", path.toString()), command);
  }
}

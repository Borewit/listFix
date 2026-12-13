package listfix.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AvailableMediaDirectoriesTests
{
  private static final String UNC_PATH = "\\\\server\\music";
  private static final String UNAVAILABLE = "/not connected";

  @TempDir
  Path mediaDir;

  @Test
  public void containsPathsOfMappedDrive()
  {
    AvailableMediaDirectories available = new AvailableMediaDirectories(List.of(this.mediaDir.toString(), UNAVAILABLE), directory -> UNC_PATH);

    assertTrue(available.contains(this.mediaDir.resolve("track01.mp3").toString()));
    assertTrue(available.contains(UNC_PATH + "\\track01.mp3"));
    assertFalse(available.contains(UNAVAILABLE + "/track01.mp3"));
  }

  /**
   * The UNC path is not known if the network drives could not be listed.
   */
  @Test
  public void ignoresUnknownUncPath()
  {
    AvailableMediaDirectories available = new AvailableMediaDirectories(List.of(this.mediaDir.toString(), UNAVAILABLE), directory -> null);

    assertTrue(available.contains(this.mediaDir.resolve("track01.mp3").toString()));
    assertFalse(available.contains(UNAVAILABLE + "/track01.mp3"));
  }
}

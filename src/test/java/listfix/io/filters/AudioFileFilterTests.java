package listfix.io.filters;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AudioFileFilterTests
{
  @TempDir
  Path tempDir;

  private final AudioFileFilter filter = new AudioFileFilter();

  @Test
  public void acceptsDirectoriesToNavigateTo() throws IOException
  {
    File album = Files.createDirectory(this.tempDir.resolve("Album")).toFile();

    assertTrue(this.filter.accept(album), "Directory");
  }

  @Test
  public void acceptsMediaFiles() throws IOException
  {
    File track = Files.createFile(this.tempDir.resolve("track01.mp3")).toFile();
    File upperCase = Files.createFile(this.tempDir.resolve("TRACK02.FLAC")).toFile();

    assertTrue(this.filter.accept(track), "track01.mp3");
    assertTrue(this.filter.accept(upperCase), "TRACK02.FLAC");
  }

  @Test
  public void rejectsOtherFiles() throws IOException
  {
    File cover = Files.createFile(this.tempDir.resolve("cover.jpg")).toFile();
    File noExtension = Files.createFile(this.tempDir.resolve("README")).toFile();

    assertFalse(this.filter.accept(cover), "cover.jpg");
    assertFalse(this.filter.accept(noExtension), "README");
    assertFalse(this.filter.accept(this.tempDir.resolve("missing.mp3").toFile()), "File which does not exist");
  }
}

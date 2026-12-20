package listfix.io;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class FileDeleterTests
{
  @TempDir
  Path tempDir;

  private Path folder;
  private Path playlist;

  @BeforeEach
  public void createFolder() throws IOException
  {
    this.folder = Files.createDirectory(tempDir.resolve("Playlists"));
    this.playlist = Files.createFile(folder.resolve("test.m3u8"));
    Files.createFile(Files.createDirectories(folder.resolve("Sub").resolve("Deeper")).resolve("song.mp3"));
  }

  @Test
  public void deletesFolderWithSubfoldersCompletely() throws IOException
  {
    new FileDeleter(null).delete(folder);

    assertFalse(Files.exists(folder));
    assertTrue(Files.exists(tempDir));
  }

  @Test
  public void deletesOnlyTheGivenFile() throws IOException
  {
    new FileDeleter(null).delete(playlist);

    assertFalse(Files.exists(playlist));
    assertTrue(Files.exists(folder.resolve("Sub").resolve("Deeper").resolve("song.mp3")));
  }

  @Test
  public void movesFolderToRecycleBinAsAWhole() throws IOException
  {
    List<File> recycled = new ArrayList<>();

    new FileDeleter(recycled::add).delete(folder);

    assertEquals(List.of(folder.toFile()), recycled);
    assertTrue(Files.exists(playlist), "Should be left to the recycle bin");
  }

  @Test
  public void doesNotDeletePermanentlyIfRecycleBinFails()
  {
    FileDeleter fileDeleter = new FileDeleter(file -> false);

    assertThrows(IOException.class, () -> fileDeleter.delete(folder));
    assertTrue(Files.exists(playlist));
  }

  @Test
  public void skipsWhatIsInsideASelectedFolder()
  {
    Path other = tempDir.resolve("Playlists 2.m3u8");

    assertEquals(List.of(folder, other), FileDeleter.withoutNested(List.of(folder, playlist, other)));
  }
}

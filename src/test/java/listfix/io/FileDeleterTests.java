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
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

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

  @Test
  public void reportsIfRecycleBinRejectsTheFile()
  {
    // Like Desktop.moveToTrash() does for a link to a file which does not exist
    FileDeleter fileDeleter = new FileDeleter(file -> {
      throw new IllegalArgumentException("The file does not exist");
    });

    assertThrows(IOException.class, () -> fileDeleter.delete(playlist));
  }

  @Test
  public void findsLinkToFolderWithoutItsContents() throws IOException
  {
    Path target = Files.createDirectory(tempDir.resolve("Music"));
    Files.createFile(target.resolve("other.mp3"));
    Path link = folder.resolve("Link");
    try
    {
      Files.createSymbolicLink(link, target);
    }
    catch (IOException | UnsupportedOperationException e)
    {
      assumeTrue(false, "Not allowed to create a symbolic link");
    }

    assertEquals(Set.of(playlist, folder.resolve("Sub").resolve("Deeper").resolve("song.mp3"), link),
      Set.copyOf(FileDeleter.findFiles(folder)));
  }
}

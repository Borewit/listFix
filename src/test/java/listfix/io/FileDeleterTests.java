package listfix.io;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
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
    FileDeleter.delete(folder);

    assertFalse(Files.exists(folder));
    assertTrue(Files.exists(tempDir));
  }

  @Test
  public void deletesOnlyTheGivenFile() throws IOException
  {
    FileDeleter.delete(playlist);

    assertFalse(Files.exists(playlist));
    assertTrue(Files.exists(folder.resolve("Sub").resolve("Deeper").resolve("song.mp3")));
  }

  @Test
  public void throwsIfNotFound()
  {
    assertThrows(NoSuchFileException.class, () -> FileDeleter.delete(tempDir.resolve("missing.m3u8")));
  }

  @Test
  public void musicAndVideoAreMediaButPlaylistsAreNot()
  {
    assertTrue(FileDeleter.isMedia(Path.of("song.MP3")));
    assertTrue(FileDeleter.isMedia(Path.of("clip.mp4")));
    assertFalse(FileDeleter.isMedia(Path.of("list.m3u8")));
    assertFalse(FileDeleter.isMedia(Path.of("list.asx")));
    assertFalse(FileDeleter.isMedia(Path.of("cover.jpg")));
  }

  @Test
  public void videoFormatsOutsideThePlaybackListAreMedia()
  {
    assertTrue(FileDeleter.isMedia(Path.of("movie.mkv")));
    assertTrue(FileDeleter.isMedia(Path.of("clip.MOV")));
    assertTrue(FileDeleter.isMedia(Path.of("recording.m2ts")));
  }

  @Test
  public void recognizesMediaInTurkishLocale()
  {
    Locale original = Locale.getDefault();
    Locale.setDefault(Locale.forLanguageTag("tr-TR"));
    try
    {
      // In Turkish, "I".toLowerCase() is a dotless i
      assertTrue(FileDeleter.isMedia(Path.of("clip.AVI")));
      assertTrue(FileDeleter.isMedia(Path.of("tune.MID")));
      assertTrue(FileDeleter.isMedia(Path.of("movie.MKV")));
    }
    finally
    {
      Locale.setDefault(original);
    }
  }

  @Test
  public void skipsWhatIsInsideASelectedFolder()
  {
    Path other = tempDir.resolve("Playlists 2.m3u8");

    assertEquals(List.of(folder, other), FileDeleter.withoutNested(List.of(folder, playlist, other)));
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

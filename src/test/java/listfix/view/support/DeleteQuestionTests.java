package listfix.view.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DeleteQuestionTests
{
  private static final String CANNOT_BE_UNDONE = "\n\nThis cannot be undone.";

  @TempDir
  Path tempDir;

  private Path createFile(String name) throws IOException
  {
    Path file = tempDir.resolve(name);
    Files.createDirectories(file.getParent());
    return Files.createFile(file);
  }

  @Test
  public void namesASinglePlaylist() throws IOException
  {
    assertEquals("Are you sure you want to delete the playlist \"one.m3u8\"?" + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(createFile("one.m3u8")), false));
  }

  @Test
  public void countsSeveralPlaylists() throws IOException
  {
    assertEquals("Are you sure you want to delete 2 playlists?" + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(createFile("one.m3u8"), createFile("two.m3u")), false));
  }

  @Test
  public void tellsWhatIsInAFolder() throws IOException
  {
    createFile("Lists/one.m3u8");
    createFile("Lists/song.mp3");
    createFile("Lists/Sub/song.flac");

    assertEquals("Are you sure you want to delete the folder \"Lists\"?"
        + "\n\nEverything in this folder is deleted: 1 playlist, and 2 other files." + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(tempDir.resolve("Lists")), false));
  }

  @Test
  public void tellsAboutPlaylistsAndFoldersTogether() throws IOException
  {
    createFile("A/one.m3u8");
    createFile("B/two.m3u8");

    assertEquals("Are you sure you want to delete the playlist \"three.m3u8\" and 2 folders?"
        + "\n\nEverything in these folders is deleted: 2 playlists, and 0 other files." + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(createFile("three.m3u8"), tempDir.resolve("A"), tempDir.resolve("B")), false));
  }

  @Test
  public void tellsAboutTheRecycleBin() throws IOException
  {
    assertEquals("Are you sure you want to delete the playlist \"one.m3u8\"?\n\nIt is moved to the recycle bin, if the drive has one.",
      DeleteQuestion.make(List.of(createFile("one.m3u8")), true));
  }
}

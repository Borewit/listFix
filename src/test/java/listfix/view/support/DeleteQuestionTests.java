package listfix.view.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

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
      DeleteQuestion.make(List.of(createFile("one.m3u8"))));
  }

  @Test
  public void countsSeveralPlaylists() throws IOException
  {
    assertEquals("Are you sure you want to delete 2 playlists?" + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(createFile("one.m3u8"), createFile("two.m3u"))));
  }

  @Test
  public void tellsWhatIsInAFolder() throws IOException
  {
    createFile("Lists/one.m3u8");
    createFile("Lists/cover.jpg");
    createFile("Lists/Sub/notes.txt");

    assertEquals("Are you sure you want to delete the folder \"Lists\"?"
        + "\n\nEverything in this folder is deleted: 1 playlist, and 2 other files." + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(tempDir.resolve("Lists"))));
  }

  @Test
  public void tellsAboutPlaylistsAndFoldersTogether() throws IOException
  {
    createFile("A/one.m3u8");
    createFile("B/two.m3u8");

    assertEquals("Are you sure you want to delete the playlist \"three.m3u8\" and 2 folders?"
        + "\n\nEverything in these folders is deleted: 2 playlists, and 0 other files." + CANNOT_BE_UNDONE,
      DeleteQuestion.make(List.of(createFile("three.m3u8"), tempDir.resolve("A"), tempDir.resolve("B"))));
  }

  @Test
  public void refusesFolderWithMusic() throws IOException
  {
    createFile("Album/one.m3u8");
    createFile("Album/song.mp3");
    createFile("Album/Sub/song.flac");
    createFile("Album/cover.jpg");

    assertEquals(Optional.of("Cannot delete the folder \"Album\", as it contains 2 music or video files."
        + "\n\nlistFix() only deletes playlists, and folders without music or video. Nothing has been deleted."
        + "\n\nTo delete this folder, use a file manager, like Windows Explorer."),
      DeleteQuestion.refusal(List.of(tempDir.resolve("Album"))));
  }

  @Test
  public void refusesOnlyFoldersWithMusic() throws IOException
  {
    createFile("A/song.mp3");
    createFile("B/video.mp4");
    createFile("C/one.m3u8");

    assertEquals(Optional.of("Cannot delete 2 folders, as they contain 2 music or video files."
        + "\n\nlistFix() only deletes playlists, and folders without music or video. Nothing has been deleted."
        + "\n\nTo delete these folders, use a file manager, like Windows Explorer."),
      DeleteQuestion.refusal(List.of(tempDir.resolve("A"), tempDir.resolve("B"), tempDir.resolve("C"))));
  }

  @Test
  public void allowsPlaylistsAndFoldersWithoutMusic() throws IOException
  {
    createFile("Lists/one.m3u8");
    createFile("Lists/cover.jpg");

    assertEquals(Optional.empty(), DeleteQuestion.refusal(List.of(createFile("two.m3u8"), tempDir.resolve("Lists"))));
  }
}

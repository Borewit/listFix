package listfix.model.playlists;

import listfix.util.OperatingSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class PlaylistLoadTests
{
  @TempDir
  Path tempDir;

  /**
   * Copies a playlist from the test resources to the temporary directory, and loads it from there.
   */
  private Playlist loadPlaylistFixture(String name) throws IOException
  {
    Path playlistPath = this.tempDir.resolve(name);
    try (InputStream input = PlaylistLoadTests.class.getResourceAsStream("/playlists/" + name))
    {
      assertNotNull(input, "Test resource " + name);
      Files.copy(input, playlistPath);
    }
    return Playlist.load(playlistPath, null, PlaylistClosestMatchTests.playlistOptions);
  }

  @Test
  public void loadsPlaylistWithFolderNameEndingWithSpace() throws IOException
  {
    Playlist playlist = loadPlaylistFixture("folder-name-with-trailing-space.m3u8");

    List<String> fileNames = playlist.getEntries().stream().map(PlaylistEntry::getTrackFileName).collect(Collectors.toList());
    assertEquals(List.of(
      "01 - Uzngham -.opus",
      "02 - Oh well (part 1).opus",
      "01 - Across the universe (Triple J Like A version).opus"), fileNames);
    assertEquals(3, playlist.getMissingCount(), "The tracks do not exist, so every entry is missing");

    if (OperatingSystem.isWindows())
    {
      // A folder name cannot end with a space on Windows
      FilePlaylistEntry entry = (FilePlaylistEntry) playlist.getEntries().get(0);
      assertEquals("Uzngham -", entry.getTrackPath().getParent().getFileName().toString());
    }
  }

  /**
   * A parallel block is not a sequence, its tracks shall not be lost when loading and saving the playlist.
   */
  @ParameterizedTest
  @ValueSource(strings = {"parallel.smil", "parallel.wpl"})
  public void keepsTracksOfParallelBlock(String name) throws IOException
  {
    List<String> expected = List.of("a.mp3", "b.mp3", "c.mp3", "d.mp3", "e.mp3");

    Playlist playlist = loadPlaylistFixture(name);
    assertEquals(expected, trackFileNames(playlist));

    playlist.save(playlist.getType(), null);
    Playlist saved = Playlist.load(playlist.getPath(), null, PlaylistClosestMatchTests.playlistOptions);
    assertEquals(expected, trackFileNames(saved));
  }

  private static List<String> trackFileNames(Playlist playlist)
  {
    return playlist.getEntries().stream().map(PlaylistEntry::getTrackFileName).collect(Collectors.toList());
  }
}

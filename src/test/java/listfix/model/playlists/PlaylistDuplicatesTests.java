package listfix.model.playlists;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlaylistDuplicatesTests
{
  @TempDir
  Path tempDir;

  private Playlist load(String... lines) throws IOException
  {
    final Path path = Files.write(this.tempDir.resolve("list.m3u8"), List.of(lines));
    return Playlist.load(path, null, PlaylistClosestMatchTests.playlistOptions);
  }

  private static List<String> locations(Playlist playlist)
  {
    return playlist.getEntries().stream()
      .map(entry -> entry.isURL() ? entry.getTrackFileName() : ((FilePlaylistEntry) entry).getTrackPath().toString().replace('\\', '/'))
      .collect(Collectors.toList());
  }

  @Test
  public void keepsTracksWithSameNameInOtherFolder() throws IOException
  {
    Playlist playlist = load("album1/01.mp3", "album2/01.mp3", "01.mp3");

    assertEquals(0, playlist.removeDuplicates());

    assertEquals(List.of("album1/01.mp3", "album2/01.mp3", "01.mp3"), locations(playlist));
    assertFalse(playlist.isModified());
  }

  @Test
  public void removesSameTrackAndKeepsFirst() throws IOException
  {
    String absolute = this.tempDir.resolve("album1").resolve("01.mp3").toAbsolutePath().toString();
    Playlist playlist = load("album1/01.mp3", "album2/01.mp3", "album1/01.mp3", "album2/../album1/01.mp3", absolute);

    assertEquals(3, playlist.removeDuplicates());

    assertEquals(List.of("album1/01.mp3", "album2/01.mp3"), locations(playlist));
    assertTrue(playlist.isModified());
  }

  @Test
  public void comparesCompleteUrl() throws IOException
  {
    Playlist playlist = load("http://example.com/play?id=1", "http://example.com/play?id=2", "http://example.com/play?id=1");

    assertEquals(1, playlist.removeDuplicates());

    assertEquals(List.of("http://example.com/play?id=1", "http://example.com/play?id=2"), locations(playlist));
  }

  @Test
  public void equalEntriesHaveEqualHashCode() throws IOException
  {
    Playlist playlist = load("album1/01.mp3", this.tempDir.resolve("album1").resolve("01.mp3").toAbsolutePath().toString());

    assertEquals(playlist.get(0), playlist.get(1));
    assertEquals(playlist.get(0).hashCode(), playlist.get(1).hashCode());
  }

  @Test
  public void comparesNormalizedAbsolutePath() throws IOException
  {
    String folder = this.tempDir.toAbsolutePath().toString();
    String separator = this.tempDir.getFileSystem().getSeparator();
    Playlist playlist = load(
      String.join(separator, folder, "album1", "01.mp3"),
      String.join(separator, folder, ".", "album1", "01.mp3"),
      String.join(separator, folder, "album2", "..", "album1", "01.mp3"),
      String.join(separator, folder, "album2", "01.mp3"));

    assertEquals(2, playlist.removeDuplicates());
  }

  @Test
  public void playlistOpenedWithRelativePath() throws IOException
  {
    // Relative to the working directory, which has to be on the same drive
    Path folder = Files.createTempDirectory(Files.createDirectories(Path.of("build", "tmp")), "duplicates");
    Path path = folder.resolve("list.m3u8");
    Path track = folder.resolve("01.mp3");
    try
    {
      Files.createFile(track);
      Files.write(path, List.of("01.mp3", track.toAbsolutePath().toString()));
      Playlist playlist = Playlist.load(path, null, PlaylistClosestMatchTests.playlistOptions);

      assertEquals(1, playlist.removeDuplicates());
    }
    finally
    {
      Files.deleteIfExists(path);
      Files.deleteIfExists(track);
      Files.deleteIfExists(folder);
    }
  }
}

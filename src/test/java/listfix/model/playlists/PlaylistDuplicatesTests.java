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
}

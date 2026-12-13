package listfix.model.playlists;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlaylistRenameTrackTests
{
  @TempDir
  Path tempDir;

  @ParameterizedTest
  @ValueSource(strings = {"old.mp3", "album/old.mp3"})
  public void renamesTrack(String location) throws IOException
  {
    Path renamed = this.tempDir.resolve(location).resolveSibling("new.mp3");
    Files.createDirectories(renamed.getParent());
    Files.createFile(renamed);
    Path path = Files.writeString(this.tempDir.resolve("list.m3u8"), location + "\n");
    Playlist playlist = Playlist.load(path, null, PlaylistClosestMatchTests.playlistOptions);
    assertFalse(playlist.get(0).isFound());

    playlist.changeEntryFileName(0, "new.mp3");

    assertEquals(renamed, ((FilePlaylistEntry) playlist.get(0)).getAbsolutePath());
    assertTrue(playlist.get(0).isFound());
    assertTrue(playlist.isModified());

    playlist.save(playlist.getType(), null);
    assertEquals(renamed.toAbsolutePath().toString(), Files.readString(path).trim());
  }
}

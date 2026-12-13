package listfix.model.playlists;

import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.io.IPlaylistOptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tracks with a path relative to the playlist, in a playlist which is saved to another folder.
 */
public class PlaylistRelativePathTests
{
  @TempDir
  Path tempDir;

  private Path source;
  private Path target;
  private Path track;

  @BeforeEach
  public void createFiles() throws IOException
  {
    this.tempDir = this.tempDir.toRealPath();
    this.track = Files.createFile(Files.createDirectories(this.tempDir.resolve("lists").resolve("music")).resolve("a.mp3"));
    this.source = Files.writeString(this.tempDir.resolve("lists").resolve("list.m3u8"), "music/a.mp3\n");
    this.target = Files.createDirectories(this.tempDir.resolve("other").resolve("deep")).resolve("list.m3u8");
  }

  private static IPlaylistOptions options(boolean relativePaths)
  {
    final IPlaylistOptions options = PlaylistClosestMatchTests.playlistOptions;
    return (IPlaylistOptions) Proxy.newProxyInstance(IPlaylistOptions.class.getClassLoader(), new Class<?>[]{IPlaylistOptions.class},
      (proxy, method, args) -> method.getName().equals("getSavePlaylistsWithRelativePaths") ? (Object) relativePaths : method.invoke(options, args));
  }

  private static Playlist load(Path path, boolean relativePaths) throws IOException
  {
    return Playlist.load(path, null, options(relativePaths));
  }

  private void assertSaved(Path playlist, boolean relativePaths) throws IOException
  {
    String expected = (relativePaths ? playlist.getParent().relativize(this.track) : this.track).toString();
    assertEquals(expected, Files.readString(playlist).trim());
    assertFound(load(playlist, relativePaths));
  }

  private void assertFound(Playlist playlist)
  {
    FilePlaylistEntry entry = (FilePlaylistEntry) playlist.get(playlist.size() - 1);
    assertEquals(this.track, entry.getAbsolutePath());
    assertTrue(entry.isFound());
    entry.recheckFoundStatus();
    assertTrue(entry.isFound(), "Still found after checking again");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void savesToOtherFolder(boolean relativePaths) throws Exception
  {
    Playlist playlist = load(this.source, relativePaths);

    playlist.saveAs(this.target, PlaylistFormat.m3u8, null);

    assertSaved(this.target, relativePaths);
    assertFound(playlist);

    // And back
    playlist.saveAs(this.source, PlaylistFormat.m3u8, null);
    assertSaved(this.source, relativePaths);
    assertFound(playlist);
  }

  @Test
  public void savesPathWithParentFolderToOtherFolder() throws Exception
  {
    Files.writeString(this.source, Path.of("..", "lists", "music", "a.mp3").toString());
    Playlist playlist = load(this.source, true);

    playlist.saveAs(this.target, PlaylistFormat.m3u8, null);

    assertSaved(this.target, true);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void savesNewPlaylist(boolean relativePaths) throws Exception
  {
    Playlist playlist = Playlist.makeNewPersistentPlaylist(".m3u8", options(relativePaths));
    playlist.add(List.of(this.track), null);

    playlist.saveAs(this.target, PlaylistFormat.m3u8, null);

    assertSaved(this.target, relativePaths);
    assertFound(playlist);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void insertsTrackFromPlaylistInOtherFolder(boolean relativePaths) throws IOException
  {
    Files.writeString(this.target, "");
    Playlist playlist = load(this.target, relativePaths);
    playlist.addAllAt(0, load(this.source, relativePaths).getEntries());
    assertFound(playlist);

    playlist.save(playlist.getType(), null);

    assertSaved(this.target, relativePaths);
    assertFound(playlist);
  }

  @Test
  public void playsTrackFromPlaylistInOtherFolder() throws IOException
  {
    Files.writeString(this.target, "");
    Playlist playlist = load(this.target, true);
    playlist.addAllAt(0, load(this.source, true).getEntries());

    Playlist temporary = playlist.getSublist(new int[]{0});
    try
    {
      assertFound(temporary);
    }
    finally
    {
      Files.deleteIfExists(temporary.getPath());
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void failedSaveKeepsLocation(boolean relativePaths) throws IOException
  {
    Playlist playlist = load(this.source, relativePaths);

    assertThrows(Exception.class, () -> playlist.saveAs(this.tempDir.resolve("no such folder").resolve("list.m3u8"), PlaylistFormat.m3u8, null));

    assertFound(playlist);
    playlist.save(playlist.getType(), null);
    assertSaved(this.source, relativePaths);
  }

  /**
   * A path which does not have to change is written as it was.
   */
  @Test
  public void keepsRelativePathAsWritten() throws IOException
  {
    String path = Path.of("..", "lists", "music", "a.mp3").toString();
    Files.writeString(this.source, path);
    Playlist playlist = load(this.source, true);

    playlist.save(playlist.getType(), null);

    assertEquals(path, Files.readString(this.source).trim());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void repairsTrackOfAddedPlaylist(boolean relativePaths) throws IOException
  {
    Files.writeString(this.source, "gone/a.mp3");
    Files.writeString(this.target, "");
    Playlist playlist = load(this.target, relativePaths);
    playlist.add(List.of(this.source), null);
    FilePlaylistEntry entry = (FilePlaylistEntry) playlist.get(0);
    assertFalse(entry.isFound());

    assertTrue(entry.findNewLocation(new MediaFileIndex(List.of(this.track.toString())), false, relativePaths));
    playlist.save(playlist.getType(), null);

    assertSaved(this.target, relativePaths);
  }
}

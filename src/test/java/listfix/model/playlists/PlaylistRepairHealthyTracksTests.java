package listfix.model.playlists;

import listfix.config.IMediaLibrary;
import listfix.io.IPlaylistOptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repairing a playlist must not touch tracks which exist in the media library, also if another track has the same file name.
 */
public class PlaylistRepairHealthyTracksTests
{
  @TempDir
  Path tempDir;

  private Path library;
  private Path firstAlbum;
  private Path secondAlbum;

  @BeforeEach
  public void createFiles() throws IOException
  {
    this.tempDir = this.tempDir.toRealPath();
    this.library = this.tempDir.resolve("music");
    this.firstAlbum = createTrack(this.library.resolve("album1"));
    this.secondAlbum = createTrack(this.library.resolve("album2"));
  }

  private static Path createTrack(Path folder) throws IOException
  {
    return Files.createFile(Files.createDirectories(folder).resolve("01.mp3"));
  }

  private static IPlaylistOptions options(boolean relativePaths)
  {
    final IPlaylistOptions options = PlaylistClosestMatchTests.playlistOptions;
    return (IPlaylistOptions) Proxy.newProxyInstance(IPlaylistOptions.class.getClassLoader(), new Class<?>[]{IPlaylistOptions.class},
      (proxy, method, args) -> method.getName().equals("getSavePlaylistsWithRelativePaths") ? (Object) relativePaths : method.invoke(options, args));
  }

  private IMediaLibrary mediaLibrary(String mediaDirectory)
  {
    final Set<String> files = new TreeSet<>(Set.of(this.firstAlbum.toString(), this.secondAlbum.toString()));
    return new IMediaLibrary()
    {
      @Override
      public Set<String> getMediaDirectories()
      {
        return Set.of(mediaDirectory);
      }

      @Override
      public Set<String> getNestedDirectories()
      {
        return Set.of(firstAlbum.getParent().toString(), secondAlbum.getParent().toString());
      }

      @Override
      public Set<String> getNestedMediaFiles()
      {
        return files;
      }
    };
  }

  private Playlist load(Path track, boolean relativeTrack, boolean relativePaths) throws IOException
  {
    final Path location = relativeTrack ? this.tempDir.relativize(track) : track;
    final Path path = Files.writeString(this.tempDir.resolve("list.m3u8"), location + "\n");
    return Playlist.load(path, null, options(relativePaths));
  }

  private static void repair(Playlist playlist, IMediaLibrary library, boolean batch)
  {
    if (batch)
    {
      playlist.batchRepair(library, null);
    }
    else
    {
      playlist.repair(library, null);
    }
  }

  private static void assertUntouched(Path track, Playlist playlist)
  {
    assertEquals(track, ((FilePlaylistEntry) playlist.get(0)).getAbsolutePath());
    assertEquals(0, playlist.getFixedCount());
    assertFalse(playlist.isModified());
  }

  @ParameterizedTest(name = "relative track: {0}, save relative: {1}, batch: {2}")
  @CsvSource({
    "false, false, false", "false, false, true", "false, true, false", "false, true, true",
    "true, false, false", "true, false, true", "true, true, false", "true, true, true"})
  public void keepsTrackInMediaLibrary(boolean relativeTrack, boolean relativePaths, boolean batch) throws IOException
  {
    Playlist playlist = load(this.secondAlbum, relativeTrack, relativePaths);

    repair(playlist, mediaLibrary(this.library.toString()), batch);

    assertUntouched(this.secondAlbum, playlist);
  }

  /**
   * With UNC paths enabled, the media directory is on a mapped drive, while its files are listed with a UNC path.
   */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void keepsTrackListedWithOtherNotationThanMediaDirectory(boolean batch) throws IOException
  {
    Playlist playlist = load(this.secondAlbum, false, false);

    repair(playlist, mediaLibrary("Z:\\music"), batch);

    assertUntouched(this.secondAlbum, playlist);
  }

  /**
   * Windows does not distinguish upper and lower case in the location of a file.
   */
  @EnabledOnOs(OS.WINDOWS)
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void keepsTrackListedWithOtherCase(boolean batch) throws IOException
  {
    Playlist playlist = load(this.secondAlbum, false, false);
    this.firstAlbum = Path.of(this.firstAlbum.toString().toUpperCase());
    this.secondAlbum = Path.of(this.secondAlbum.toString().toUpperCase());

    repair(playlist, mediaLibrary("Z:\\music"), batch);

    assertUntouched(this.secondAlbum, playlist);
  }

  @ParameterizedTest
  @CsvSource({"false, false", "false, true", "true, false", "true, true"})
  public void movesTrackOutsideMediaLibrary(boolean relativeTrack, boolean batch) throws IOException
  {
    // Starts with the name of the media directory, but is not located in it
    Path outside = createTrack(this.tempDir.resolve("music2"));
    Playlist playlist = load(outside, relativeTrack, false);

    repair(playlist, mediaLibrary(this.library.toString()), batch);

    assertEquals(this.firstAlbum, ((FilePlaylistEntry) playlist.get(0)).getAbsolutePath());
    assertTrue(playlist.isModified());
  }
}

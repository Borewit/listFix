package listfix.model.playlists;

import listfix.json.JsonMediaLibrary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repairing a playlist while the media library has files on a drive which is not connected.
 */
public class PlaylistRepairUnavailableTests
{
  @TempDir
  Path tempDir;

  private final JsonMediaLibrary library = new JsonMediaLibrary();

  @BeforeEach
  public void addUnavailableDirectory()
  {
    // Sorted before the available directory
    addToLibrary(this.tempDir.resolve("a offline").resolve("song.mp3"));
  }

  private void addToLibrary(Path track)
  {
    this.library.getMediaDirectories().add(track.getParent().toString());
    this.library.getNestedDirectories().add(track.getParent().toString());
    this.library.getNestedMediaFiles().add(track.toString());
  }

  private Path createTrack(String folder) throws IOException
  {
    return Files.createFile(Files.createDirectory(this.tempDir.resolve(folder)).resolve("song.mp3"));
  }

  private Playlist repair(Path track, boolean batch) throws IOException
  {
    final Path path = Files.writeString(this.tempDir.resolve("list.m3u8"), track + "\n");
    final Playlist playlist = Playlist.load(path, null, PlaylistClosestMatchTests.playlistOptions);
    if (batch)
    {
      playlist.batchRepair(this.library, null);
    }
    else
    {
      playlist.repair(this.library, null);
    }
    return playlist;
  }

  private static void assertTrack(Path expected, Playlist playlist)
  {
    assertEquals(expected, ((FilePlaylistEntry) playlist.get(0)).getTrackPath());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void keepsExistingTrack(boolean batch) throws IOException
  {
    Path track = createTrack("outside");

    Playlist playlist = repair(track, batch);

    assertTrack(track, playlist);
    assertTrue(playlist.get(0).isFound());
    assertFalse(playlist.isModified());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void keepsLocationOfMissingTrack(boolean batch) throws IOException
  {
    Path track = this.tempDir.resolve("gone").resolve("song.mp3");

    Playlist playlist = repair(track, batch);

    assertTrack(track, playlist);
    assertFalse(playlist.isModified());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void usesAvailableTrackWithSameName(boolean batch) throws IOException
  {
    Path available = createTrack("b online");
    addToLibrary(available);

    Playlist playlist = repair(this.tempDir.resolve("gone").resolve("song.mp3"), batch);

    assertTrack(available, playlist);
    assertTrue(playlist.get(0).isFound());
  }

  /**
   * A file which was deleted since the media library was refreshed.
   */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void ignoresDeletedFile(boolean batch) throws IOException
  {
    Path deleted = createTrack("b online");
    addToLibrary(deleted);
    Files.delete(deleted);
    Path track = createTrack("outside");

    assertTrack(track, repair(track, batch));
  }
}

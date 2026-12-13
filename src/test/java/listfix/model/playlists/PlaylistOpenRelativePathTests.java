package listfix.model.playlists;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Opening a playlist with a path relative to the working directory, like on the command line.
 */
public class PlaylistOpenRelativePathTests
{
  // In the working directory, so its path has no folder
  private static final Path PLAYLIST = Path.of("PlaylistOpenRelativePathTests.m3u8");

  @TempDir
  Path tempDir;

  @BeforeEach
  @AfterEach
  public void deletePlaylist() throws IOException
  {
    Files.deleteIfExists(PLAYLIST);
  }

  private static FilePlaylistEntry open(Path playlist, String track) throws IOException
  {
    Files.writeString(playlist, track + "\n");
    return (FilePlaylistEntry) Playlist.load(playlist, null, PlaylistClosestMatchTests.playlistOptions).get(0);
  }

  @Test
  public void opensPlaylistWithMissingTrack() throws IOException
  {
    FilePlaylistEntry entry = open(PLAYLIST, "no such folder/song.mp3");

    assertFalse(entry.isFound());
    assertEquals(Path.of("no such folder", "song.mp3").toAbsolutePath(), entry.getAbsolutePath());
  }

  @Test
  public void opensPlaylistWithExistingTrack() throws IOException
  {
    assertTrue(open(PLAYLIST, "build.gradle").isFound());
  }

  @Test
  public void playlistHasAbsolutePath() throws IOException
  {
    Files.writeString(PLAYLIST, "");

    Playlist playlist = Playlist.load(PLAYLIST, null, PlaylistClosestMatchTests.playlistOptions);

    assertEquals(PLAYLIST.toAbsolutePath(), playlist.getPath());
  }

  /**
   * The parent of a symbolic link is the parent of the directory it refers to.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  public void followsSymbolicLink() throws IOException
  {
    Path folder = Files.createDirectories(this.tempDir.toRealPath().resolve("target").resolve("child")).getParent();
    Path link = Files.createSymbolicLink(this.tempDir.toRealPath().resolve("link"), folder.resolve("child"));
    Files.writeString(folder.resolve("list.m3u8"), "http://example.com/a\n");
    Path relative = Path.of("").toAbsolutePath().relativize(link).resolve("..").resolve("list.m3u8");

    Playlist playlist = Playlist.load(relative, null, PlaylistClosestMatchTests.playlistOptions);

    assertEquals(1, playlist.size());
    assertEquals(folder.resolve("list.m3u8"), playlist.getPath());
  }

  /**
   * Winamp writes paths which are relative to the drive of the playlist.
   */
  @Test
  public void resolvesPathRelativeToDrive()
  {
    Path folder = this.tempDir.toAbsolutePath().resolve("lists");
    Path track = this.tempDir.toAbsolutePath().resolve("music").resolve("song.mp3");
    Path relativeToDrive = track.getRoot().relativize(track);

    assertEquals(Path.of("..", "music", "song.mp3"), FilePlaylistEntry.fromDriveToFolder(folder.resolve("list.m3u"), relativeToDrive));
  }

  @Test
  @EnabledOnOs(OS.WINDOWS)
  public void findsTrackRelativeToDrive() throws IOException
  {
    Path track = Files.createFile(this.tempDir.resolve("song.mp3")).toAbsolutePath();
    Path playlist = Files.createDirectory(this.tempDir.resolve("lists")).resolve("list.m3u8");

    FilePlaylistEntry entry = open(playlist, track.getRoot().relativize(track).toString());

    assertTrue(entry.isFound());
    assertEquals(Path.of("..", "song.mp3"), entry.getTrackPath());
    assertEquals(track, entry.getAbsolutePath());
  }
}

package listfix.controller;

import listfix.config.MediaLibraryConfiguration;
import listfix.json.JsonMediaLibrary;
import listfix.view.support.ProgressWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MediaLibraryOperatorTests
{
  @TempDir
  Path mediaDir;

  private int writeCount;
  private MediaLibraryConfiguration configuration;
  private MediaLibraryOperator operator;

  @BeforeEach
  public void setUp()
  {
    this.writeCount = 0;
    // Keep the configuration in memory, to avoid touching the user's media library on disk
    this.configuration = new MediaLibraryConfiguration()
    {
      @Override
      public void write()
      {
        writeCount++;
      }
    };
    this.configuration.initPojo();
    this.operator = makeOperator(false);
  }

  private MediaLibraryOperator makeOperator(boolean alwaysUseUNCPaths)
  {
    return new MediaLibraryOperator(this.configuration, alwaysUseUNCPaths, new ProgressWorker<Void, Void>()
    {
      @Override
      protected Void doInBackground()
      {
        return null;
      }
    });
  }

  private JsonMediaLibrary library()
  {
    return this.configuration.getConfig();
  }

  @Test
  public void addDirectoryIndexesNestedDirectoriesAndMediaFiles() throws IOException
  {
    Path album = Files.createDirectory(this.mediaDir.resolve("Album"));
    Path track = Files.createFile(album.resolve("track01.mp3"));
    Files.createFile(album.resolve("cover.jpg"));

    this.operator.addDirectory(this.mediaDir.toString());

    assertEquals(Set.of(this.mediaDir.toString()), library().getMediaDirectories());
    assertEquals(Set.of(this.mediaDir.toString(), album.toString()), library().getNestedDirectories());
    assertEquals(Set.of(track.toString()), library().getNestedMediaFiles(), "Only media files should be indexed");
    assertEquals(1, this.writeCount, "Media library should be written to disk");
  }

  @Test
  public void refreshPicksUpRenamedAddedAndRemovedFiles() throws IOException
  {
    Path album = Files.createDirectory(this.mediaDir.resolve("Album"));
    Path track1 = Files.createFile(album.resolve("track01.mp3"));
    Path track2 = Files.createFile(album.resolve("track02.mp3"));
    this.operator.addDirectory(this.mediaDir.toString());

    // Change the media directory behind the back of the application
    Path renamedTrack1 = Files.move(track1, album.resolve("01 - Renamed.mp3"));
    Files.delete(track2);
    Path newAlbum = Files.createDirectory(this.mediaDir.resolve("New Album"));
    Path newTrack = Files.createFile(newAlbum.resolve("track01.flac"));

    this.operator.refresh();

    Set<String> files = library().getNestedMediaFiles();
    assertEquals(Set.of(renamedTrack1.toString(), newTrack.toString()), files);
    assertFalse(files.contains(track1.toString()), "Renamed file should no longer be listed under its old name");
    assertTrue(library().getNestedDirectories().contains(newAlbum.toString()), "New directory should be indexed");
    assertEquals(2, this.writeCount, "Refreshed media library should be written to disk");
  }

  @Test
  public void refreshKeepsMediaDirectories() throws IOException
  {
    this.operator.addDirectory(this.mediaDir.toString());

    this.operator.refresh();

    assertEquals(Set.of(this.mediaDir.toString()), library().getMediaDirectories());
  }

  @Test
  public void refreshWithUncPathsEnabledKeepsLocalPaths() throws IOException
  {
    Path track = Files.createFile(this.mediaDir.resolve("track01.mp3"));

    makeOperator(true).addDirectory(this.mediaDir.toString());

    assertEquals(Set.of(this.mediaDir.toString()), library().getMediaDirectories());
    assertEquals(Set.of(this.mediaDir.toString()), library().getNestedDirectories());
    assertEquals(Set.of(track.toString()), library().getNestedMediaFiles());
  }

  /**
   * A media directory on a drive which is not connected.
   */
  @Test
  public void refreshKeepsFilesOfUnavailableDirectory() throws IOException
  {
    Path online = Files.createDirectory(this.mediaDir.resolve("online"));
    Path offline = Files.createDirectory(this.mediaDir.resolve("offline"));
    Path removedTrack = Files.createFile(online.resolve("removed.mp3"));
    Path offlineAlbum = Files.createDirectory(offline.resolve("Album"));
    Path offlineTrack = Files.createFile(offlineAlbum.resolve("track01.mp3"));
    this.operator.addDirectory(online.toString());
    this.operator.addDirectory(offline.toString());

    Path disconnected = Files.move(offline, this.mediaDir.resolve("disconnected"));
    Files.delete(removedTrack);
    Path newTrack = Files.createFile(online.resolve("new.mp3"));
    this.operator.refresh();

    assertEquals(Set.of(online.toString(), offline.toString()), library().getMediaDirectories());
    assertEquals(Set.of(online.toString(), offline.toString(), offlineAlbum.toString()), library().getNestedDirectories());
    assertEquals(Set.of(newTrack.toString(), offlineTrack.toString()), library().getNestedMediaFiles());

    // Connected again, with other contents
    Files.move(disconnected, offline);
    Files.delete(offlineTrack);
    this.operator.refresh();

    assertEquals(Set.of(newTrack.toString()), library().getNestedMediaFiles());
  }

  @Test
  public void addDirectoryKeepsFilesOfUnavailableDirectory() throws IOException
  {
    Path online = Files.createDirectory(this.mediaDir.resolve("online"));
    Path offline = Files.createDirectory(this.mediaDir.resolve("offline"));
    Path offlineTrack = Files.createFile(offline.resolve("track01.mp3"));
    this.operator.addDirectory(offline.toString());
    Files.move(offline, this.mediaDir.resolve("disconnected"));

    this.operator.addDirectory(online.toString());

    assertEquals(Set.of(offlineTrack.toString()), library().getNestedMediaFiles());
  }

  /**
   * With UNC paths enabled, the files of a mapped drive are listed with a UNC path.
   */
  @Test
  public void refreshKeepsUncPathsOfUnavailableMappedDrive()
  {
    final String track = "\\\\server\\music\\track01.mp3";
    library().getMediaDirectories().add("Z:\\not connected");
    library().getNestedMediaFiles().add(track);

    makeOperator(true).refresh();

    assertEquals(Set.of(track), library().getNestedMediaFiles());
  }

  @Test
  public void findsOnlyFilesOfAvailableDirectories() throws IOException
  {
    Path online = Files.createDirectory(this.mediaDir.resolve("online"));
    Path offline = Files.createDirectory(this.mediaDir.resolve("offline"));
    Path onlineTrack = Files.createFile(online.resolve("track01.mp3"));
    Path offlineTrack = Files.createFile(offline.resolve("track01.mp3"));
    this.operator.addDirectory(online.toString());
    this.operator.addDirectory(offline.toString());
    assertEquals(Set.of(onlineTrack.toString(), offlineTrack.toString()), library().findAvailableMediaFiles());

    Files.move(offline, this.mediaDir.resolve("disconnected"));

    assertEquals(Set.of(onlineTrack.toString()), library().findAvailableMediaFiles());
  }
}

package listfix.model.playlists;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class MediaFileIndexTests
{
  private static String path(String... segments)
  {
    return String.join(File.separator, segments);
  }

  @Test
  public void findsMediaFileByFileName()
  {
    String track = path("music", "Album", "track.mp3");
    MediaFileIndex index = new MediaFileIndex(List.of(path("music", "Album", "other.mp3"), track));

    assertEquals(track, index.find("track.mp3", true));
    assertNull(index.find("missing.mp3", true));
    assertNull(index.find("Album", true), "A folder name is not a file name");
  }

  @Test
  public void ignoresCaseOnlyWhenAskedTo()
  {
    String track = path("music", "Album", "Track.MP3");
    MediaFileIndex index = new MediaFileIndex(List.of(track));

    assertNull(index.find("track.mp3", true));
    assertEquals(track, index.find("track.mp3", false));
    assertEquals(track, index.find("TRACK.mp3", false));
    assertEquals(track, index.find("Track.MP3", true));
  }

  /**
   * A letter outside the Basic Multilingual Plane, which takes two characters in a string.
   */
  @Test
  public void ignoresCaseOfSupplementaryCharacters()
  {
    String track = path("music", "\uD801\uDC00.mp3");
    MediaFileIndex index = new MediaFileIndex(List.of(track));

    assertNull(index.find("\uD801\uDC28.mp3", true));
    assertEquals(track, index.find("\uD801\uDC28.mp3", false));
  }

  @Test
  public void firstMediaFileWinsWhenFileNamesAreEqual()
  {
    String first = path("music", "Album A", "track.mp3");
    String second = path("music", "Album B", "track.mp3");
    String third = path("music", "Album C", "TRACK.mp3");
    MediaFileIndex index = new MediaFileIndex(List.of(first, second, third));

    assertEquals(first, index.find("track.mp3", true));
    assertEquals(third, index.find("TRACK.mp3", true));
    assertEquals(first, index.find("TRACK.mp3", false), "The first media file ignoring case");
  }

  @Test
  public void emptyMediaLibrary()
  {
    assertNull(new MediaFileIndex(List.of()).find("track.mp3", false));
  }

  @Test
  public void containsPath()
  {
    MediaFileIndex index = new MediaFileIndex(List.of("\\\\server\\music\\album2\\01.mp3"));

    assertTrue(index.contains("\\\\server\\music\\album2\\01.mp3", true));
    assertFalse(index.contains("\\\\SERVER\\Music\\album2\\01.mp3", true));
    assertTrue(index.contains("\\\\SERVER\\Music\\album2\\01.mp3", false));
    assertFalse(index.contains("\\\\server\\music\\album1\\01.mp3", false));
  }
}

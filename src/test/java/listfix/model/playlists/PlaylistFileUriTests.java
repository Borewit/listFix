package listfix.model.playlists;

import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.config.IMediaLibrary;
import listfix.io.IPlaylistOptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.AnnotatedElementContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.io.TempDirFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Playlists which refer to a track with a file: URI.
 */
public class PlaylistFileUriTests
{
  @TempDir
  Path tempDir;

  private Path track;
  private String uri;

  @BeforeEach
  public void createTrack() throws IOException
  {
    this.track = Files.createFile(Files.createDirectory(this.tempDir.resolve("music")).resolve("a b.mp3")).toAbsolutePath();
    this.uri = this.track.toUri().toASCIIString();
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

  private static String content(String extension, String location)
  {
    switch (extension)
    {
      case "m3u8":
        return location + "\n";
      case "pls":
        return "[playlist]\nFile1=" + location + "\nNumberOfEntries=1\nVersion=2\n";
      case "xspf":
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><playlist version=\"1\" xmlns=\"http://xspf.org/ns/0/\"><trackList><track><location>"
          + location + "</location></track></trackList></playlist>";
      case "rss":
        return "<?xml version=\"1.0\"?><rss version=\"2.0\"><channel><title>t</title><link>http://x/</link><description>d</description>"
          + "<item><title>i</title><enclosure url=\"" + location + "\" length=\"1\" type=\"audio/mpeg\"/></item></channel></rss>";
      case "atom":
        return "<?xml version=\"1.0\"?><feed xmlns=\"http://www.w3.org/2005/Atom\"><title>t</title><id>urn:x</id><updated>2020-01-01T00:00:00Z</updated>"
          + "<entry><title>i</title><id>urn:y</id><updated>2020-01-01T00:00:00Z</updated><link rel=\"enclosure\" href=\"" + location + "\"/></entry></feed>";
      default:
        throw new IllegalArgumentException(extension);
    }
  }

  private Path write(String extension, String location) throws IOException
  {
    return Files.writeString(this.tempDir.resolve("list." + extension), content(extension, location));
  }

  private void assertRefersToTrack(Playlist playlist)
  {
    assertEquals(1, playlist.size());
    FilePlaylistEntry entry = (FilePlaylistEntry) playlist.get(0);
    assertEquals(this.track, entry.getAbsolutePath());
    assertTrue(entry.isFound(), "Track is found");
  }

  private IMediaLibrary mediaLibrary()
  {
    return new IMediaLibrary()
    {
      @Override
      public Set<String> getMediaDirectories()
      {
        return Set.of(track.getParent().toString());
      }

      @Override
      public Set<String> getNestedDirectories()
      {
        return getMediaDirectories();
      }

      @Override
      public Set<String> getNestedMediaFiles()
      {
        return Set.of(track.toString());
      }
    };
  }

  @ParameterizedTest
  @ValueSource(strings = {"m3u8", "pls", "xspf", "rss", "atom"})
  public void keepsUriOfExistingTrack(String extension) throws IOException
  {
    Path path = write(extension, this.uri);
    Playlist playlist = load(path, false);
    assertRefersToTrack(playlist);

    playlist.save(playlist.getType(), null);

    assertTrue(Files.readString(path).contains(this.uri), "URI is unchanged");
    assertRefersToTrack(load(path, false));
  }

  @ParameterizedTest
  @ValueSource(strings = {"m3u8", "pls", "xspf", "rss", "atom"})
  public void savesWithRelativePaths(String extension) throws IOException
  {
    Path path = write(extension, this.uri);
    Playlist playlist = load(path, true);

    playlist.save(playlist.getType(), null);

    // RSS and Atom have no notation for a relative path
    assertEquals(extension.equals("rss") || extension.equals("atom"), Files.readString(path).contains("file:"));
    assertRefersToTrack(load(path, true));
  }

  @ParameterizedTest
  @ValueSource(strings = {"m3u8", "pls", "xspf", "rss", "atom"})
  public void repairedTrackIsSavedAsUri(String extension) throws IOException
  {
    Path path = write(extension, this.uri.replace("/music/", "/gone/"));
    Playlist playlist = load(path, false);
    assertEquals(1, playlist.getMissingCount());

    assertEquals(1, playlist.repair(mediaLibrary(), null).size());
    playlist.save(playlist.getType(), null);

    assertTrue(Files.readString(path).contains(this.uri), "Repaired URI");
    assertRefersToTrack(load(path, false));
  }

  @ParameterizedTest
  @EnumSource(PlaylistFormat.class)
  public void convertsToEveryFormat(PlaylistFormat format) throws Exception
  {
    for (String location : List.of(this.uri, this.track.toString()))
    {
      Playlist playlist = load(write("m3u8", location), false);
      Path target = this.tempDir.resolve("converted." + format);

      playlist.saveAs(target, format, null);

      assertRefersToTrack(load(target, false));
    }
  }

  @Test
  public void convertsUriToPath() throws Exception
  {
    Playlist playlist = load(write("xspf", this.uri), false);
    Path target = this.tempDir.resolve("converted.m3u8");

    playlist.saveAs(target, PlaylistFormat.m3u8, null);

    assertEquals(this.track.toString(), Files.readString(target).trim());
  }

  @Test
  public void keepsUriOfMissingTrackAsWritten() throws IOException
  {
    String missing = "file://localhost/gone/J%C3%B3ga%20(live).mp3";
    Path path = write("m3u8", missing);
    Playlist playlist = load(path, false);
    assertEquals("J\u00f3ga (live).mp3", playlist.get(0).getTrackFileName());
    assertFalse(playlist.get(0).isFound());

    playlist.save(playlist.getType(), null);

    assertEquals(missing, Files.readString(path).trim());
  }

  /**
   * On other systems than Windows a backslash can be part of a name, which is encoded in a URI.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  public void findsTrackWithBackslashInName() throws IOException
  {
    this.track = Files.createFile(this.track.resolveSibling("a\\b.mp3"));
    this.uri = this.track.toUri().toASCIIString();
    assertTrue(this.uri.endsWith("a%5Cb.mp3"));
    Path path = write("m3u8", this.uri);
    Playlist playlist = load(path, false);
    assertRefersToTrack(playlist);

    playlist.save(playlist.getType(), null);

    assertEquals(this.uri, Files.readString(path).trim());
  }

  /**
   * A backslash in a path is read as a separator, so a name with a backslash can only be written as a URI.
   */
  @ParameterizedTest
  @EnumSource(PlaylistFormat.class)
  @DisabledOnOs(OS.WINDOWS)
  public void convertsTrackWithBackslashInName(PlaylistFormat format) throws Exception
  {
    this.track = Files.createFile(this.track.resolveSibling("a\\b.mp3"));
    this.uri = this.track.toUri().toASCIIString();
    for (boolean relativePaths : new boolean[]{false, true})
    {
      Playlist playlist = load(write("xspf", this.uri), relativePaths);
      Path target = this.tempDir.resolve("converted." + format);

      playlist.saveAs(target, format, null);

      assertRefersToTrack(load(target, relativePaths));
    }
  }

  /**
   * The playlist is in a folder below the working directory: with "..", a folder which is added twice may go unnoticed.
   */
  @ParameterizedTest
  @EnumSource(value = PlaylistFormat.class, names = {"pls", "rss", "atom"})
  @DisabledOnOs(OS.WINDOWS)
  public void convertsPlaylistWithRelativePath(PlaylistFormat format, @TempDir(factory = InBuildDirectory.class) Path directory) throws Exception
  {
    Path relativeDirectory = Path.of("").toAbsolutePath().relativize(directory.toAbsolutePath());
    this.track = Files.createFile(Files.createDirectory(directory.resolve("music")).resolve("a\\b.mp3")).toAbsolutePath();
    this.uri = this.track.toUri().toASCIIString();
    Path source = Files.writeString(relativeDirectory.resolve("list.m3u8"), "file:music/a%5Cb.mp3\n");
    for (boolean relativePaths : new boolean[]{false, true})
    {
      Path target = relativeDirectory.resolve("converted." + format);
      Playlist playlist = load(source, relativePaths);

      playlist.saveAs(target, format, null);

      assertTrue(Files.readString(target).contains(this.uri), "Relative paths: " + relativePaths);
    }
  }

  static class InBuildDirectory implements TempDirFactory
  {
    @Override
    public Path createTempDirectory(AnnotatedElementContext elementContext, ExtensionContext extensionContext) throws IOException
    {
      return Files.createTempDirectory(Files.createDirectories(Path.of("build")).toAbsolutePath(), "playlist");
    }
  }

  /**
   * A player may not encode a hash or a question mark, which are no part of the path of a valid URI.
   */
  @ParameterizedTest
  @EnumSource(value = PlaylistFormat.class, names = {"rss", "atom"})
  public void convertsUriWithHashWhichIsNotEncoded(PlaylistFormat format) throws Exception
  {
    this.track = Files.createFile(this.track.resolveSibling("a#b.mp3"));
    this.uri = this.track.toUri().toASCIIString();
    Playlist playlist = load(write("m3u8", this.uri.replace("%23", "#")), false);
    assertRefersToTrack(playlist);
    Path target = this.tempDir.resolve("converted." + format);

    playlist.saveAs(target, format, null);

    assertTrue(Files.readString(target).contains(this.uri));
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void keepsRelativeUri(boolean relativePaths) throws IOException
  {
    Path path = write("m3u8", "file:music/a%20b.mp3");
    Playlist playlist = load(path, relativePaths);
    assertRefersToTrack(playlist);

    playlist.save(playlist.getType(), null);

    assertEquals("file:music/a%20b.mp3", Files.readString(path).trim());
    assertRefersToTrack(load(path, relativePaths));
  }

  /**
   * RSS and Atom need a valid absolute URI, also if the playlist which is converted has another notation.
   */
  @ParameterizedTest
  @CsvSource({"rss, false", "rss, true", "atom, false", "atom, true"})
  public void convertsToValidAbsoluteUri(PlaylistFormat format, boolean relativePaths) throws Exception
  {
    for (String location : List.of("file:music/a%20b.mp3", "file:music/a b.mp3", this.uri.replace("%20", " ")))
    {
      Playlist playlist = load(write("m3u8", location), relativePaths);
      assertRefersToTrack(playlist);
      Path target = this.tempDir.resolve("converted." + format);

      playlist.saveAs(target, format, null);

      assertTrue(Files.readString(target).contains(this.uri), location);
      assertRefersToTrack(load(target, relativePaths));
    }
  }

  @Test
  public void keepsUriWhichIsNotEncoded() throws IOException
  {
    String location = this.uri.replace("%20", " ");
    Path path = write("m3u8", location);
    Playlist playlist = load(path, false);

    playlist.save(playlist.getType(), null);

    assertEquals(location, Files.readString(path).trim());
  }
}

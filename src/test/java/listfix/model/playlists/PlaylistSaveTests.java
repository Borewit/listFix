package listfix.model.playlists;

import io.github.borewit.lizzy.content.Content;
import io.github.borewit.lizzy.playlist.Media;
import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.io.datatransfer.PlaylistTransferObject;
import listfix.io.playlists.LizzyPlaylistUtil;
import listfix.view.support.IProgressObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class PlaylistSaveTests
{
  private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");
  private static final String BOM = "\ufeff";
  private static final String JAPANESE = "\u65e5\u672c.mp3";
  private static final String ACCENTED = "caf\u00e9.mp3";

  @TempDir
  Path tempDir;

  private Path write(String name, String text, Charset encoding) throws IOException
  {
    return Files.write(this.tempDir.resolve(name), text.getBytes(encoding));
  }

  /**
   * The playlists have URL entries, as a file entry is written with a path which depends on the operating system.
   */
  private static String entry(String name)
  {
    return "http://example.com/" + name;
  }

  private static Playlist load(Path path) throws IOException
  {
    return Playlist.load(path, null, PlaylistClosestMatchTests.playlistOptions);
  }

  private static String normalize(byte[] content, Charset encoding)
  {
    return new String(content, encoding).replace("\r\n", "\n");
  }

  private void assertSavedUnchanged(String name, String text, Charset encoding) throws IOException
  {
    Path path = write(name, text, encoding);
    Playlist playlist = load(path);
    playlist.save(playlist.getType(), null);
    assertEquals(text, normalize(Files.readAllBytes(path), encoding));
  }

  @ParameterizedTest
  @ValueSource(strings = {"list.m3u", "list.m3u8"})
  public void keepsUtf8WithoutByteOrderMark(String name) throws IOException
  {
    assertSavedUnchanged(name, entry(JAPANESE) + "\n" + entry(ACCENTED) + "\n", StandardCharsets.UTF_8);
  }

  @Test
  public void keepsUtf8WithByteOrderMark() throws IOException
  {
    assertSavedUnchanged("list.m3u", BOM + entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
  }

  /**
   * An M3U8 playlist is UTF-8 by definition, also if another application wrote it in another text encoding.
   */
  @ParameterizedTest
  @ValueSource(strings = {"windows-1252", "UTF-8", "UTF-16LE"})
  public void writesM3u8AsUtf8WithoutByteOrderMark(String encoding) throws IOException
  {
    String byteOrderMark = encoding.startsWith("UTF") ? BOM : "";
    Path path = write("list.m3u8", byteOrderMark + entry(ACCENTED) + "\n", Charset.forName(encoding));
    Playlist playlist = load(path);
    playlist.addAllAt(1, load(write("japanese.m3u8", entry(JAPANESE) + "\n", StandardCharsets.UTF_8)).getEntries());

    playlist.save(playlist.getType(), null);

    assertEquals(entry(ACCENTED) + "\n" + entry(JAPANESE) + "\n", normalize(Files.readAllBytes(path), StandardCharsets.UTF_8));
  }

  /**
   * The text encoding cannot be recognised, but the bytes are written as they were read.
   */
  @ParameterizedTest
  @ValueSource(strings = {"windows-1251", "Shift_JIS"})
  public void keepsUnknownTextEncoding(String encoding) throws IOException
  {
    String name = encoding.equals("Shift_JIS") ? "\u30b8\u30e7\u30f3.mp3" : "\u041f\u0435\u0441\u043d\u044f.mp3";
    assertSavedUnchanged("list.m3u", entry(name) + "\n", Charset.forName(encoding));
  }

  @Test
  public void keepsWindows1252() throws IOException
  {
    assertSavedUnchanged("list.m3u", entry(ACCENTED) + "\n", WINDOWS_1252);
  }

  @Test
  public void keepsUtf16OfPls() throws IOException
  {
    Path path = write("list.pls",
      BOM + "[playlist]\nFile1=" + entry(JAPANESE) + "\nNumberOfEntries=1\nVersion=2\n", StandardCharsets.UTF_16LE);
    Playlist playlist = load(path);
    playlist.save(playlist.getType(), null);

    String saved = normalize(Files.readAllBytes(path), StandardCharsets.UTF_16LE);
    assertTrue(saved.startsWith(BOM + "["), saved);
    assertTrue(saved.contains("File1=" + entry(JAPANESE) + "\n"), saved);
  }

  private Playlist loadWithTrackWhichDoesNotFit(Path path) throws IOException
  {
    Playlist playlist = load(path);
    playlist.addAllAt(playlist.size(), load(write("japanese.m3u8", entry(JAPANESE) + "\n", StandardCharsets.UTF_8)).getEntries());
    return playlist;
  }

  private static void assertNamesTrack(Throwable failure)
  {
    assertEquals(entry(JAPANESE), LizzyPlaylistUtil.findUnmappableText(failure).orElseThrow().getText());
  }

  @Test
  public void refusesTrackWhichDoesNotFitInTextEncoding() throws Exception
  {
    Path path = write("list.m3u", entry(ACCENTED) + "\n", WINDOWS_1252);
    byte[] original = Files.readAllBytes(path);
    Playlist playlist = loadWithTrackWhichDoesNotFit(path);

    assertNamesTrack(assertThrows(IOException.class, () -> playlist.save(playlist.getType(), null)));

    assertArrayEquals(original, Files.readAllBytes(path));
    assertTrue(playlist.isModified(), "Changes are still to be saved");

    // What the user is offered instead
    Path m3u8 = LizzyPlaylistUtil.toM3u8Path(path);
    playlist.saveAs(m3u8, PlaylistFormat.m3u8, null);
    assertEquals(entry(ACCENTED) + "\n" + entry(JAPANESE) + "\n", normalize(Files.readAllBytes(m3u8), StandardCharsets.UTF_8));
    assertArrayEquals(original, Files.readAllBytes(path));
    assertEquals(m3u8, playlist.getPath());
  }

  /**
   * In windows-1252 this name has the same bytes as another name in UTF-8, as which it would be read back.
   */
  @Test
  public void refusesNameWhichWouldBeReadBackAsOtherName() throws Exception
  {
    String name = "\u00c3\u00a9.mp3";
    Playlist playlist = load(write("list.m3u8", entry(name) + "\n", StandardCharsets.UTF_8));
    Path m3u = this.tempDir.resolve("ambiguous.m3u");

    IOException failure = assertThrows(IOException.class, () -> playlist.saveAs(m3u, PlaylistFormat.m3u, null));

    assertEquals(entry(name), LizzyPlaylistUtil.findUnmappableText(failure).orElseThrow().getText());
    assertFalse(Files.exists(m3u));
    Path m3u8 = LizzyPlaylistUtil.toM3u8Path(m3u);
    playlist.saveAs(m3u8, PlaylistFormat.m3u8, null);
    assertEquals(entry(name), load(m3u8).get(0).getTrackFileName());
  }

  @Test
  public void refusesToChangeTextEncodingOfPls() throws Exception
  {
    Path path = write("list.pls", "[playlist]\nFile1=" + entry(ACCENTED) + "\nNumberOfEntries=1\nVersion=2\n", WINDOWS_1252);
    byte[] original = Files.readAllBytes(path);
    Playlist playlist = loadWithTrackWhichDoesNotFit(path);

    IOException failure = assertThrows(IOException.class, () -> playlist.save(playlist.getType(), null));

    assertTrue(LizzyPlaylistUtil.findUnmappableText(failure).orElseThrow().getText().contains(entry(JAPANESE)));
    assertArrayEquals(original, Files.readAllBytes(path));
  }

  @Test
  public void failedConversionLeavesPlaylistAsItWas() throws Exception
  {
    Path m3u8 = write("list.m3u8", entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
    Path m3u = this.tempDir.resolve("converted.m3u");
    Playlist playlist = load(m3u8);

    assertNamesTrack(assertThrows(IOException.class, () -> playlist.saveAs(m3u, PlaylistFormat.m3u, null)));

    assertFalse(Files.exists(m3u));
    assertEquals(m3u8, playlist.getPath());
    assertEquals(PlaylistFormat.m3u8, playlist.getType());
  }

  @Test
  public void failedSaveAsKeepsLocationOfTracks() throws Exception
  {
    Path path = write("list.m3u8", "sub/track.mp3\n" + entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
    Path track = this.tempDir.resolve("sub").resolve("track.mp3");
    Playlist playlist = load(path);
    Path other = Files.createDirectory(this.tempDir.resolve("other")).resolve("list.m3u");

    assertNamesTrack(assertThrows(IOException.class, () -> playlist.saveAs(other, PlaylistFormat.m3u, null)));

    assertEquals(Path.of("sub", "track.mp3"), ((FilePlaylistEntry) playlist.get(0)).getTrackPath());
    playlist.save(playlist.getType(), null);
    assertEquals(track, ((FilePlaylistEntry) load(path).get(0)).getAbsolutePath());
  }

  @Test
  public void failedSaveAsKeepsUriNotation() throws Exception
  {
    String content = this.tempDir.resolve("track.mp3").toUri() + "\n" + entry(JAPANESE) + "\n";
    Path path = write("list.m3u8", content, StandardCharsets.UTF_8);
    Playlist playlist = load(path);

    assertThrows(IOException.class, () -> playlist.saveAs(this.tempDir.resolve("list.m3u"), PlaylistFormat.m3u, null));

    playlist.save(playlist.getType(), null);
    assertEquals(content, normalize(Files.readAllBytes(path), StandardCharsets.UTF_8));
  }

  @Test
  public void temporaryPlaylistIsOnlyM3u8IfNeeded() throws IOException
  {
    Path path = write("list.m3u8", entry(ACCENTED) + "\n" + entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
    Playlist playlist = load(path);
    for (int row = 0; row < 2; row++)
    {
      Playlist temporary = playlist.getSublist(new int[]{row});
      try
      {
        assertEquals(row == 0 ? PlaylistFormat.m3u : PlaylistFormat.m3u8, temporary.getType());
        assertEquals(playlist.get(row).getTrackFileName(), load(temporary.getPath()).get(0).getTrackFileName());
      }
      finally
      {
        Files.deleteIfExists(temporary.getPath());
      }
    }
  }

  @Test
  public void transfersEveryCharacter() throws IOException
  {
    io.github.borewit.lizzy.playlist.Playlist source = new io.github.borewit.lizzy.playlist.Playlist();
    source.getRootSequence().addComponent(new Media(new Content(entry(JAPANESE))));
    ByteArrayOutputStream stream = new ByteArrayOutputStream();
    PlaylistTransferObject.serialize(source, stream);

    Media media = (Media) PlaylistTransferObject.deserialize(new ByteArrayInputStream(stream.toByteArray())).getRootSequence().getComponents().get(0);
    assertEquals(entry(JAPANESE), media.getSource().toString());
  }

  @Test
  public void m3u8PathKeepsNameOfPlaylist()
  {
    assertEquals(Path.of("music", "list.m3u8"), LizzyPlaylistUtil.toM3u8Path(Path.of("music", "list.m3u")));
    assertEquals(Path.of("Vol. 1.m3u8"), LizzyPlaylistUtil.toM3u8Path(Path.of("Vol. 1.pls")));
    assertEquals(Path.of("list.m3u8"), LizzyPlaylistUtil.toM3u8Path(Path.of("list")));
  }

  @Test
  public void usesTextEncodingOfNewFormat() throws Exception
  {
    Path m3u = write("list.m3u", entry(ACCENTED) + "\n", WINDOWS_1252);
    Path m3u8 = this.tempDir.resolve("converted.m3u8");
    load(m3u).saveAs(m3u8, PlaylistFormat.m3u8, null);
    assertEquals(entry(ACCENTED) + "\n", normalize(Files.readAllBytes(m3u8), StandardCharsets.UTF_8));
  }

  @Test
  public void failedSaveLeavesPlaylistUnchanged() throws IOException
  {
    Path path = write("list.m3u", entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
    byte[] original = Files.readAllBytes(path);
    Playlist playlist = load(path);

    // Progress is reported while the playlist is being written
    IProgressObserver<String> failingObserver = new IProgressObserver<>()
    {
      @Override
      public void reportProgress(int progress)
      {
        throw new IllegalStateException("Writing failed");
      }

      @Override
      public void reportProgress(int progress, String state)
      {
        reportProgress(progress);
      }

      @Override
      public boolean getCancelled()
      {
        return false;
      }
    };

    assertThrows(IOException.class, () -> playlist.save(playlist.getType(), failingObserver));
    assertArrayEquals(original, Files.readAllBytes(path));
  }

  @Test
  public void failedSaveKeepsTextEncoding() throws IOException
  {
    Path path = write("list.m3u", entry(ACCENTED) + "\n", WINDOWS_1252);
    Playlist playlist = loadWithTrackWhichDoesNotFit(path);
    assertThrows(IOException.class, () -> playlist.save(playlist.getType(), null));

    playlist.remove(new int[]{1});
    playlist.save(playlist.getType(), null);
    assertEquals(entry(ACCENTED) + "\n", normalize(Files.readAllBytes(path), WINDOWS_1252));
  }

  @Test
  public void keepsFilePermissionsAndSymbolicLink() throws IOException
  {
    Path path = write("list.m3u", entry("a.mp3") + "\n", StandardCharsets.UTF_8);
    assumeTrue(Files.getFileAttributeView(path, PosixFileAttributeView.class) != null, "Requires POSIX file permissions");
    Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-rw-r--"));
    Path link = Files.createSymbolicLink(this.tempDir.resolve("link.m3u"), path);

    Playlist playlist = load(link);
    playlist.save(playlist.getType(), null);

    assertTrue(Files.isSymbolicLink(link));
    assertEquals("rw-rw-r--", PosixFilePermissions.toString(Files.getPosixFilePermissions(path)));
  }
}

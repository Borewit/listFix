package listfix.model.playlists;

import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.view.support.IProgressObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

  @ParameterizedTest
  @ValueSource(strings = {"list.m3u", "list.m3u8"})
  public void keepsUtf8WithByteOrderMark(String name) throws IOException
  {
    assertSavedUnchanged(name, BOM + entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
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

  @Test
  public void fallsBackToUtf8WithByteOrderMark() throws Exception
  {
    Path m3u8 = write("list.m3u8", entry(JAPANESE) + "\n", StandardCharsets.UTF_8);
    Path m3u = this.tempDir.resolve("converted.m3u");
    load(m3u8).saveAs(m3u, PlaylistFormat.m3u, null);
    assertEquals(BOM + entry(JAPANESE) + "\n", normalize(Files.readAllBytes(m3u), StandardCharsets.UTF_8));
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
    Playlist playlist = load(path);
    Playlist japanese = load(write("japanese.m3u8", entry(JAPANESE) + "\n", StandardCharsets.UTF_8));
    playlist.addAllAt(1, japanese.getEntries());

    // A directory in place of the playlist makes writing fail, after the playlist has been converted to UTF-8
    Files.delete(path);
    Files.createDirectory(path);
    assertThrows(IOException.class, () -> playlist.save(playlist.getType(), null));
    Files.delete(path);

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

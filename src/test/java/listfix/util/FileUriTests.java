package listfix.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FileUriTests
{
  @Test
  public void isFileUri()
  {
    assertTrue(FileUri.isFileUri("file:///music/a.mp3"));
    assertTrue(FileUri.isFileUri("FILE:/music/a.mp3"));
    assertFalse(FileUri.isFileUri("http://host/a.mp3"));
    assertFalse(FileUri.isFileUri("file.mp3"));
    assertFalse(FileUri.isFileUri("C:\\Music\\file:a.mp3"));
  }

  @ParameterizedTest
  @CsvSource({
    // URI, path on Windows, path on other systems
    "file:///C:/Music/a%20b.mp3, C:/Music/a b.mp3, /C:/Music/a b.mp3",
    "file:/C:/Music/a.mp3, C:/Music/a.mp3, /C:/Music/a.mp3",
    "file://C:/Music/a.mp3, C:/Music/a.mp3, /C:/Music/a.mp3",
    "file:///C%3A/Music/a.mp3, C:/Music/a.mp3, /C:/Music/a.mp3",
    "file:///C:\\Music\\a.mp3, C:\\Music\\a.mp3, /C:/Music/a.mp3",
    "file:///music/a%5Cb.mp3, /music/a\\b.mp3, /music/a\\b.mp3",
    "file://server/share/a%20b.mp3, //server/share/a b.mp3, //server/share/a b.mp3",
    "file:////server/share/a.mp3, //server/share/a.mp3, //server/share/a.mp3",
    "file:///music/a%20b.mp3, /music/a b.mp3, /music/a b.mp3",
    "file:/music/a.mp3, /music/a.mp3, /music/a.mp3",
    "file://localhost/music/a.mp3, /music/a.mp3, /music/a.mp3",
    "FILE:///music/a.mp3, /music/a.mp3, /music/a.mp3",
    "file:Album/a.mp3, Album/a.mp3, Album/a.mp3",
  })
  public void toPath(String uri, String windowsPath, String otherPath)
  {
    assertEquals(windowsPath, FileUri.toPath(uri, true));
    assertEquals(otherPath, FileUri.toPath(uri, false));
  }

  @ParameterizedTest
  @CsvSource({
    "file:///music/a b.mp3, /music/a b.mp3",
    "file:///music/100%.mp3, /music/100%.mp3",
    "file:///music/100% pure.mp3, /music/100% pure.mp3",
    "file:///music/a+b.mp3, /music/a+b.mp3",
    "file:///music/a%23b#c.mp3, /music/a#b#c.mp3",
    "file:///music/J%C3%B3ga.mp3, /music/J\u00f3ga.mp3",
    "file:///music/J\u00f3ga%20.mp3, /music/J\u00f3ga .mp3",
    // Not UTF-8, and a null character
    "file:///music/J%F3ga.mp3, /music/J%F3ga.mp3",
    "file:///music/a%00b.mp3, /music/a%00b.mp3",
  })
  public void decodesLeniently(String uri, String path)
  {
    assertEquals(path, FileUri.toPath(uri, false));
  }
}

package listfix.io;

import listfix.util.OperatingSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class FileUtilsTests
{

  @TempDir
  public File mediaFolder;

  @Test
  public void getFileExtension()
  {
    assertEquals("mp3", FileUtils.getFileExtension("audio.mp3"));
    assertNull(FileUtils.getFileExtension("audio"));
  }

  @Test
  public void isMediaFile()
  {
    assertTrue(FileUtils.isMediaFile("audio.mp3"), "audio.mp3");
    assertTrue(FileUtils.isMediaFile("audio.MP3"), "audio.MP3");
    assertTrue(FileUtils.isMediaFile("audio.mP3"), "audio.mP3");
    assertFalse(FileUtils.isMediaFile("notepad.exe"), "notepad.exe");
    assertFalse(FileUtils.isMediaFile("audio"), "audio");
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "mp3", "wma", "flac", "ogg", "wav", "midi", "cda", "mpg", "mpeg", "m2v", "avi", "m4v", "flv", "mid", "mp2", "mp1",
    "aac", "asx", "m4a", "mp4", "nsv", "aiff", "au", "wmv", "asf", "mpc",
    "opus", "wv", "ape", "oga", "mka", "weba", "webm", "dsf", "dff", "aif", "m4b", "tta", "spx"
  })
  public void recognisesMediaExtension(String extension)
  {
    assertTrue(FileUtils.isMediaFile("track." + extension), extension);
    assertTrue(FileUtils.isMediaFile("track." + extension.toUpperCase()), extension.toUpperCase());
  }

  @ParameterizedTest
  @ValueSource(strings = {"jpg", "png", "txt", "cue", "log", "nfo", "m3u", "m3u8", "pls", "exe"})
  public void rejectsOtherExtension(String extension)
  {
    assertFalse(FileUtils.isMediaFile("file." + extension), extension);
  }

  @Test
  public void getRelativePath() throws IOException
  {
    File playlistFolder = Files.createDirectory(this.mediaFolder.toPath().resolve("playlists")).toFile();
    File playlistFile = new File(playlistFolder, "playlist.m3u8");
    assertTrue(playlistFile.createNewFile(), "Create playlist.m3u8");
    File trackFile = Path.of(this.mediaFolder.getPath(), "Madonna", "Like a Prayer.mp3").toFile();
    assertEquals(Path.of("..", "Madonna", "Like a Prayer.mp3").toString(), FileUtils.getRelativePath(trackFile, playlistFile));
  }

  @Test
  public void getRelativePathWithUncommonRoot() throws IOException
  {
    Path trackPath = Path.of("C:", "music", "track.flac");
    Path playlistFile = Path.of("D:", "playlist", "playlist.m3u8");
    Path result = FileUtils.getRelativePath(trackPath, playlistFile);
    if (OperatingSystem.isWindows())
    {
      assertEquals(trackPath, result, "getRelativePath() should preserve absolute path of there is no common root");
    }
    // ToDo: check this can be ported to Unix as well
  }

  @ParameterizedTest
  @CsvSource({
    "C:\\Music, C:\\Music",
    "C:\\Music\\Album, C:\\Music",
    "C:\\Music\\Album\\track.mp3, C:\\Music",
    "C:\\Music\\track.mp3, C:\\Music\\",
    "C:\\Music\\track.mp3, C:\\",
    "C:\\Music/Album/track.mp3, C:\\Music",
    "\\\\server\\share\\track.mp3, \\\\server\\share",
    "/home/user/Music/track.mp3, /home/user/Music",
    "/home/user/Music/track.mp3, /",
    "/home/user/Music/track.mp3, /home/user/Music/",
    "/tmp/Music\\/track.mp3, /tmp/Music\\",
    "//server/share\\Album, //server/share",
  })
  public void isInDirectory(String path, String directory)
  {
    assertTrue(FileUtils.isInDirectory(path, directory, false));
  }

  @ParameterizedTest
  @CsvSource({
    "C:\\Music2, C:\\Music",
    "C:\\Music2\\track.mp3, C:\\Music",
    "C:\\Music.old\\track.mp3, C:\\Music",
    "C:\\Music, C:\\Music\\Album",
    "D:\\Music\\track.mp3, C:\\Music",
    "\\\\server\\share2\\track.mp3, \\\\server\\share",
    "/home/user/Music2/track.mp3, /home/user/Music",
    "c:\\music\\track.mp3, C:\\Music",
    // A backslash is part of a name in a path starting with a slash
    "/tmp/Music/Album, /tmp/Music\\",
    "/tmp/Music\\Album, /tmp/Music",
  })
  public void isNotInDirectory(String path, String directory)
  {
    assertFalse(FileUtils.isInDirectory(path, directory, false));
  }

  @Test
  public void isInDirectoryIgnoringCase()
  {
    assertTrue(FileUtils.isInDirectory("c:\\music\\track.mp3", "C:\\Music", true));
    assertFalse(FileUtils.isInDirectory("c:\\music2\\track.mp3", "C:\\Music", true));
  }

  @Test
  public void isInAnyDirectory()
  {
    List<String> directories = List.of("C:\\Music", "D:\\Audio");
    assertTrue(FileUtils.isInAnyDirectory("D:\\Audio\\track.mp3", directories, false));
    assertFalse(FileUtils.isInAnyDirectory("D:\\Audiobooks\\track.mp3", directories, false));
  }
}

package listfix.util;

import java.io.File;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PathSanitizer tests")
public class PathSanitizerTests
{
  @Test
  @DisplayName("Handle Windows path containing illegal character \"?\"")
  public void checkMediaMimeTypeMappingsPresence()
  {

    // Windows specific
    boolean isWindows = File.separatorChar == '\\';
    if (isWindows) {
      assertEquals("..\\Dillon\\2011 - This Silence Kills\\03. Thirteen _ Thirtyfive.flac", PathSanitizer.makePath("..\\Dillon\\2011 - This Silence Kills\\03. Thirteen ? Thirtyfive.flac").toString());
      assertEquals(".\\Dillon\\2011 - This Silence Kills\\03. Thirteen _ Thirtyfive.flac", PathSanitizer.makePath(".\\Dillon\\2011 - This Silence Kills\\03. Thirteen ? Thirtyfive.flac").toString());
      assertEquals("\\Dillon\\2011 - This Silence Kills\\03. Thirteen _ Thirtyfive.flac", PathSanitizer.makePath("\\Dillon\\2011 - This Silence Kills\\03. Thirteen ? Thirtyfive.flac").toString());
      assertEquals("Dillon\\2011 - This Silence Kills\\03. Thirteen _ Thirtyfive.flac", PathSanitizer.makePath("Dillon\\2011 - This Silence Kills\\03. Thirteen ? Thirtyfive.flac").toString());
      assertEquals("D:\\Dillon\\2011 - This Silence Kills\\03. Thirteen _ Thirtyfive.flac", PathSanitizer.makePath("D:\\Dillon\\2011 - This Silence Kills\\03. Thirteen ? Thirtyfive.flac").toString());
      assertEquals("D:Dillon\\2011 - This Silence Kills\\03. Thirteen _ Thirtyfive.flac", PathSanitizer.makePath("D:Dillon\\2011 - This Silence Kills\\03. Thirteen ? Thirtyfive.flac").toString());
    }
  }

  @Test
  @DisplayName("Remove trailing spaces from a Windows path segment")
  public void removeTrailingSpacesFromWindowsPathSegment()
  {
    assertEquals("Uzngham -", PathSanitizer.sanitizeWindowsPath("Uzngham - "));
    assertEquals("Across the universe (triple j like a version)", PathSanitizer.sanitizeWindowsPath("Across the universe (triple j like a version)   "));
    assertEquals("_", PathSanitizer.sanitizeWindowsPath(" "), "A segment of spaces only should not become empty");
    assertEquals("_CON", PathSanitizer.sanitizeWindowsPath("CON "), "Reserved device name followed by a space");
  }

  @Test
  @DisplayName("Keep Windows path segments which are valid")
  public void keepValidWindowsPathSegment()
  {
    assertEquals(" leading space", PathSanitizer.sanitizeWindowsPath(" leading space"));
    assertEquals("inner  space", PathSanitizer.sanitizeWindowsPath("inner  space"));
    assertEquals("trailing dot.", PathSanitizer.sanitizeWindowsPath("trailing dot."));
    assertEquals("..", PathSanitizer.sanitizeWindowsPath(".."));
    assertEquals(".", PathSanitizer.sanitizeWindowsPath("."));
    assertEquals("", PathSanitizer.sanitizeWindowsPath(""));
  }

  @Test
  @EnabledOnOs(OS.WINDOWS)
  @DisplayName("Handle Windows path with a folder name ending with a space")
  public void makePathWithTrailingSpaceInFolderName()
  {
    assertEquals("..\\Music\\A\\Anass Oublaid\\Uzngham -\\01 - Uzngham -.opus",
      PathSanitizer.makePath("..\\Music\\A\\Anass Oublaid\\Uzngham - \\01 - Uzngham -.opus").toString());
    assertEquals("D:\\Music\\Album\\track.mp3", PathSanitizer.makePath("D:\\Music \\Album  \\track.mp3 ").toString());
  }

  @Test
  @DisplayName("Keep the leading double separator of a Windows UNC path")
  public void keepUncPrefixOnWindows()
  {
    assertEquals("\\\\server\\share\\Album\\track.mp3", PathSanitizer.sanitize("\\\\server\\share\\Album\\track.mp3", true));
    assertEquals("\\\\server\\share\\Album\\track.mp3", PathSanitizer.sanitize("//server/share/Album/track.mp3", true));
    assertEquals("\\\\server\\share\\Album\\track _.mp3", PathSanitizer.sanitize("\\\\server\\share\\Album \\track ?.mp3", true));
    assertEquals("\\\\server\\share", PathSanitizer.sanitize("\\\\server\\share", true));
  }

  @Test
  @DisplayName("Do not turn other Windows paths into a UNC path")
  public void keepOtherWindowsPaths()
  {
    assertEquals("\\Album\\track.mp3", PathSanitizer.sanitize("\\Album\\track.mp3", true), "Path relative to the root of the drive");
    assertEquals("\\server", PathSanitizer.sanitize("\\\\server", true), "Share name is missing, which is not a valid UNC path");
    assertEquals("\\Album\\track.mp3", PathSanitizer.sanitize("\\\\\\Album\\track.mp3", true), "Three leading separators");
    assertEquals("C:\\Album\\track.mp3", PathSanitizer.sanitize("C:\\\\Album\\track.mp3", true), "Repeated separator within the path");
    assertEquals("..\\Album\\track.mp3", PathSanitizer.sanitize("../Album/track.mp3", true));
  }

  @Test
  @DisplayName("Unix paths are not affected by the UNC rule")
  public void unixPathStartingWithTwoSeparators()
  {
    assertEquals("/server/share/track.mp3", PathSanitizer.sanitize("//server/share/track.mp3", false));
    assertEquals("/home/user/AC:DC/what?.mp3", PathSanitizer.sanitize("/home/user/AC:DC/what?.mp3", false));
  }

  @Test
  @EnabledOnOs(OS.WINDOWS)
  @DisplayName("A UNC path is an absolute path on Windows")
  public void makeUncPath()
  {
    assertTrue(PathSanitizer.makePath("\\\\server\\share\\Album\\track.mp3").isAbsolute());
    assertEquals("\\\\server\\share\\Album\\track.mp3", PathSanitizer.makePath("//server/share/Album/track.mp3").toString());
  }
}

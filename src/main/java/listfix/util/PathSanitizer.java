package listfix.util;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Sanitize path name to prevent it cannot be read by Path
 */
public class PathSanitizer
{

  private static final boolean IS_WINDOWS = File.separatorChar == '\\';

  public static String sanitize(String input)
  {
    return sanitize(input, IS_WINDOWS);
  }

  /**
   * @param input     Path to sanitize
   * @param isWindows True to apply the rules of Windows, false to apply the rules of Unix
   */
  static String sanitize(String input, boolean isWindows)
  {
    String separator = isWindows ? "\\" : "/";
    String[] parts = input.split("[/\\\\]+");  // split on both / and \ for safety

    StringBuilder sanitizedPath = new StringBuilder();

    if (isWindows && isUncPath(input, parts))
    {
      // The first part is empty, the separator following it completes the leading "\\\\" of the UNC path
      sanitizedPath.append(separator);
    }

    for (int i = 0; i < parts.length; i++) {
      String part = parts[i];

      String sanitizedPart;
      if (isWindows && i == 0 && part.matches("^[a-zA-Z]:.*")) {
        sanitizedPart = part.substring(0, 2) + sanitizeWindowsPath(part.substring(2));
      }
      else {
          sanitizedPart = isWindows ? sanitizeWindowsPath(part) : sanitizeUnixPath(part);
      }

      if (i > 0) {
        sanitizedPath.append(separator);
      }
      sanitizedPath.append(sanitizedPart);
    }

    return sanitizedPath.toString();
  }

  /**
   * A UNC path starts with two separators, followed by a server and a share name: "\\\\server\\share".
   *
   * @param parts The input split on its separators, the first part is empty if the input starts with a separator
   */
  private static boolean isUncPath(String input, String[] parts)
  {
    return input.length() > 2 && isSeparator(input.charAt(0)) && isSeparator(input.charAt(1)) && !isSeparator(input.charAt(2))
      && parts.length >= 3;
  }

  private static boolean isSeparator(char character)
  {
    return character == '/' || character == '\\';
  }

  /**
   * Sanitizes a single segment of a Windows path.
   */
  static String sanitizeWindowsPath(String input)
  {
    String sanitized = input.replaceAll("[\\\\/:*?\"<>|]", "_");

    // A path segment cannot end with a space on Windows, the Windows API strips those as well
    String trimmed = sanitized.replaceAll(" +$", "");
    if (!trimmed.equals(sanitized))
    {
      sanitized = trimmed.isEmpty() ? "_" : trimmed;
    }

    if (sanitized.matches("(?i)^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?$")) {
      sanitized = "_" + sanitized;
    }

    return sanitized;
  }

  private static String sanitizeUnixPath(String input) {
    return input.replace("/", "_");
  }

  public static Path makePath(String path)
  {
    // Now we can safely call Paths.get after sanitizing
    return Paths.get(sanitize(path));
  }
}

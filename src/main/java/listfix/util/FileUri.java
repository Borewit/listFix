package listfix.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the <code>file:</code> URIs found in playlists.
 * Not every player encodes these properly, therefore text which is not a valid URI, like one with spaces, is accepted as well.
 */
public final class FileUri
{
  private static final String SCHEME = "file:";
  private static final Pattern AUTHORITY = Pattern.compile("//([^/\\\\]*)(.*)", Pattern.DOTALL);
  private static final Pattern DRIVE = Pattern.compile("[a-zA-Z]:");
  private static final Pattern ROOTED_DRIVE = Pattern.compile("/[a-zA-Z]:([/\\\\].*)?", Pattern.DOTALL);

  private FileUri()
  {
  }

  public static boolean isFileUri(String text)
  {
    return text.regionMatches(true, 0, SCHEME, 0, SCHEME.length());
  }

  /**
   * Tells if the text is a properly encoded URI with an absolute path, and nothing following the path.
   */
  public static boolean isValidAbsoluteUri(String text)
  {
    try
    {
      final URI uri = new URI(text);
      // An unencoded "#" or "?" is taken for a part of the name by toPath()
      return uri.getPath() != null && uri.getPath().startsWith("/") && uri.getRawQuery() == null && uri.getRawFragment() == null;
    }
    catch (URISyntaxException e)
    {
      return false;
    }
  }

  /**
   * Returns the path a <code>file:</code> URI refers to.
   */
  public static String toPath(String fileUri)
  {
    return toPath(fileUri, File.separatorChar == '\\');
  }

  /**
   * @param fileUri   Text for which {@link #isFileUri(String)} is true
   * @param isWindows True to return a path for Windows, on which a drive letter is not preceded by a slash
   */
  static String toPath(String fileUri, boolean isWindows)
  {
    String path = fileUri.substring(SCHEME.length());
    Matcher matcher = AUTHORITY.matcher(path);
    if (matcher.matches())
    {
      String authority = matcher.group(1);
      path = matcher.group(2);
      if (DRIVE.matcher(authority).matches())
      {
        // Malformed, but common: file://C:/Music/track.mp3
        path = "/" + authority + path;
      }
      else if (!authority.isEmpty() && !authority.equalsIgnoreCase("localhost"))
      {
        path = "//" + authority + path;
      }
    }
    if (!isWindows)
    {
      // Malformed: a backslash which is part of a name has to be encoded, so this is a separator
      path = path.replace('\\', '/');
    }
    path = decode(path);
    return isWindows && ROOTED_DRIVE.matcher(path).matches() ? path.substring(1) : path;
  }

  /**
   * Decodes the percent-encoded UTF-8 characters.
   * A percent sign which is not followed by two hexadecimal digits is kept.
   *
   * @return The text unchanged if it does not decode to valid text, as it is probably not encoded
   */
  private static String decode(String text)
  {
    if (text.indexOf('%') < 0)
    {
      return text;
    }
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    ByteArrayOutputStream decoded = new ByteArrayOutputStream(bytes.length);
    int i = 0;
    while (i < bytes.length)
    {
      int high = bytes[i] == '%' && i + 2 < bytes.length ? Character.digit(bytes[i + 1], 16) : -1;
      int low = high >= 0 ? Character.digit(bytes[i + 2], 16) : -1;
      if (low >= 0)
      {
        decoded.write(high * 16 + low);
        i += 3;
      }
      else
      {
        decoded.write(bytes[i]);
        i++;
      }
    }
    try
    {
      String result = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(decoded.toByteArray())).toString();
      // A path cannot contain a null character
      return result.indexOf('\0') < 0 ? result : text;
    }
    catch (CharacterCodingException e)
    {
      return text;
    }
  }
}

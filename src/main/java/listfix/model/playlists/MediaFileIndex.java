package listfix.model.playlists;

import java.io.File;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Looks up the media files of the media library by file name.
 * The index is built once, after which a lookup does not depend on the size of the media library.
 * An index does not change after it has been built, and can be used by multiple threads.
 */
public final class MediaFileIndex
{
  private final Map<String, String> filesByName = new HashMap<>();
  private final Map<String, String> filesByNameIgnoringCase = new HashMap<>();

  /**
   * @param mediaFiles Paths of the media files in the media library
   */
  public MediaFileIndex(Collection<String> mediaFiles)
  {
    for (String mediaFile : mediaFiles)
    {
      final String fileName = new File(mediaFile).getName();
      // Of the media files sharing a file name, the first one is the match
      this.filesByName.putIfAbsent(fileName, mediaFile);
      this.filesByNameIgnoringCase.putIfAbsent(foldCase(fileName), mediaFile);
    }
  }

  /**
   * Finds the media file with the given file name.
   *
   * @param fileName      File name to look for, without a folder
   * @param caseSensitive False to ignore the difference between upper and lower case
   * @return Path of the first media file in the media library with that file name, null if there is none
   */
  public String find(String fileName, boolean caseSensitive)
  {
    return caseSensitive ? this.filesByName.get(fileName) : this.filesByNameIgnoringCase.get(foldCase(fileName));
  }

  /**
   * Two strings have the same folded value if, and only if, {@link String#equalsIgnoreCase(String)} considers them equal.
   */
  private static String foldCase(String value)
  {
    final StringBuilder folded = new StringBuilder(value.length());
    value.codePoints()
      .map(codePoint -> Character.toLowerCase(Character.toUpperCase(codePoint)))
      .forEach(folded::appendCodePoint);
    return folded.toString();
  }
}

package listfix.config;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

public interface IMediaLibrary
{
  /**
   * User configured top level media directories.
   * Used to search media files in
   */
  Set<String> getMediaDirectories();

  /**
   * Cached nested directories, derived from media-directories
   */
  Set<String> getNestedDirectories();

  /**
   * Cached nested files, derived from media-directories
   */
  Set<String> getNestedMediaFiles();

  /**
   * The cached nested files, without those on a drive which is not connected.
   * Use this to find a new location for a track.
   */
  default Set<String> findAvailableMediaFiles()
  {
    final AvailableMediaDirectories available = new AvailableMediaDirectories(this.getMediaDirectories());
    return this.getNestedMediaFiles().stream()
      .filter(available::contains)
      .collect(Collectors.toCollection(LinkedHashSet::new));
  }
}

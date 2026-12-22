package listfix.io;

import listfix.io.playlists.LizzyPlaylistUtil;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Deletes playlists, and folders with everything in them, permanently.
 */
public final class FileDeleter
{
  /**
   * Lower case extensions of music and video files, in addition to {@link FileUtils#mediaExtensions}.
   * Only used to protect these from being deleted, so they do not affect searching for tracks.
   */
  private static final Set<String> MORE_MEDIA_EXTENSIONS = Set.of(
    // Video
    "mkv", "mov", "qt", "3gp", "3g2", "ts", "m2ts", "mts", "vob", "ogv", "divx", "rm", "rmvb", "f4v",
    // Audio
    "ac3", "dts", "amr", "caf", "ra", "m4p", "aa", "aax", "aifc", "shn", "tak", "ofr", "wave");

  private FileDeleter()
  {
  }

  /**
   * Deletes a file, or a folder with everything in it.
   *
   * @throws IOException if it has not been deleted, or only partly
   */
  public static void delete(Path path) throws IOException
  {
    if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS))
    {
      throw new NoSuchFileException(path.toString());
    }
    FileUtils.deleteRecursively(path);
  }

  /**
   * @return The paths, without those which are inside another one, as these are deleted with that folder
   */
  public static List<Path> withoutNested(Collection<Path> paths)
  {
    return paths.stream()
      .filter(path -> paths.stream().noneMatch(other -> !path.equals(other) && path.startsWith(other)))
      .distinct()
      .collect(Collectors.toList());
  }

  /**
   * @return All files in a folder, and in the folders in it.
   *         A link to a folder counts as a file, as only the link is deleted.
   */
  public static List<Path> findFiles(Path folder) throws IOException
  {
    try (Stream<Path> walk = Files.walk(folder))
    {
      return walk.filter(path -> !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)).collect(Collectors.toList());
    }
    catch (UncheckedIOException e)
    {
      throw e.getCause();
    }
  }

  /**
   * @return True for music and video files, which listFix() does not delete
   */
  public static boolean isMedia(Path file)
  {
    if (LizzyPlaylistUtil.isPlaylist(file))
    {
      return false;
    }
    return FileUtils.isMediaFile(file) || FileUtils.getExtension(file.getFileName().toString())
      .map(extension -> MORE_MEDIA_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT)))
      .orElse(false);
  }
}

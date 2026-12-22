package listfix.io;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FileUtils
{
  /**
   * Lower case file extensions of the files which are recognised as media files.
   */
  public static final Set<String> mediaExtensions = Stream.of(
      // Lossy audio
      "mp3", "mp2", "mp1", "aac", "m4a", "m4b", "ogg", "oga", "opus", "spx", "wma", "mpc", "weba",
      // Lossless audio
      "flac", "wav", "aiff", "aif", "au", "wv", "ape", "tta", "dsf", "dff", "cda",
      // MIDI
      "mid", "midi",
      // Video and containers
      "mpg", "mpeg", "m2v", "avi", "mp4", "m4v", "flv", "nsv", "wmv", "asf", "asx", "mka", "webm")
    .collect(Collectors.toCollection(HashSet::new));

  public static File findDeepestPathToExist(File file)
  {
    if (file == null || file.exists())
    {
      return file;
    }
    return findDeepestPathToExist(file.getParentFile());
  }

  public static boolean isMediaFile(File file)
  {
    return isMediaFile(file.getName());
  }

  public static boolean isMediaFile(Path file)
  {
    return isMediaFile(file.getFileName().toString());
  }

  public static boolean isMediaFile(String filename)
  {
    String extension = getFileExtension(filename);
    if (extension != null)
    {
      return mediaExtensions.contains(extension.toLowerCase(Locale.ROOT));
    }
    return false;
  }

  public static Optional<String> getExtension(String name)
  {
    int ix = name.lastIndexOf('.');
    if (ix >= 0 && ix < name.length() - 1)
    {
      return Optional.of(name.substring(ix + 1));
    }
    return Optional.empty();
  }

  public static boolean isURL(String trackText)
  {
    try
    {
      if (trackText.startsWith("file:"))
      {
        return false;
      }
      else
      {
        new URL(trackText).toURI();
        return true;
      }
    }
    catch (MalformedURLException | URISyntaxException e)
    {
      return false;
    }
  }

  public static String getRelativePath(File trackPath, File playlistPath)
  {
    return getRelativePath(trackPath.toPath(), playlistPath.toPath()).toString();
  }

  public static Path getRelativePath(Path trackPath, Path playlistPath)
  {
    Path offset = Files.isDirectory(playlistPath) ? playlistPath : playlistPath.getParent();
    String uncPath = UNCFile.from(offset.normalize().toFile()).getUNCPath();
    try
    {
      return Path.of(uncPath).relativize(trackPath);
    }
    catch (IllegalArgumentException exception)
    {
      return trackPath;
    }
  }

  /**
   * Makes a relative path absolute, without "..". An absolute path is returned as it is.
   */
  public static Path toAbsolutePath(Path path)
  {
    if (path.isAbsolute())
    {
      return path;
    }
    final Path absolutePath = path.toAbsolutePath();
    final Path normalizedPath = absolutePath.normalize();
    try
    {
      if (normalizedPath.getParent() != null && !Files.isSameFile(absolutePath.getParent(), normalizedPath.getParent()))
      {
        // A symbolic link followed by "..", which is the parent of the directory the link refers to
        return absolutePath.getParent().toRealPath().resolve(absolutePath.getFileName());
      }
    }
    catch (IOException e)
    {
      // The folder does not exist
    }
    return normalizedPath;
  }

  /**
   * Tells if a path is the given directory, or is located somewhere below it.
   * Compares whole path segments, so "C:\\Music2" is not located in "C:\\Music".
   * Works on strings, as the paths may originate from another file system than the one in use.
   *
   * @param path       Path of a file or directory
   * @param directory  Directory which may contain the path
   * @param ignoreCase True to compare case-insensitive
   * @return True if the path is equal to, or located in the directory
   */
  public static boolean isInDirectory(String path, String directory, boolean ignoreCase)
  {
    // In a path like "/home/user", a backslash is part of a name
    final boolean isUnixPath = directory.startsWith("/") && !directory.startsWith("//");
    // The separator ending a root, like "C:\" or "/", is not part of the directory name
    int length = directory.length();
    while (length > 0 && isSeparator(directory.charAt(length - 1), isUnixPath))
    {
      length--;
    }
    if (!path.regionMatches(ignoreCase, 0, directory, 0, length))
    {
      return false;
    }
    return path.length() == length || isSeparator(path.charAt(length), isUnixPath);
  }

  /**
   * Tells if a path is equal to, or located in one of the given directories.
   *
   * @see #isInDirectory(String, String, boolean)
   */
  public static boolean isInAnyDirectory(String path, Collection<String> directories, boolean ignoreCase)
  {
    return directories.stream().anyMatch(directory -> isInDirectory(path, directory, ignoreCase));
  }

  private static boolean isSeparator(char character, boolean isUnixPath)
  {
    return character == '/' || !isUnixPath && character == '\\';
  }

  public static String replaceInvalidWindowsFileSystemCharsWithChar(String input, char replacement)
  {
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < input.length(); i++)
    {
      char x = input.charAt(i);
      if (Constants.INVALID_WINDOWS_FILENAME_CHARACTERS.indexOf(x) > -1)
      {
        result.append(replacement);
      }
      else
      {
        result.append(x);
      }
    }
    return result.toString();
  }

  /**
   * Raw Windows file attribute of a junction, a symbolic link, or another link.
   */
  private static final int FILE_ATTRIBUTE_REPARSE_POINT = 0x400;

  /**
   * Deletes a file, or a folder with everything in it, permanently.
   * A link to a folder, including a Windows junction, is deleted itself, not what it points to.
   */
  public static void deleteRecursively(Path path) throws IOException
  {
    for (Path item : listForDelete(path, FileUtils::isWindowsLink))
    {
      Files.delete(item);
    }
  }

  /**
   * @return Everything in a folder, and the folder itself, with the contents of each folder before that folder.
   *         Does not go into links to folders, these are listed as one item.
   */
  static List<Path> listForDelete(Path root, Predicate<Path> isLink) throws IOException
  {
    final List<Path> items = new ArrayList<>();
    walkWithoutLinks(root, isLink, items::add, items::add);
    return items;
  }

  /**
   * @return All files in a folder, and in the folders in it.
   *         A link to a folder, including a Windows junction, counts as a file, as only the link is deleted.
   */
  static List<Path> findFiles(Path root, Predicate<Path> isLink) throws IOException
  {
    final List<Path> files = new ArrayList<>();
    walkWithoutLinks(root, isLink, files::add, folder -> { });
    return files;
  }

  public static List<Path> findFiles(Path root) throws IOException
  {
    return findFiles(root, FileUtils::isWindowsLink);
  }

  private static void walkWithoutLinks(Path root, Predicate<Path> isLink, Consumer<Path> onFileOrLink, Consumer<Path> onFolder) throws IOException
  {
    // Files.walk() follows a Windows junction on Java before 26, see JDK-8364277
    Files.walkFileTree(root, new SimpleFileVisitor<>()
    {
      @Override
      public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
      {
        if (isLink.test(dir))
        {
          onFileOrLink.accept(dir);
          return FileVisitResult.SKIP_SUBTREE;
        }
        return FileVisitResult.CONTINUE;
      }

      @Override
      public FileVisitResult visitFileFailed(Path file, IOException exc) throws IOException
      {
        // A link to a folder which does not exist, or cannot be read, fails before preVisitDirectory()
        if (isLink.test(file))
        {
          onFileOrLink.accept(file);
          return FileVisitResult.CONTINUE;
        }
        throw exc;
      }

      @Override
      public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
      {
        onFileOrLink.accept(file);
        return FileVisitResult.CONTINUE;
      }

      @Override
      public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException
      {
        if (exc != null)
        {
          throw exc;
        }
        onFolder.accept(dir);
        return FileVisitResult.CONTINUE;
      }
    });
  }

  /**
   * @return True for a Windows junction or symbolic link, which points to another location.
   *         Always false on other systems.
   */
  static boolean isWindowsLink(Path path)
  {
    if (!isReparsePoint(path))
    {
      return false;
    }
    // Cloud files, like those of OneDrive, are reparse points too, but their real path is their own path
    try
    {
      final Path parent = path.toAbsolutePath().getParent();
      return parent == null || !path.toRealPath().equals(parent.toRealPath().resolve(path.getFileName()));
    }
    catch (IOException e)
    {
      // A link to something which does not exist
      return true;
    }
  }

  private static boolean isReparsePoint(Path path)
  {
    try
    {
      final Object attributes = Files.getAttribute(path, "dos:attributes", LinkOption.NOFOLLOW_LINKS);
      return attributes instanceof Integer && ((Integer) attributes & FILE_ATTRIBUTE_REPARSE_POINT) != 0;
    }
    catch (UnsupportedOperationException | IllegalArgumentException | IOException e)
    {
      return false;
    }
  }



  /**
   * Extract the extension from the provided filename
   *
   * @param filename Filename
   * @return extension without leading dot, e.g.: "mp3"
   */
  public static String getFileExtension(String filename)
  {
    int index = filename.lastIndexOf(".");
    return index == -1 ? null : filename.substring(filename.lastIndexOf(".") + 1);
  }

}

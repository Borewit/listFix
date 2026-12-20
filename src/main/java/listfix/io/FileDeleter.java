package listfix.io;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Deletes files and folders, by moving them to the recycle bin if the system supports that.
 */
public final class FileDeleter
{
  private final Predicate<File> recycleBin;

  public FileDeleter()
  {
    this(isRecycleBinSupported() ? file -> Desktop.getDesktop().moveToTrash(file) : null);
  }

  /**
   * @param recycleBin Moves a file or folder to the recycle bin, returns false if that failed.
   *                   Null if the system does not support that.
   */
  FileDeleter(Predicate<File> recycleBin)
  {
    this.recycleBin = recycleBin;
  }

  private static boolean isRecycleBinSupported()
  {
    return Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH);
  }

  public boolean usesRecycleBin()
  {
    return this.recycleBin != null;
  }

  /**
   * Deletes a file, or a folder with everything in it.
   * If moving to the recycle bin fails, it is not deleted permanently instead.
   *
   * @throws IOException if it has not been deleted, or only partly
   */
  public void delete(Path path) throws IOException
  {
    if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS))
    {
      throw new NoSuchFileException(path.toString());
    }
    if (this.recycleBin == null)
    {
      FileUtils.deleteRecursively(path);
    }
    else
    {
      this.moveToRecycleBin(path);
    }
  }

  private void moveToRecycleBin(Path path) throws IOException
  {
    final boolean moved;
    try
    {
      moved = this.recycleBin.test(path.toFile());
    }
    catch (IllegalArgumentException e)
    {
      // A link to a file which does not exist
      throw new IOException("Not accepted by the recycle bin", e);
    }
    if (!moved)
    {
      throw new IOException("Could not be moved to the recycle bin");
    }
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
}

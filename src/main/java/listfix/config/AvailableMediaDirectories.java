package listfix.config;

import listfix.io.FileUtils;
import listfix.io.UNCFile;

import java.io.File;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The media directories which exist at the moment. The one of a drive which is not connected is not available.
 */
public final class AvailableMediaDirectories
{
  private final Set<String> directories = new HashSet<>();
  private final boolean allAvailable;

  public AvailableMediaDirectories(Collection<String> mediaDirectories)
  {
    this(mediaDirectories, directory -> new UNCFile(directory).getUNCPath());
  }

  /**
   * @param toUncPath Converts a path to a UNC path, returns null if that is not possible
   */
  AvailableMediaDirectories(Collection<String> mediaDirectories, UnaryOperator<String> toUncPath)
  {
    boolean allAvailable = true;
    for (String directory : mediaDirectories)
    {
      if (new File(directory).exists())
      {
        this.directories.add(directory);
        // The cached paths of a mapped drive may be UNC paths
        final String uncPath = toUncPath.apply(directory);
        if (uncPath != null)
        {
          this.directories.add(uncPath);
        }
      }
      else
      {
        allAvailable = false;
      }
    }
    this.allAvailable = allAvailable;
  }

  /**
   * Tells if the media directory of a file or directory in the media library is available.
   */
  public boolean contains(String path)
  {
    return this.allAvailable || FileUtils.isInAnyDirectory(path, this.directories, false);
  }
}

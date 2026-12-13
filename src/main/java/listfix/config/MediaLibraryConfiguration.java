package listfix.config;

import listfix.controller.tasks.WriteMediaLibraryIniTask;
import listfix.exceptions.MediaDirNotFoundException;
import listfix.io.FileUtils;
import listfix.io.UNCFile;
import listfix.json.JsonMediaLibrary;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;

public class MediaLibraryConfiguration extends JsonConfigFile<JsonMediaLibrary>
{
  public MediaLibraryConfiguration()
  {
    super("mediaLibrary.json");
  }

  @Override
  public void read() throws IOException
  {
    this.jsonPojo = readJson(this.jsonFile, JsonMediaLibrary.class);
  }

  @Override
  public void initPojo()
  {
    this.jsonPojo = new JsonMediaLibrary();
  }

  public static MediaLibraryConfiguration load() throws IOException
  {
    MediaLibraryConfiguration config = new MediaLibraryConfiguration();
    config.init();
    return config;
  }


  public void removeMediaDir(String dir) throws MediaDirNotFoundException
  {
    final Set<String> mediaDir = this.jsonPojo.getMediaDirectories();
    final boolean found = mediaDir.remove(dir);

    if (found)
    {
      if (mediaDir.isEmpty())
      {
        this.jsonPojo.getNestedDirectories().clear();
        this.jsonPojo.getNestedMediaFiles().clear();
      }
      else
      {
        this.removeCachedPaths(dir);
        // The cached paths of a mapped drive may be UNC paths
        final String uncPath = new UNCFile(dir).getUNCPath();
        if (uncPath != null)
        {
          this.removeCachedPaths(uncPath);
        }
      }
      this.writeOnBackground();
    }
    else
    {
      throw new MediaDirNotFoundException(dir + " was not in the media directory list.");
    }
  }

  /**
   * Removes the folders and files located in a directory, a sibling like "Music2" is not located in "Music".
   */
  private void removeCachedPaths(String directory)
  {
    this.jsonPojo.getNestedDirectories().removeIf(path -> FileUtils.isInDirectory(path, directory, false));
    this.jsonPojo.getNestedMediaFiles().removeIf(path -> FileUtils.isInDirectory(path, directory, false));
  }

  static void normalizeFileSetToUNC(Set<String> paths)
  {
    Collection<String> iterator = new ArrayList<>(paths);
    for (String path : iterator)
    {
      UNCFile file = new UNCFile(path);
      if (file.onNetworkDrive())
      {
        String uncPath = file.getUNCPath();
        if (uncPath != null && !uncPath.equals(path))
        {
          // Replace path with normalized UNC path
          paths.remove(path);
          paths.add(uncPath);
        }
      }
    }
  }

  public void switchMediaLibraryToUNCPaths()
  {
    normalizeFileSetToUNC(this.getConfig().getNestedMediaFiles());
    normalizeFileSetToUNC(this.getConfig().getNestedDirectories());
    normalizeFileSetToUNC(this.getConfig().getNestedMediaFiles());
  }

  /**
   * Spawns a background task to write the media library to disk.
   */
  public void writeOnBackground()
  {
    this.logger.info("Writing media-library-configuration in background");
    WriteMediaLibraryIniTask thisTask = new WriteMediaLibraryIniTask(this);
    thisTask.start();
  }

}

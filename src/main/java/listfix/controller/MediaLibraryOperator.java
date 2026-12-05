package listfix.controller;

import listfix.config.MediaLibraryConfiguration;
import listfix.io.DirectoryScanner;
import listfix.view.support.ProgressWorker;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.Collection;
import java.util.Set;

public class MediaLibraryOperator
{
  private static final Logger _logger = LogManager.getLogger(MediaLibraryOperator.class);
  private final MediaLibraryConfiguration mediaLibraryConfiguration;
  private final ProgressWorker _observer;
  private final boolean alwaysUseUNCPaths;

  public MediaLibraryOperator(ProgressWorker observer)
  {
    this(ListFixController.getInstance().getMediaLibraryConfiguration(), ListFixController.getInstance().getAppOptions().getAlwaysUseUNCPaths(), observer);
  }

  MediaLibraryOperator(MediaLibraryConfiguration mediaLibraryConfiguration, boolean alwaysUseUNCPaths, ProgressWorker observer)
  {
    this._observer = observer;
    this.mediaLibraryConfiguration = mediaLibraryConfiguration;
    this.alwaysUseUNCPaths = alwaysUseUNCPaths;
  }

  public void addDirectory(String dir)
  {
    this.mediaLibraryConfiguration.getConfig().getMediaDirectories().add(dir);
    this.refresh();
  }

  private static void replaceSetValues(Set<String> set, Collection<String> newValues)
  {
    set.clear();
    set.addAll(newValues);
  }


  /**
   * Rescans the media directories, and replaces the cached nested directories and media files with the result.
   * The result is converted to UNC paths if the application is configured to use UNC paths for mapped drives.
   */
  public void refresh()
  {
    DirectoryScanner ds = new DirectoryScanner();
    ds.createMediaLibraryDirectoryAndFileList(this.mediaLibraryConfiguration.getConfig().getMediaDirectories(), _observer);
    if (!_observer.getCancelled())
    {
      _observer.setMessage("Finishing...");
      replaceSetValues(this.mediaLibraryConfiguration.getConfig().getNestedDirectories(), ds.getDirectoryList());
      replaceSetValues(this.mediaLibraryConfiguration.getConfig().getNestedMediaFiles(), ds.getFileList());
      if (this.alwaysUseUNCPaths)
      {
        // The scan follows the media directories as configured, which may be on a mapped drive
        this.mediaLibraryConfiguration.switchMediaLibraryToUNCPaths();
      }
      ds.reset();
      try
      {
        this.mediaLibraryConfiguration.write();
      }
      catch (IOException e)
      {
        _logger.error("Error", e);
      }
    }
  }
}

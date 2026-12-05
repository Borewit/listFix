package listfix.io.filters;

import listfix.io.FileUtils;

import java.io.File;

/**
 * A FileFilter that accepts media files, and directories.
 */
public class AudioFileFilter extends FileExtensionFilterBase
{

  public AudioFileFilter()
  {
    super("Audio Files and Playlists", FileUtils.mediaExtensions);
  }

  @Override
  public boolean accept(File file)
  {
    // Directories must be accepted, otherwise the file chooser does not show any folder to navigate to
    return file.isDirectory() || super.accept(file);
  }
}

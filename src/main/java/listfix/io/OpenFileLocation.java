package listfix.io;

import listfix.io.win32.ExplorerSelect;
import listfix.util.ExStack;
import listfix.util.OperatingSystem;
import listfix.view.controls.JTransparentTextArea;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class OpenFileLocation
{
  private static final Logger _logger = LogManager.getLogger(OpenFileLocation.class);

  private final Component parent;

  public OpenFileLocation(Component parent)
  {
    this.parent = parent;
  }

  public void openFileLocation(Path path)
  {
    if (OperatingSystem.isWindows())
    {
      // Explorer may take a moment to start, do not let the user interface wait for it
      Thread thread = new Thread(() -> openInExplorer(path), "Open file location");
      thread.setDaemon(true);
      thread.start();
      return;
    }
    if (Desktop.isDesktopSupported())
    {
      Desktop desktop = Desktop.getDesktop();
      if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR))
      {
        desktop.browseFileDirectory(path.toFile());
        return;
      }
      else if (desktop.isSupported(Desktop.Action.OPEN))
      {
        Path folder = Files.isRegularFile(path) ? path.getParent() : path;
        try
        {
          desktop.open(folder.toFile());
          return;
        }
        catch (IOException e)
        {
          showError(String.format("Failed to open file \"%s\"", path), e);
          return;
        }
      }
    }
    JOptionPane.showMessageDialog(parent, "Could not find supported desktop action to open file",
      "Failed to open file location", JOptionPane.ERROR_MESSAGE);
  }

  /**
   * Opens the folder in Windows Explorer and selects the file.
   * Uses the Windows Shell API, as "explorer.exe /select" does not select the file the first time Explorer shows a folder.
   */
  private void openInExplorer(Path path)
  {
    try
    {
      int hr = ExplorerSelect.select(path);
      if (hr == 0)
      {
        return;
      }
      _logger.warn(String.format("Windows Shell could not select \"%s\", HRESULT 0x%08X", path, hr));
    }
    catch (LinkageError | RuntimeException e)
    {
      _logger.warn("Windows Shell API is not available", e);
    }
    try
    {
      new ProcessBuilder(explorerCommand(path)).start();
    }
    catch (IOException e)
    {
      SwingUtilities.invokeLater(() -> showError(String.format("Failed to open Explorer for \"%s\"", path), e));
    }
  }

  /**
   * Command to open the folder in Explorer and select the file.
   * The path is a separate argument, so Java quotes it, and spaces in the path are kept as they are.
   */
  static List<String> explorerCommand(Path path)
  {
    return List.of("explorer.exe", "/select,", path.toString());
  }

  private void showError(String message, Exception e)
  {
    _logger.error(message, e);
    JOptionPane.showMessageDialog(parent, new JTransparentTextArea(ExStack.textFormatErrorForUser(message, e.getCause())),
      "Failed to open file location", JOptionPane.ERROR_MESSAGE);
  }
}

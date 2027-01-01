package listfix.view.dialogs;

import listfix.model.BatchMatchItem;
import listfix.model.playlists.Playlist;
import listfix.model.playlists.PlaylistClosestMatchTests;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@DisplayName("\"Select Closest Matches\" dialog")
public class BatchClosestMatchResultsDialogTests
{
  @TempDir
  Path tempDir;

  @Test
  @DisplayName("opens wide enough to show every column, also with a vertical scrollbar")
  public void showsEveryColumn() throws Exception
  {
    assumeFalse(GraphicsEnvironment.isHeadless(), "Needs a screen");

    Path playlistPath = tempDir.resolve("test.m3u8");
    Files.write(playlistPath, List.of("Some Artist - A Rather Long Song Title (Live at Somewhere) 1999.mp3"));
    Playlist playlist = Playlist.load(playlistPath, null, PlaylistClosestMatchTests.playlistOptions);
    Path library = tempDir.resolve("library");
    List<BatchMatchItem> items = playlist.findClosestMatches(List.of(
      library.resolve("Some Artist - A Rather Long Song Title (Live at Somewhere, Remastered) 1999.flac").toString()), null);

    BatchClosestMatchResultsDialog[] dialog = new BatchClosestMatchResultsDialog[1];
    SwingUtilities.invokeAndWait(() -> {
      dialog[0] = new BatchClosestMatchResultsDialog(null, items);
      dialog[0].validate();
    });
    try
    {
      // Runs after the resize events of the dialog
      SwingUtilities.invokeAndWait(() -> {
        JScrollPane scrollPane = findScrollPane(dialog[0].getContentPane());
        JTable table = (JTable) scrollPane.getViewport().getView();
        int viewWidth = scrollPane.getViewport().getWidth();
        int scrollBarWidth = scrollPane.getVerticalScrollBar().getPreferredSize().width;
        int matchWidth = table.getColumnModel().getColumn(table.getColumnCount() - 1).getPreferredWidth();

        assertEquals(viewWidth, table.getPreferredSize().width, "Columns fill the dialog exactly, no empty room and no scrolling sideways");
        int matchColumn = table.getColumnCount() - 1;
        Component name = table.getCellRenderer(0, matchColumn).getTableCellRendererComponent(table, table.getValueAt(0, matchColumn), false, false, 0, matchColumn);
        int nameWidth = name.getPreferredSize().width;
        assertTrue(matchWidth >= nameWidth + scrollBarWidth,
          "Room for the matched name (" + nameWidth + " pixels) and a vertical scrollbar (" + scrollBarWidth + "), got " + matchWidth);
      });
    }
    finally
    {
      SwingUtilities.invokeAndWait(() -> dialog[0].dispose());
    }
  }

  private static JScrollPane findScrollPane(Container container)
  {
    for (Component component : container.getComponents())
    {
      if (component instanceof JScrollPane scrollPane)
      {
        return scrollPane;
      }
      if (component instanceof Container child)
      {
        JScrollPane scrollPane = findScrollPane(child);
        if (scrollPane != null)
        {
          return scrollPane;
        }
      }
    }
    return null;
  }
}

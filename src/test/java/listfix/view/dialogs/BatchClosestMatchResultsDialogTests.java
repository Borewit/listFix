package listfix.view.dialogs;

import listfix.model.BatchMatchItem;
import listfix.model.playlists.Playlist;
import listfix.model.playlists.PlaylistClosestMatchTests;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import javax.swing.table.TableColumnModel;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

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

    SwingUtilities.invokeAndWait(() -> {
      BatchClosestMatchResultsDialog dialog = new BatchClosestMatchResultsDialog(null, items);
      try
      {
        dialog.validate();
        JScrollPane scrollPane = findScrollPane(dialog.getContentPane());
        JTable table = (JTable) scrollPane.getViewport().getView();
        TableColumnModel columns = table.getColumnModel();
        int columnsWidth = IntStream.range(0, columns.getColumnCount() - 1) // Without the filler column
          .map(ix -> columns.getColumn(ix).getPreferredWidth())
          .sum();
        int scrollBarWidth = scrollPane.getVerticalScrollBar().getPreferredSize().width;
        int viewWidth = scrollPane.getViewport().getWidth();
        assertTrue(viewWidth - scrollBarWidth >= columnsWidth,
          "Room for the columns: " + (viewWidth - scrollBarWidth) + " pixels, needed: " + columnsWidth);
      }
      finally
      {
        dialog.dispose();
      }
    });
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

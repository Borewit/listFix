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
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@DisplayName("\"Select Closest Matches\" dialog")
public class BatchClosestMatchResultsDialogTests
{
  @TempDir
  Path tempDir;

  @Test
  @DisplayName("opens wide enough to show every column, also with a vertical scrollbar, with the same width for both names")
  public void showsEveryColumn() throws Exception
  {
    assumeFalse(GraphicsEnvironment.isHeadless(), "Needs a screen");
    BatchClosestMatchResultsDialog dialog = openDialog();
    try
    {
      SwingUtilities.invokeAndWait(() -> {
        JScrollPane scrollPane = findScrollPane(dialog.getContentPane());
        JTable table = (JTable) scrollPane.getViewport().getView();
        int viewWidth = scrollPane.getViewport().getWidth();
        int scrollBarWidth = scrollPane.getVerticalScrollBar().getPreferredSize().width;
        int columnsWidth = IntStream.range(0, table.getColumnCount()).map(ix -> table.getColumnModel().getColumn(ix).getPreferredWidth()).sum();

        assertEquals(viewWidth, table.getWidth(), "Columns fill the dialog exactly");
        assertTrue(viewWidth - scrollBarWidth >= columnsWidth, "Room for the columns and a vertical scrollbar: " + (viewWidth - scrollBarWidth) + " pixels, needed: " + columnsWidth);
        assertNamesEquallyWide(table);
      });
    }
    finally
    {
      SwingUtilities.invokeAndWait(dialog::dispose);
    }
  }

  @Test
  @DisplayName("shares the room between both names when resizing the dialog")
  public void sharesRoomBetweenNames() throws Exception
  {
    assumeFalse(GraphicsEnvironment.isHeadless(), "Needs a screen");
    BatchClosestMatchResultsDialog dialog = openDialog();
    try
    {
      for (int change : new int[]{200, -100})
      {
        SwingUtilities.invokeAndWait(() -> {
          dialog.setSize(dialog.getWidth() + change, dialog.getHeight());
          dialog.validate();
          JScrollPane scrollPane = findScrollPane(dialog.getContentPane());
          JTable table = (JTable) scrollPane.getViewport().getView();

          assertEquals(scrollPane.getViewport().getWidth(), table.getWidth(), "Columns fill the dialog, after a change of " + change + " pixels");
          assertNamesEquallyWide(table);
        });
      }
    }
    finally
    {
      SwingUtilities.invokeAndWait(dialog::dispose);
    }
  }

  private BatchClosestMatchResultsDialog openDialog() throws Exception
  {
    Path playlistPath = tempDir.resolve("test.m3u8");
    // Short names, so the dialog fits on the small screen of a build server, and is not limited to its width
    Files.write(playlistPath, List.of("Artist - Song Title (Live).mp3"));
    Playlist playlist = Playlist.load(playlistPath, null, PlaylistClosestMatchTests.playlistOptions);
    Path library = tempDir.resolve("library");
    List<BatchMatchItem> items = playlist.findClosestMatches(List.of(
      library.resolve("Artist - Song Title (Live, Remastered).flac").toString()), null);

    BatchClosestMatchResultsDialog[] dialog = new BatchClosestMatchResultsDialog[1];
    SwingUtilities.invokeAndWait(() -> {
      dialog[0] = new BatchClosestMatchResultsDialog(null, items);
      dialog[0].validate();
    });
    return dialog[0];
  }

  private static void assertNamesEquallyWide(JTable table)
  {
    int originalName = table.getColumnModel().getColumn(1).getWidth();
    int matchedName = table.getColumnModel().getColumn(table.getColumnCount() - 1).getWidth();
    assertTrue(Math.abs(originalName - matchedName) <= 1, "Original name " + originalName + " pixels, matched name " + matchedName);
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

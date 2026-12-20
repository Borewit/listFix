package listfix.view.controls;

import listfix.json.JsonAppOptions;
import listfix.model.playlists.Playlist;
import listfix.model.playlists.PlaylistEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@DisplayName("\"Open track location\" in the Playlists Editor")
public class OpenTrackLocationTests
{
  private static final int COLUMN_FILE_NAME = 2;

  @TempDir
  Path tempDir;

  private final List<String> opened = new ArrayList<>();
  private PlaylistEditCtrl editor;
  private JTable table;

  @BeforeEach
  public void openPlaylist() throws Exception
  {
    assumeFalse(GraphicsEnvironment.isHeadless(), "The editor supports dragging, which requires a display");

    Path playlistPath = tempDir.resolve("test.m3u8");
    Files.write(playlistPath, List.of("Charlie.mp3", "Alpha.mp3", "Bravo.mp3"));
    Playlist playlist = Playlist.load(playlistPath, null, new JsonAppOptions());

    SwingUtilities.invokeAndWait(() -> {
      this.editor = new PlaylistEditCtrl(null)
      {
        @Override
        void openLocation(PlaylistEntry entry)
        {
          opened.add(entry.getTrackFileName());
        }
      };
      this.editor.setPlaylist(playlist);
      this.table = findTable(this.editor);
    });
  }

  private static JTable findTable(Container container)
  {
    for (Component component : container.getComponents())
    {
      if (component instanceof JTable)
      {
        return (JTable) component;
      }
      if (component instanceof Container)
      {
        JTable table = findTable((Container) component);
        if (table != null)
        {
          return table;
        }
      }
    }
    return null;
  }

  private void openLocationOfRows(int first, int last) throws Exception
  {
    SwingUtilities.invokeAndWait(() -> {
      this.table.setRowSelectionInterval(first, last);
      try
      {
        this.editor.openPlayListEntryLocation();
      }
      catch (IOException e)
      {
        throw new AssertionError(e);
      }
    });
  }

  @Test
  @DisplayName("opens the selected track, in the order of the playlist")
  public void opensSelectedTrack() throws Exception
  {
    openLocationOfRows(0, 0);

    assertEquals(List.of("Charlie.mp3"), opened);
  }

  @Test
  @DisplayName("opens the selected track, when sorted on the file name")
  public void opensSelectedTrackWhenSorted() throws Exception
  {
    SwingUtilities.invokeAndWait(() -> this.table.getRowSorter().toggleSortOrder(COLUMN_FILE_NAME));

    openLocationOfRows(0, 0);

    assertEquals("Alpha.mp3", table.getValueAt(0, COLUMN_FILE_NAME));
    assertEquals(List.of("Alpha.mp3"), opened);
  }

  @Test
  @DisplayName("opens all selected tracks, when sorted on the file name")
  public void opensSelectedTracksWhenSorted() throws Exception
  {
    SwingUtilities.invokeAndWait(() -> this.table.getRowSorter().toggleSortOrder(COLUMN_FILE_NAME));

    openLocationOfRows(1, 2);

    assertEquals(List.of("Bravo.mp3", "Charlie.mp3"), opened);
  }
}

package listfix.view.controls;

import listfix.model.BatchMatchItem;
import listfix.model.playlists.Playlist;
import listfix.model.playlists.PlaylistClosestMatchTests;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import javax.swing.table.TableCellEditor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("Table of the \"Select Closest Matches\" dialog")
public class ClosestMatchesTableTests
{
  private static final int COLUMN_NUMBER = 0;
  private static final int COLUMN_ORIGINAL_NAME = 1;
  private static final int COLUMN_MATCH = 3;

  @TempDir
  Path tempDir;

  private Playlist playlist;
  private List<String> libraryFiles;

  /**
   * Playlist with two tracks which exist, and three missing ones: number 2, 4 and 5.
   */
  @BeforeEach
  public void loadPlaylist() throws IOException
  {
    Files.createFile(tempDir.resolve("First.mp3"));
    Files.createFile(tempDir.resolve("Third.mp3"));
    Path playlistPath = tempDir.resolve("test.m3u8");
    Files.write(playlistPath, List.of("First.mp3", "Song Charlie.mp3", "Third.mp3", "Song Alpha.mp3", "Song Bravo.mp3"));
    this.playlist = Playlist.load(playlistPath, null, PlaylistClosestMatchTests.playlistOptions);

    Path library = tempDir.resolve("library");
    this.libraryFiles = List.of(library.resolve("Song one.flac").toString(), library.resolve("Song two.flac").toString());
  }

  private static JTable getTable(List<BatchMatchItem> items)
  {
    JScrollPane scrollPane = (JScrollPane) new ClosestMatchesSearchScrollableResultsPanel(items).getComponent(0);
    return (JTable) scrollPane.getViewport().getView();
  }

  private static List<Object> getColumn(JTable table, int column)
  {
    return IntStream.range(0, table.getRowCount()).mapToObj(row -> table.getValueAt(row, column)).toList();
  }

  @Test
  @DisplayName("shows the number each track has in the playlist")
  public void showsPlaylistNumbers()
  {
    JTable table = getTable(playlist.findClosestMatches(libraryFiles, null));

    assertEquals(List.of(2, 4, 5), getColumn(table, COLUMN_NUMBER));
    assertEquals(List.of("Song Charlie.mp3", "Song Alpha.mp3", "Song Bravo.mp3"), getColumn(table, COLUMN_ORIGINAL_NAME));
  }

  @Test
  @DisplayName("shows the playlist numbers of selected tracks, in the order of the playlist")
  public void showsPlaylistNumbersOfSelection()
  {
    // Selected in an editor which is sorted on the file name
    JTable table = getTable(playlist.findClosestMatchesForSelectedEntries(List.of(4, 1), libraryFiles, null));

    assertEquals(List.of(2, 5), getColumn(table, COLUMN_NUMBER));
    assertEquals(List.of("Song Charlie.mp3", "Song Bravo.mp3"), getColumn(table, COLUMN_ORIGINAL_NAME));
  }

  @Test
  @DisplayName("changes the match of the clicked track, after sorting on another column")
  public void changesMatchOfClickedTrack()
  {
    List<BatchMatchItem> items = playlist.findClosestMatches(libraryFiles, null);
    JTable table = getTable(items);
    table.getRowSorter().toggleSortOrder(COLUMN_ORIGINAL_NAME);
    assertEquals("Song Alpha.mp3", table.getValueAt(0, COLUMN_ORIGINAL_NAME), "First row after sorting");

    TableCellEditor editor = table.getCellEditor(0, COLUMN_MATCH);
    JComboBox<?> matches = (JComboBox<?>) table.prepareEditor(editor, 0, COLUMN_MATCH);
    matches.setSelectedIndex(2); // The second match, after "< skip >"

    for (BatchMatchItem item : items)
    {
      String trackName = item.getEntry().getTrackFileName();
      assertEquals(trackName.equals("Song Alpha.mp3") ? 1 : 0, item.getSelectedIx(), "Selected match of " + trackName);
    }
  }

  @Test
  @DisplayName("skips the clicked track when choosing the first entry")
  public void skipsClickedTrack()
  {
    List<BatchMatchItem> items = playlist.findClosestMatches(libraryFiles, null);
    JTable table = getTable(items);

    TableCellEditor editor = table.getCellEditor(0, COLUMN_MATCH);
    JComboBox<?> matches = (JComboBox<?>) table.prepareEditor(editor, 0, COLUMN_MATCH);
    matches.setSelectedIndex(0);

    assertNull(items.get(table.convertRowIndexToModel(0)).getSelectedMatch());
    assertEquals("< skip >", table.getValueAt(0, COLUMN_MATCH));
  }
}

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
import javax.swing.table.TableColumn;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Table of the \"Select Closest Matches\" dialog")
public class ClosestMatchesTableTests
{
  private static final int COLUMN_NUMBER = ClosestMatchesSearchScrollableResultsPanel.COLUMN_NUMBER;
  private static final int COLUMN_ORIGINAL_NAME = ClosestMatchesSearchScrollableResultsPanel.COLUMN_ORIGINAL_NAME;
  private static final int COLUMN_PLAY = ClosestMatchesSearchScrollableResultsPanel.COLUMN_PLAY;
  private static final int COLUMN_USE = ClosestMatchesSearchScrollableResultsPanel.COLUMN_USE;
  private static final int COLUMN_MATCH = ClosestMatchesSearchScrollableResultsPanel.COLUMN_MATCH;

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
    matches.setSelectedIndex(1);

    for (BatchMatchItem item : items)
    {
      String trackName = item.getEntry().getTrackFileName();
      assertEquals(trackName.equals("Song Alpha.mp3") ? 1 : 0, item.getSelectedIx(), "Selected match of " + trackName);
    }
  }

  @Test
  @DisplayName("uses every match at the start")
  public void usesEveryMatchAtTheStart()
  {
    JTable table = getTable(playlist.findClosestMatches(libraryFiles, null));

    assertEquals(List.of(true, true, true), getColumn(table, COLUMN_USE));
    assertEquals(Boolean.class, table.getColumnClass(COLUMN_USE), "Shown as a checkbox");
  }

  @Test
  @DisplayName("excludes the match of a track when its checkbox is cleared, and keeps the chosen match")
  public void excludesClearedTrack()
  {
    List<BatchMatchItem> items = playlist.findClosestMatches(libraryFiles, null);
    JTable table = getTable(items);
    table.getRowSorter().toggleSortOrder(COLUMN_ORIGINAL_NAME);
    assertEquals("Song Alpha.mp3", table.getValueAt(0, COLUMN_ORIGINAL_NAME), "First row after sorting");

    table.setValueAt(false, 0, COLUMN_USE);

    for (BatchMatchItem item : items)
    {
      String trackName = item.getEntry().getTrackFileName();
      assertEquals(!trackName.equals("Song Alpha.mp3"), item.isAccepted(), "Use the match of " + trackName);
      assertEquals(0, item.getSelectedIx(), "Chosen match of " + trackName);
    }
  }

  @Test
  @DisplayName("selects the right-clicked track for its menu, also when no track was selected")
  public void selectsRightClickedTrack()
  {
    List<BatchMatchItem> items = playlist.findClosestMatches(libraryFiles, null);
    ClosestMatchesSearchScrollableResultsPanel panel = new ClosestMatchesSearchScrollableResultsPanel(items);
    JTable table = (JTable) ((JScrollPane) panel.getComponent(0)).getViewport().getView();
    table.getRowSorter().toggleSortOrder(COLUMN_ORIGINAL_NAME);
    assertEquals(-1, table.getSelectedRow(), "No track selected");

    Rectangle cell = table.getCellRect(0, COLUMN_MATCH, true);
    BatchMatchItem clicked = panel.selectForContextMenu(new Point(cell.x + 1, cell.y + 1));

    assertEquals("Song Alpha.mp3", clicked.getEntry().getTrackFileName());
    assertEquals(0, table.getSelectedRow());
  }

  @Test
  @DisplayName("shows no menu for a right-click below the tracks")
  public void ignoresRightClickBelowTracks()
  {
    ClosestMatchesSearchScrollableResultsPanel panel = new ClosestMatchesSearchScrollableResultsPanel(playlist.findClosestMatches(libraryFiles, null));

    assertNull(panel.selectForContextMenu(new Point(1, 10_000)));
  }

  @Test
  @DisplayName("highlights the whole row of a selected track")
  public void highlightsWholeRow()
  {
    JTable table = getTable(playlist.findClosestMatches(libraryFiles, null));

    table.changeSelection(1, COLUMN_MATCH, false, false);

    assertTrue(table.isCellSelected(1, COLUMN_ORIGINAL_NAME), "Original name");
    assertTrue(table.isCellSelected(1, COLUMN_MATCH), "Matched name");
    assertFalse(table.isCellSelected(0, COLUMN_MATCH), "Other track");
  }

  @Test
  @DisplayName("has no empty column")
  public void hasNoEmptyColumn()
  {
    JTable table = getTable(playlist.findClosestMatches(libraryFiles, null));

    List<String> headers = IntStream.range(0, table.getColumnCount()).mapToObj(table::getColumnName).toList();
    assertEquals(List.of("#", "Original Name", "Preview", "Use", "Matched Name"), headers);
  }

  @Test
  @DisplayName("makes each column at least as wide as its heading, also when sorting on it")
  public void showsEveryHeading()
  {
    JTable table = getTable(playlist.findClosestMatches(libraryFiles, null));

    for (int column = 0; column < table.getColumnCount(); column++)
    {
      table.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(column, SortOrder.ASCENDING)));
      Component heading = table.getTableHeader().getDefaultRenderer()
        .getTableCellRendererComponent(table, table.getColumnName(column), false, false, -1, column);
      int columnWidth = table.getColumnModel().getColumn(column).getPreferredWidth();
      int headingWidth = heading.getPreferredSize().width;
      assertTrue(columnWidth >= headingWidth, table.getColumnName(column) + ": " + columnWidth + " pixels, heading with sort arrow needs " + headingWidth);
    }
  }

  @Test
  @DisplayName("keeps the \"#\", \"Preview\" and \"Use\" columns at a fixed width")
  public void fixesWidthOfButtonsAndCheckboxes()
  {
    JTable table = getTable(playlist.findClosestMatches(libraryFiles, null));

    for (int column : new int[]{COLUMN_NUMBER, COLUMN_PLAY, COLUMN_USE})
    {
      TableColumn tableColumn = table.getColumnModel().getColumn(column);
      String name = table.getColumnName(column);
      assertFalse(tableColumn.getResizable(), name + " shows no option to resize");
      assertEquals(tableColumn.getMinWidth(), tableColumn.getMaxWidth(), name + " is not resizable");
      assertEquals(tableColumn.getPreferredWidth(), tableColumn.getMaxWidth(), name + " is shown at its width");
    }
    Component button = table.getCellRenderer(0, COLUMN_PLAY).getTableCellRendererComponent(table, "", false, false, 0, COLUMN_PLAY);
    assertTrue(table.getColumnModel().getColumn(COLUMN_PLAY).getPreferredWidth() >= button.getPreferredSize().width, "Room for the PLAY button");
  }

  @Test
  @DisplayName("keeps the row highlighted after choosing another match")
  public void keepsRowHighlightedAfterChoosingMatch()
  {
    List<BatchMatchItem> items = playlist.findClosestMatches(libraryFiles, null);
    JTable table = getTable(items);
    table.changeSelection(1, COLUMN_MATCH, false, false);

    assertTrue(table.editCellAt(1, COLUMN_MATCH), "Drop-down list opened");
    ((JComboBox<?>) table.getEditorComponent()).setSelectedIndex(1);

    assertFalse(table.isEditing(), "Drop-down list closed, so the match is drawn highlighted");
    assertTrue(table.isCellSelected(1, COLUMN_MATCH), "Matched name");
    assertEquals(1, items.get(table.convertRowIndexToModel(1)).getSelectedIx(), "Chosen match");
  }
}

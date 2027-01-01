package listfix.view.controls;

import listfix.io.OpenFileLocation;
import listfix.model.BatchMatchItem;
import listfix.model.playlists.PotentialPlaylistEntryMatch;
import listfix.view.support.ZebraJTable;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import javax.swing.plaf.basic.BasicComboBoxRenderer;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.EventObject;
import java.util.List;
import java.util.function.ToIntFunction;

public class ClosestMatchesSearchScrollableResultsPanel extends JPanel
{
  private List<BatchMatchItem> _items;
  private static final Logger _logger = LogManager.getLogger(ClosestMatchesSearchScrollableResultsPanel.class);
  private JPopupMenu _playlistEntryRightClickMenu;
  private JScrollPane _uiScrollPane;
  private ZebraJTable _uiTable;
  private BatchMatchItem contextMatchItem = null;
  private static final String NO_MATCH = "< skip >";
  static final int COLUMN_NUMBER = 0;
  static final int COLUMN_ORIGINAL_NAME = 1;
  static final int COLUMN_PLAY = 2;
  static final int COLUMN_USE = 3;
  static final int COLUMN_MATCH = 4;

  public ClosestMatchesSearchScrollableResultsPanel()
  {
    this(new ArrayList<>());
  }

  /**
   * Creates new form ClosestMatchesSearchScrollableResultsPanel
   */
  public ClosestMatchesSearchScrollableResultsPanel(List<BatchMatchItem> items)
  {
    _items = items;
    initComponents();
    initialize();
  }

  private void initialize()
  {
    TableColumnModel cm = _uiTable.getColumnModel();
    cm.getColumn(COLUMN_PLAY).setCellRenderer(new ButtonRenderer());
    cm.getColumn(COLUMN_PLAY).setCellEditor(new ButtonEditor(_uiTable));
    cm.getColumn(COLUMN_MATCH).setCellEditor(new MatchEditor());

    _uiTable.autoResizeColumn(COLUMN_ORIGINAL_NAME);
    _uiTable.autoResizeColumn(COLUMN_PLAY);
    _uiTable.autoResizeColumn(COLUMN_USE);
    _uiTable.autoResizeColumn(COLUMN_MATCH, false, 350);
    TableCellRenderer renderer = _uiTable.getDefaultRenderer(Integer.class);
    Component comp = renderer.getTableCellRendererComponent(_uiTable, getWidestNumber(), false, false, 0, 0);
    int width = comp.getPreferredSize().width + 4;
    TableColumn col = cm.getColumn(COLUMN_NUMBER);
    col.setMinWidth(width);
    col.setMaxWidth(width);
    col.setPreferredWidth(width);
    // Highlight the whole row, so the original name and its match are seen together
    _uiTable.setRowSelectionAllowed(true);
    _uiTable.setColumnSelectionAllowed(false);
    _uiTable.setShowHorizontalLines(false);
    _uiTable.setShowVerticalLines(false);

    fitHeadings();
    // Columns of numbers, buttons and checkboxes have no need to be resized, and should not hide their heading
    fixWidth(cm.getColumn(COLUMN_NUMBER));
    fixWidth(cm.getColumn(COLUMN_PLAY));
    fixWidth(cm.getColumn(COLUMN_USE));
    // Start with the same width for both names, which share the room left when the dialog is resized
    TableColumn originalName = cm.getColumn(COLUMN_ORIGINAL_NAME);
    TableColumn matchedName = cm.getColumn(COLUMN_MATCH);
    int nameWidth = Math.max(originalName.getPreferredWidth(), matchedName.getPreferredWidth());
    originalName.setPreferredWidth(nameWidth);
    matchedName.setPreferredWidth(nameWidth);

    // set sort to #
    ArrayList<RowSorter.SortKey> keys = new ArrayList<>();
    keys.add(new RowSorter.SortKey(0, SortOrder.ASCENDING));
    _uiTable.getRowSorter().setSortKeys(keys);
    _uiTable.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

    this._uiTable.addMouseListener(new MouseAdapter()
    {
      @Override
      public void mousePressed(MouseEvent e)
      {
        if (SwingUtilities.isRightMouseButton(e) && selectForContextMenu(e.getPoint()) != null)
        {
          ClosestMatchesSearchScrollableResultsPanel.this._playlistEntryRightClickMenu.show(e.getComponent(), e.getX(), e.getY());
        }
      }
    });
  }

  /**
   * Selects the clicked row, as a right-click does not select it in Swing, so the menu applies to the row the user sees selected.
   *
   * @param point Point clicked in the table
   * @return Item of the clicked row, or null if no row was clicked
   */
  BatchMatchItem selectForContextMenu(Point point)
  {
    int row = _uiTable.rowAtPoint(point);
    int column = _uiTable.columnAtPoint(point);
    if (row == -1)
    {
      this.contextMatchItem = null;
      return null;
    }
    _uiTable.changeSelection(row, Math.max(column, 0), false, false);
    this.contextMatchItem = getItemAtRow(row);
    _logger.debug(String.format("Selected row %d: %s", row, this.contextMatchItem));
    return this.contextMatchItem;
  }

  /**
   * @param row Row as shown, which depends on the column the table is sorted on
   */
  private BatchMatchItem getItemAtRow(int row)
  {
    return _items.get(_uiTable.convertRowIndexToModel(row));
  }

  /**
   * Returns a number which is one digit longer than the highest playlist number, to size the number column.
   */
  private int getWidestNumber()
  {
    return (_items.stream().mapToInt(BatchMatchItem::getPlaylistNumber).max().orElse(0) + 1) * 10;
  }

  /**
   * Keeps a change in a cell which is still being edited, like a match chosen in the list.
   */
  public void stopEditing()
  {
    if (_uiTable.isEditing())
    {
      _uiTable.getCellEditor().stopCellEditing();
    }
  }

  /**
   * @return Width the scroll pane needs to show every column without scrolling sideways, also when it scrolls down
   */
  public int getTableWidth()
  {
    Insets insets = _uiScrollPane.getInsets();
    return sumColumnWidths(TableColumn::getPreferredWidth) + insets.left + insets.right + _uiScrollPane.getVerticalScrollBar().getPreferredSize().width;
  }

  /**
   * Make each column at least as wide as its heading, with room for the arrow shown when sorting on it, also when resizing it.
   * Both depend on the font and theme.
   */
  private void fitHeadings()
  {
    Icon sortArrow = UIManager.getIcon("Table.ascendingSortIcon");
    int sortArrowWidth = sortArrow == null ? 0 : sortArrow.getIconWidth() + 4; // 4: default gap between text and icon
    TableColumnModel cm = _uiTable.getColumnModel();
    for (int ix = 0; ix < cm.getColumnCount(); ix++)
    {
      TableColumn column = cm.getColumn(ix);
      TableCellRenderer renderer = column.getHeaderRenderer() == null ? _uiTable.getTableHeader().getDefaultRenderer() : column.getHeaderRenderer();
      Component heading = renderer.getTableCellRendererComponent(_uiTable, column.getHeaderValue(), false, false, -1, ix);
      int width = heading.getPreferredSize().width + sortArrowWidth;
      column.setMaxWidth(Math.max(column.getMaxWidth(), width));
      column.setMinWidth(Math.max(column.getMinWidth(), width));
      column.setPreferredWidth(Math.max(column.getPreferredWidth(), width));
    }
  }

  private static void fixWidth(TableColumn column)
  {
    int width = column.getPreferredWidth();
    column.setMaxWidth(Math.max(column.getMaxWidth(), width));
    column.setMinWidth(width);
    column.setMaxWidth(width);
    column.setResizable(false);
  }

  private int sumColumnWidths(ToIntFunction<TableColumn> width)
  {
    int sum = 0;
    TableColumnModel cm = _uiTable.getColumnModel();
    for (int ix = 0; ix < cm.getColumnCount(); ix++)
    {
      sum += width.applyAsInt(cm.getColumn(ix));
    }
    return sum;
  }

  @Override
  public int getWidth()
  {
    return _uiScrollPane.getWidth();
  }

  private ZebraJTable createTable()
  {
    return new ZebraJTable()
    {
      /**
       * Fill the width of the dialog, so dragging a column border takes room from the "Matched Name" column.
       * Scroll sideways when the dialog is too narrow for the columns.
       */
      @Override
      public boolean getScrollableTracksViewportWidth()
      {
        return getParent() instanceof JViewport viewport && viewport.getWidth() >= sumColumnWidths(TableColumn::getMinWidth);
      }

      @Override
      public String getToolTipText(MouseEvent event)
      {
        Point point = event.getPoint();
        int rawRowIx = rowAtPoint(point);
        int rawColIx = columnAtPoint(point);
        if (rawRowIx >= 0 && rawColIx >= 0)
        {
          int rowIx = convertRowIndexToModel(rawRowIx);
          int colIx = convertColumnIndexToModel(rawColIx);
          if (rowIx >= 0 && rowIx < _items.size() && (colIx == COLUMN_ORIGINAL_NAME || colIx == COLUMN_PLAY || colIx == COLUMN_MATCH))
          {
            BatchMatchItem item = _items.get(rowIx);
            if (colIx == COLUMN_ORIGINAL_NAME)
            {
              return item.getEntry().getTrackFolder();
            }
            else
            {
              PotentialPlaylistEntryMatch match = item.getSelectedMatch();
              if (match != null)
              {
                return match.getTrackFolder();
              }
            }
          }
        }
        return super.getToolTipText(event);
      }
    };
  }

  private static final class ButtonRenderer implements TableCellRenderer
  {
    private final JButton button = new JButton();

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column)
    {
      button.setText("PLAY");
      return button;
    }
  }

  private class ButtonEditor extends AbstractCellEditor implements TableCellEditor, ActionListener
  {
    private final JTable table;
    private final JButton button = new JButton();

    ButtonEditor(JTable table)
    {
      this.table = table;
      button.addActionListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e)
    {
      BatchMatchItem item = getItemAtRow(table.getEditingRow());
      PotentialPlaylistEntryMatch match = item.getSelectedMatch();
      if (match == null)
      {
        return; // Skipped
      }

      try
      {
        Desktop.getDesktop().open(match.getTrack().toFile());
      }
      catch (Exception ex)
      {
        _logger.warn(ex);
      }
    }

    @Override
    public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column)
    {
      button.setText("PLAY");
      return button;
    }

    @Override
    public Object getCellEditorValue()
    {
      return button.getText();
    }

    @Override
    public boolean isCellEditable(EventObject anEvent)
    {
      if (anEvent instanceof MouseEvent)
      {
        int clickCountToStart = 1;
        return ((MouseEvent) anEvent).getClickCount() >= clickCountToStart;
      }
      return true;
    }

    @Override
    public boolean shouldSelectCell(EventObject anEvent)
    {
      return true;
    }

    @Override
    public boolean stopCellEditing()
    {
      return super.stopCellEditing();
    }

    @Override
    public void cancelCellEditing()
    {
      super.cancelCellEditing();
    }
  }

  private final class MatchTableModel extends AbstractTableModel
  {
    @Override
    public int getRowCount()
    {
      return _items.size();
    }

    @Override
    public int getColumnCount()
    {
      return 5;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex)
    {
      if (rowIndex >= _items.size())
      {
        return null;
      }

      final BatchMatchItem item = _items.get(rowIndex);
      return switch (columnIndex)
        {
          case COLUMN_NUMBER -> item.getPlaylistNumber();
          case COLUMN_ORIGINAL_NAME -> item.getEntry().getTrackFileName();
          case COLUMN_PLAY -> "";
          case COLUMN_USE -> item.isAccepted();
          case COLUMN_MATCH ->
            item.getSelectedMatch() == null ? NO_MATCH : item.getSelectedMatch().getTrack().getFileName().toString();
          default -> null;
        };
    }

    @Override
    public String getColumnName(int column)
    {
      return switch (column)
        {
          case COLUMN_NUMBER -> "#";
          case COLUMN_ORIGINAL_NAME -> "Original Name";
          case COLUMN_PLAY -> "Preview";
          case COLUMN_USE -> "Use";
          case COLUMN_MATCH -> "Matched Name";
          default -> null;
        };
    }

    @Override
    public Class<?> getColumnClass(int columnIndex)
    {
      return switch (columnIndex)
        {
          case COLUMN_NUMBER -> Integer.class;
          case COLUMN_USE -> Boolean.class;
          default -> Object.class;
        };
    }

    @Override
    public void setValueAt(Object value, int rowIndex, int columnIndex)
    {
      if (columnIndex == COLUMN_USE && rowIndex < _items.size())
      {
        _items.get(rowIndex).setAccepted((Boolean) value);
        fireTableCellUpdated(rowIndex, columnIndex);
      }
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex)
    {
      //return super.isCellEditable(rowIndex, columnIndex);
      return columnIndex == COLUMN_PLAY || columnIndex == COLUMN_USE || columnIndex == COLUMN_MATCH;
    }
  }

  private class MatchEditor extends AbstractCellEditor implements TableCellEditor
  {
    private final JComboBox<PotentialPlaylistEntryMatch> combo;
    private final MatchComboBoxModel model;

    MatchEditor()
    {
      this.model = new MatchComboBoxModel();
      this.combo = new JComboBox<>(model);
      this.combo.setRenderer(new MyComboBoxRenderer());
      this.combo.setMaximumRowCount(25);
      this.combo.setFocusable(false);
      // Show the row again, highlighted, as soon as a match is chosen
      this.combo.addActionListener(e -> stopCellEditing());
      this.combo.addMouseListener(new MouseAdapter()
      {
        @Override
        public void mousePressed(MouseEvent e)
        {
          if (SwingUtilities.isRightMouseButton(e))
          {
            ClosestMatchesSearchScrollableResultsPanel.this.contextMatchItem = MatchEditor.this.model.getMatchItem();
            ClosestMatchesSearchScrollableResultsPanel.this._playlistEntryRightClickMenu.show(MatchEditor.this.combo, e.getX(), e.getY());
          }
        }
      });
    }

    @Override
    public Object getCellEditorValue()
    {
      return combo.getSelectedIndex() - 1;
    }

    @Override
    public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column)
    {
      BatchMatchItem item = getItemAtRow(row);
      model.setMatchedItem(item);
      // _model.setMatches(item);
      combo.setSelectedIndex(item.getSelectedIx());
      return combo;
    }

    private final class MyComboBoxRenderer extends BasicComboBoxRenderer
    {
      @Override
      public Component getListCellRendererComponent(JList list, Object value, int index, boolean isSelected, boolean cellHasFocus)
      {
        JComponent comp = (JComponent) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);

        if (isSelected)
        {
          if (index > 0)
          {
            list.setToolTipText(((PotentialPlaylistEntryMatch) value).getTrackFolder());
          }
        }

        return comp;
      }
    }
  }

  private static final class MatchComboBoxModel extends DefaultComboBoxModel<PotentialPlaylistEntryMatch>
  {

    private BatchMatchItem batchMatchItem;

    public void setMatchedItem(BatchMatchItem batchMatchItem)
    {
      this.batchMatchItem = batchMatchItem;
      super.removeAllElements();
      super.addAll(batchMatchItem.getMatches());
    }

    public BatchMatchItem getMatchItem()
    {
      return this.batchMatchItem;
    }

    @Override
    public void setSelectedItem(Object anItem)
    {
      _logger.info(String.format("Selected: %s ", anItem));
      this.batchMatchItem.setSelectedMatch((PotentialPlaylistEntryMatch) anItem);
      super.setSelectedItem(anItem);
    }
  }

  /**
   * This method is called from within the constructor to
   * initialize the form.
   */
  private void initComponents()
  {

    _uiScrollPane = new JScrollPane();
    _uiTable = createTable();

    setLayout(new BorderLayout());

    _uiTable.setAutoCreateRowSorter(true);
    _uiTable.setModel(new MatchTableModel());
    _uiTable.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
    _uiScrollPane.setViewportView(_uiTable);

    add(_uiScrollPane, BorderLayout.CENTER);

    _playlistEntryRightClickMenu = new JPopupMenu();

    JMenuItem _miOpenFileLocation = new JMenuItem();
    _miOpenFileLocation.setText("Open match file location");
    _miOpenFileLocation.addActionListener(evt -> {
      // Note that the _miOpenFileLocation.location is location of the original mouse click
      this.openClickedMatchedPlayListEntryLocation();
    });
    _playlistEntryRightClickMenu.add(_miOpenFileLocation);
  }

  private void openClickedMatchedPlayListEntryLocation()
  {
    if (this.contextMatchItem != null)
    {
      PotentialPlaylistEntryMatch match = contextMatchItem.getSelectedMatch();
      if (match != null)
      {
        _logger.debug(String.format("Selected: %s", match));
        // ToDo: use playlist directory to determine absolute path
        new OpenFileLocation(this).openFileLocation(match.getTrack().toAbsolutePath());
      }
    }
  }

}

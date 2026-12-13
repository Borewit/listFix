package listfix.model.playlists;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dragging entries to another position in the playlist.
 */
public class PlaylistMoveTests
{
  @TempDir
  Path tempDir;

  private Path path;
  private Playlist playlist;
  private List<PlaylistEntry> original;

  @BeforeEach
  public void load() throws IOException
  {
    // The first and the third entry are the same track, with another title
    this.path = Files.writeString(this.tempDir.resolve("list.m3u8"), "#EXTM3U\n"
      + "#EXTINF:-1,First\nhttp://example.com/a\n"
      + "#EXTINF:-1,Other\nhttp://example.com/b\n"
      + "#EXTINF:-1,Second\nhttp://example.com/a\n"
      + "#EXTINF:-1,Last\nhttp://example.com/c\n");
    this.playlist = Playlist.load(this.path, null, PlaylistClosestMatchTests.playlistOptions);
    this.original = new ArrayList<>(this.playlist.getEntries());
  }

  /**
   * @param index    Position to insert at, before the entries are moved
   * @param rows     Entries to move
   * @param expected Expected order, as positions before the move
   */
  private void assertMoved(int index, List<Integer> rows, List<Integer> expected)
  {
    final List<PlaylistEntry> entries = new ArrayList<>();
    rows.forEach(row -> entries.add(this.original.get(row)));

    this.playlist.move(entries, index);

    assertEquals(expected.size(), this.playlist.size());
    for (int i = 0; i < expected.size(); i++)
    {
      assertSame(this.original.get(expected.get(i)), this.playlist.get(i), "Position " + i);
    }
  }

  @Test
  public void movesSecondOfTwoEqualEntries() throws IOException
  {
    assertMoved(4, List.of(2), List.of(0, 1, 3, 2));
    assertTrue(this.playlist.isModified());

    this.playlist.save(this.playlist.getType(), null);
    List<String> titles = new ArrayList<>();
    for (String line : Files.readAllLines(this.path))
    {
      if (line.startsWith("#EXTINF"))
      {
        titles.add(line.substring(line.indexOf(',') + 1));
      }
    }
    assertEquals(List.of("First", "Other", "Last", "Second"), titles);
  }

  @Test
  public void movesUp()
  {
    assertMoved(0, List.of(2, 3), List.of(2, 3, 0, 1));
  }

  @Test
  public void movesEntriesAroundPosition()
  {
    assertMoved(2, List.of(0, 3), List.of(1, 0, 3, 2));
  }

  @Test
  public void movesToSamePosition()
  {
    assertMoved(2, List.of(2), List.of(0, 1, 2, 3));
    assertFalse(this.playlist.isModified());
  }

  /**
   * Dragged from the tab of another playlist.
   */
  @Test
  public void insertsEntryOfOtherPlaylist() throws IOException
  {
    PlaylistEntry entry = Playlist.load(this.path, null, PlaylistClosestMatchTests.playlistOptions).get(0);

    this.playlist.move(Collections.singletonList(entry), 0);

    assertEquals(5, this.playlist.size());
    assertSame(entry, this.playlist.get(0));
    assertSame(this.original.get(0), this.playlist.get(1));
  }

  @Test
  public void findsIndexOfSecondOfTwoEqualEntries()
  {
    assertEquals(2, this.playlist.indexOf(this.original.get(2)));
  }
}

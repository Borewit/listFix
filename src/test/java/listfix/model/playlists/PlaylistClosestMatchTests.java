package listfix.model.playlists;

import listfix.io.IPlaylistOptions;
import listfix.model.BatchMatchItem;
import listfix.view.support.IProgressObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class PlaylistClosestMatchTests
{
  private static final int ENTRY_COUNT = 5000;

  public static final IPlaylistOptions playlistOptions = new IPlaylistOptions()
  {
    @Override
    public boolean getAlwaysUseUNCPaths()
    {
      return false;
    }

    @Override
    public boolean getSavePlaylistsWithRelativePaths()
    {
      return false;
    }

    @Override
    public String getIgnoredSmallWords()
    {
      return "an, and, dsp, in, my, of, the, to";
    }

    @Override
    public int getMaxClosestResults()
    {
      return 20;
    }

    @Override
    public boolean getCaseInsensitiveExactMatching()
    {
      return false;
    }

    @Override
    public Set<String> getPlaylistDirectories()
    {
      return Set.of();
    }
  };

  @TempDir
  Path tempDir;

  /**
   * Loads a playlist of missing entries, named "song 00000.mp3", "song 00001.mp3", ...
   */
  private Playlist loadPlaylistWithMissingEntries() throws IOException
  {
    List<String> lines = new ArrayList<>(ENTRY_COUNT);
    for (int i = 0; i < ENTRY_COUNT; i++)
    {
      lines.add(String.format("song %05d.mp3", i));
    }
    Path playlistPath = tempDir.resolve("missing.m3u8");
    Files.write(playlistPath, lines);
    return Playlist.load(playlistPath, null, playlistOptions);
  }

  /**
   * Returns a media library with a single file, which shares the token "song" with every playlist entry.
   */
  private List<String> libraryFiles()
  {
    return List.of(tempDir.resolve("library").resolve("song.flac").toString());
  }

  @Test
  public void findsAMatchForEveryMissingEntryInPlaylistOrder() throws IOException
  {
    Playlist playlist = loadPlaylistWithMissingEntries();
    assertEquals(ENTRY_COUNT, playlist.size(), "Number of playlist entries");

    List<BatchMatchItem> matches = playlist.findClosestMatches(libraryFiles(), null);

    List<String> expected = playlist.getEntries().stream().map(PlaylistEntry::getTrackFileName).collect(Collectors.toList());
    List<String> actual = matches.stream().map(item -> item.getEntry().getTrackFileName()).collect(Collectors.toList());
    assertEquals(expected, actual, "Every missing entry is reported once, in playlist order");
  }

  @Test
  public void reportsCompleteProgress() throws IOException
  {
    Playlist playlist = loadPlaylistWithMissingEntries();
    final AtomicInteger lastProgress = new AtomicInteger();
    IProgressObserver<String> observer = new IProgressObserver<>()
    {
      @Override
      public void reportProgress(int progress)
      {
        lastProgress.set(progress);
      }

      @Override
      public void reportProgress(int progress, String state)
      {
        lastProgress.set(progress);
      }

      @Override
      public boolean getCancelled()
      {
        return false;
      }
    };

    playlist.findClosestMatches(libraryFiles(), observer);

    assertEquals(100, lastProgress.get(), "Progress reported after the last entry");
  }

  @Test
  public void keepsASkippedEntryAsItWas() throws IOException
  {
    Path playlistPath = tempDir.resolve("two.m3u8");
    Files.write(playlistPath, List.of("song one.mp3", "song two.mp3"));
    Playlist playlist = Playlist.load(playlistPath, null, playlistOptions);
    List<BatchMatchItem> matches = playlist.findClosestMatches(libraryFiles(), null);
    assertEquals(2, matches.size());

    matches.get(0).setSelectedMatch(null); // "< skip >"
    playlist.applyClosestMatchSelections(matches);

    assertEquals("song one.mp3", playlist.getEntries().get(0).getTrackFileName(), "Skipped");
    assertEquals("song.flac", playlist.getEntries().get(1).getTrackFileName(), "Replaced by the match");
  }
}

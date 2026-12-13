package listfix.model.playlists;

import listfix.config.IMediaLibrary;
import listfix.util.WorkerPool;
import listfix.view.support.IProgressObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlaylistRepairTests
{
  private static final int ENTRY_COUNT = 500;

  @TempDir
  Path tempDir;

  /**
   * Records the threads which report to the progress observer.
   */
  private static final class ThreadRecorder implements IProgressObserver<String>
  {
    final Set<String> threadNames = ConcurrentHashMap.newKeySet();

    @Override
    public void reportProgress(int progress)
    {
    }

    @Override
    public void reportProgress(int progress, String state)
    {
    }

    @Override
    public boolean getCancelled()
    {
      this.threadNames.add(Thread.currentThread().getName());
      return false;
    }

    void assertOnlyWorkerThreads()
    {
      assertFalse(this.threadNames.isEmpty(), "Observer should have been polled");
      assertTrue(this.threadNames.size() <= WorkerPool.getParallelism(),
        String.format("Used %d threads, with a parallelism of %d", this.threadNames.size(), WorkerPool.getParallelism()));
      for (String threadName : this.threadNames)
      {
        assertTrue(threadName.startsWith(WorkerPool.THREAD_NAME_PREFIX), "Unexpected thread: " + threadName);
      }
    }
  }

  /**
   * Loads a playlist with entries which point to a directory which does not exist.
   */
  private Playlist loadPlaylistWithMissingEntries() throws IOException
  {
    List<String> lines = new ArrayList<>(ENTRY_COUNT);
    for (int i = 0; i < ENTRY_COUNT; i++)
    {
      lines.add(String.format("moved/song %05d.mp3", i));
    }
    Path playlistPath = this.tempDir.resolve("missing.m3u8");
    Files.write(playlistPath, lines);
    return Playlist.load(playlistPath, null, PlaylistClosestMatchTests.playlistOptions);
  }

  /**
   * Creates a media library on disk, holding a file for each of the playlist entries.
   */
  private IMediaLibrary createMediaLibrary() throws IOException
  {
    final Path libraryDir = Files.createDirectory(this.tempDir.resolve("library"));
    final Set<String> files = new TreeSet<>();
    for (int i = 0; i < ENTRY_COUNT; i++)
    {
      files.add(Files.createFile(libraryDir.resolve(String.format("song %05d.mp3", i))).toString());
    }
    return new IMediaLibrary()
    {
      @Override
      public Set<String> getMediaDirectories()
      {
        return Set.of(libraryDir.toString());
      }

      @Override
      public Set<String> getNestedDirectories()
      {
        return Set.of(libraryDir.toString());
      }

      @Override
      public Set<String> getNestedMediaFiles()
      {
        return files;
      }
    };
  }

  @Test
  public void repairsMissingEntriesOnWorkerThreads() throws IOException
  {
    Playlist playlist = loadPlaylistWithMissingEntries();
    assertEquals(ENTRY_COUNT, playlist.getMissingCount(), "Missing entries before repair");
    ThreadRecorder observer = new ThreadRecorder();

    List<PlaylistEntry> fixed = playlist.repair(createMediaLibrary(), observer);

    assertEquals(ENTRY_COUNT, fixed.size(), "Repaired entries");
    assertEquals(0, playlist.getMissingCount(), "Missing entries after repair");
    assertEquals(ENTRY_COUNT, playlist.getFixedCount(), "Fixed entries after repair");
    assertTrue(playlist.isModified(), "Playlist is modified by the repair");
    observer.assertOnlyWorkerThreads();
  }

  @Test
  public void repairWithoutMatchesLeavesPlaylistUnmodified() throws IOException
  {
    Playlist playlist = loadPlaylistWithMissingEntries();
    IMediaLibrary emptyLibrary = new IMediaLibrary()
    {
      @Override
      public Set<String> getMediaDirectories()
      {
        return Set.of();
      }

      @Override
      public Set<String> getNestedDirectories()
      {
        return Set.of();
      }

      @Override
      public Set<String> getNestedMediaFiles()
      {
        return Set.of();
      }
    };

    List<PlaylistEntry> fixed = playlist.repair(emptyLibrary, null);

    assertTrue(fixed.isEmpty(), "Nothing to repair");
    assertEquals(ENTRY_COUNT, playlist.getMissingCount(), "Missing entries after repair");
    assertFalse(playlist.isModified(), "Playlist is not modified");
  }

  @Test
  public void refreshesStatusOfRepairedEntriesWhenAnotherEntryFails() throws IOException
  {
    Playlist playlist = loadPlaylistWithMissingEntries();
    final Path libraryDir = Files.createDirectory(this.tempDir.resolve("library"));
    // The first entry is found, the second entry matches a media file with an invalid path, the other entries have no match
    final Set<String> files = new LinkedHashSet<>();
    files.add(Files.createFile(libraryDir.resolve("song 00000.mp3")).toString());
    files.add("invalid\u0000folder" + File.separator + "song 00001.mp3");
    IMediaLibrary library = new IMediaLibrary()
    {
      @Override
      public Set<String> getMediaDirectories()
      {
        return Set.of(libraryDir.toString());
      }

      @Override
      public Set<String> getNestedDirectories()
      {
        return Set.of(libraryDir.toString());
      }

      @Override
      public Set<String> getNestedMediaFiles()
      {
        return files;
      }
    };

    assertThrows(InvalidPathException.class, () -> playlist.repair(library, null));

    assertEquals(ENTRY_COUNT - 1, playlist.getMissingCount(), "Missing entries after repair");
    assertEquals(1, playlist.getFixedCount(), "Fixed entries after repair");
    assertTrue(playlist.isModified(), "Playlist is modified by the repair");
  }

  @Test
  public void searchesClosestMatchesOnWorkerThreads() throws IOException
  {
    Playlist playlist = loadPlaylistWithMissingEntries();
    ThreadRecorder observer = new ThreadRecorder();

    playlist.findClosestMatches(List.of(this.tempDir.resolve("song.flac").toString()), observer);

    observer.assertOnlyWorkerThreads();
  }
}

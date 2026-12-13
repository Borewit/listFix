package listfix.model.playlists;

import io.github.borewit.lizzy.playlist.PlaylistFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The titles, durations, attributes and other directives of an M3U playlist.
 */
public class PlaylistM3uMetadataTests
{
  private static final String HEADER = "#EXTM3U url-tvg=\"http://example.com/guide.xml\"\n#PLAYLIST:Favourites\n";
  private static final String NEWS = "#EXTINF:-1 tvg-id=\"news\" group-title=\"News, sport\",News\n#EXTVLCOPT:network-caching=1000\nhttp://example.com/news\n";
  private static final String PLAIN = "http://example.com/plain\n";
  private static final String FOOTER = "# The end\n";

  @TempDir
  Path tempDir;

  private Path track;
  private String song;

  @BeforeEach
  public void createTrack() throws IOException
  {
    this.track = Files.createFile(this.tempDir.resolve("song.mp3")).toAbsolutePath();
    this.song = "#EXTINF:123,Artist - Song\n" + this.track + "\n";
  }

  private Path write(String name, String content) throws IOException
  {
    return Files.writeString(this.tempDir.resolve(name), content);
  }

  private static Playlist load(Path path) throws IOException
  {
    return Playlist.load(path, null, PlaylistClosestMatchTests.playlistOptions);
  }

  private static String read(Path path) throws IOException
  {
    return Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n");
  }

  @ParameterizedTest
  @ValueSource(strings = {"list.m3u", "list.m3u8"})
  public void savesUnchanged(String name) throws IOException
  {
    String content = HEADER + NEWS + this.song + PLAIN + FOOTER;
    Path path = write(name, content);
    Playlist playlist = load(path);

    // Once more, the playlist which has been written replaces the one which was read
    for (int i = 0; i < 2; i++)
    {
      playlist.save(playlist.getType(), null);
      assertEquals(content, read(path));
    }
  }

  @Test
  public void savesPlaylistWithoutTitlesUnchanged() throws IOException
  {
    String content = PLAIN + this.track + "\n";
    Path path = write("list.m3u8", content);
    Playlist playlist = load(path);
    playlist.save(playlist.getType(), null);
    assertEquals(content, read(path));
  }

  @Test
  public void savesPlaylistWithoutTracksUnchanged() throws IOException
  {
    Path path = write("list.m3u8", HEADER);
    Playlist playlist = load(path);
    playlist.save(playlist.getType(), null);
    assertEquals(HEADER, read(path));
  }

  @Test
  public void titleFollowsTrack() throws IOException
  {
    Path path = write("list.m3u8", HEADER + NEWS + this.song + PLAIN + FOOTER);
    Playlist playlist = load(path);

    playlist.reorder(Playlist.SortIx.Reverse, false);
    playlist.save(playlist.getType(), null);
    assertEquals(HEADER + PLAIN + this.song + NEWS + FOOTER, read(path));

    playlist.remove(new int[]{1});
    playlist.save(playlist.getType(), null);
    assertEquals(HEADER + PLAIN + NEWS + FOOTER, read(path));
  }

  @Test
  public void repairedTrackKeepsTitle() throws IOException
  {
    Path path = write("list.m3u8", HEADER + this.song.replace("song.mp3", "gone.mp3"));
    Playlist playlist = load(path);

    ((FilePlaylistEntry) playlist.get(0)).update(this.track);
    playlist.save(playlist.getType(), null);

    assertEquals(HEADER + this.song, read(path));
  }

  @Test
  public void addedTrackHasNoTitle() throws IOException
  {
    Path added = Files.createFile(this.tempDir.resolve("added.mp3")).toAbsolutePath();
    Path path = write("list.m3u8", HEADER + this.song + FOOTER);
    Playlist playlist = load(path);

    playlist.addAt(0, List.of(added), null);
    playlist.save(playlist.getType(), null);

    assertEquals(HEADER + added + "\n" + this.song + FOOTER, read(path));
  }

  @Test
  public void titlesAreInsertedWithTracks() throws IOException
  {
    Path path = write("list.m3u8", PLAIN);
    Playlist inserted = load(write("inserted.m3u8", HEADER + this.song + FOOTER));
    Playlist playlist = load(path);

    playlist.addAllAt(1, inserted.getEntries());
    playlist.save(playlist.getType(), null);

    // The header and the footer belong to the other playlist
    assertEquals("#EXTM3U\n" + PLAIN + this.song, read(path));
  }

  @Test
  public void addingPlaylistKeepsFormatAndHeader() throws IOException
  {
    Path path = write("list.m3u8", HEADER + this.song + FOOTER);
    Path pls = write("added.pls", "[playlist]\nFile1=http://example.com/plain\nNumberOfEntries=1\nVersion=2\n");
    Playlist playlist = load(path);

    playlist.add(List.of(pls), null);

    assertEquals(PlaylistFormat.m3u8, playlist.getType());
    playlist.save(playlist.getType(), null);
    assertEquals(HEADER + this.song + PLAIN + FOOTER, read(path));
  }

  @Test
  public void convertsBetweenM3uAndM3u8() throws Exception
  {
    String content = HEADER + NEWS + this.song + FOOTER;
    Playlist playlist = load(write("list.m3u", content));

    Path m3u8 = this.tempDir.resolve("converted.m3u8");
    playlist.saveAs(m3u8, PlaylistFormat.m3u8, null);
    assertEquals(content, read(m3u8));

    Path m3u = this.tempDir.resolve("converted.m3u");
    load(m3u8).saveAs(m3u, PlaylistFormat.m3u, null);
    assertEquals(content, read(m3u));
  }

  /**
   * The titles are still known after the playlist has been saved in a format which cannot hold them.
   */
  @Test
  public void titlesSurviveOtherFormat() throws Exception
  {
    Playlist playlist = load(write("list.m3u8", this.song));
    playlist.saveAs(this.tempDir.resolve("converted.pls"), PlaylistFormat.pls, null);
    Path path = this.tempDir.resolve("converted.m3u8");
    playlist.saveAs(path, PlaylistFormat.m3u8, null);
    assertEquals("#EXTM3U\n" + this.song, read(path));
  }
}

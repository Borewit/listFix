package listfix.io.playlists;

import io.github.borewit.lizzy.playlist.SpecificPlaylist;
import io.github.borewit.lizzy.playlist.m3u.M3U;
import io.github.borewit.lizzy.playlist.m3u.M3U8;
import io.github.borewit.lizzy.playlist.m3u.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What an M3U or M3U8 playlist holds besides the locations of its tracks, which is not part of a generic playlist:
 * titles, durations, attributes, other directives and comments.
 */
public final class M3uMetadata
{
  private M3uMetadata()
  {
  }

  /**
   * Returns the tracks of the playlist, in the order of {@link SpecificPlaylist#toPlaylist()}.
   *
   * @return Empty if the playlist is not an M3U or M3U8 playlist
   */
  public static List<Resource> getTracks(SpecificPlaylist playlist)
  {
    return getResources(playlist).stream()
      .filter(resource -> resource.getLocation() != null)
      .collect(Collectors.toList());
  }

  /**
   * Writes the metadata to a playlist. Does nothing if that is not an M3U or M3U8 playlist.
   *
   * @param source Playlist to copy the header and the footer from, of any format
   * @param target Playlist to write to
   * @param tracks For each track of the target the track it has been read from, or null if it has no metadata
   */
  public static void copy(SpecificPlaylist source, SpecificPlaylist target, List<Resource> tracks)
  {
    final List<Resource> targetTracks = getResources(target);
    if (targetTracks.size() != tracks.size())
    {
      // Also if the target is of another format
      return;
    }
    boolean hasMetadata = false;
    for (int i = 0; i < tracks.size(); i++)
    {
      final Resource track = tracks.get(i);
      if (track != null)
      {
        final Resource targetTrack = targetTracks.get(i);
        targetTrack.setName(track.getName());
        targetTrack.setLength(track.getLength());
        targetTrack.setAttributes(track.getAttributes());
        targetTrack.getDirectives().addAll(track.getDirectives());
        hasMetadata |= track.getName() != null || track.getLength() >= 0 || track.getAttributes() != null;
      }
    }

    final Header header = Header.of(source);
    setHeader(target, header, header.isExtended || hasMetadata);
  }

  // M3U and M3U8 have no public type in common

  private static List<Resource> getResources(SpecificPlaylist playlist)
  {
    if (playlist instanceof M3U)
    {
      return ((M3U) playlist).getResources();
    }
    return playlist instanceof M3U8 ? ((M3U8) playlist).getResources() : List.of();
  }

  private static void setHeader(SpecificPlaylist playlist, Header header, boolean isExtended)
  {
    if (playlist instanceof M3U)
    {
      final M3U m3u = (M3U) playlist;
      m3u.setExtensionM3U(isExtended);
      m3u.setHeaderAttributes(header.attributes);
      m3u.getHeaderDirectives().addAll(header.directives);
      m3u.getFooterDirectives().addAll(header.footer);
    }
    else if (playlist instanceof M3U8)
    {
      final M3U8 m3u8 = (M3U8) playlist;
      m3u8.setExtensionM3U(isExtended);
      m3u8.setHeaderAttributes(header.attributes);
      m3u8.getHeaderDirectives().addAll(header.directives);
      m3u8.getFooterDirectives().addAll(header.footer);
    }
  }

  private static final class Header
  {
    private final boolean isExtended;
    private final String attributes;
    private final List<String> directives;
    private final List<String> footer;

    private Header(boolean isExtended, String attributes, List<String> directives, List<String> footer)
    {
      this.isExtended = isExtended;
      this.attributes = attributes;
      this.directives = new ArrayList<>(directives);
      this.footer = new ArrayList<>(footer);
    }

    private static Header of(SpecificPlaylist playlist)
    {
      if (playlist instanceof M3U)
      {
        final M3U m3u = (M3U) playlist;
        return new Header(m3u.isExtensionM3U(), m3u.getHeaderAttributes(), m3u.getHeaderDirectives(), m3u.getFooterDirectives());
      }
      if (playlist instanceof M3U8)
      {
        final M3U8 m3u8 = (M3U8) playlist;
        return new Header(m3u8.isExtensionM3U(), m3u8.getHeaderAttributes(), m3u8.getHeaderDirectives(), m3u8.getFooterDirectives());
      }
      return new Header(false, null, List.of(), List.of());
    }
  }
}

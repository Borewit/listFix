package listfix.model.playlists;

import io.github.borewit.lizzy.content.Content;
import io.github.borewit.lizzy.playlist.Media;
import io.github.borewit.lizzy.playlist.m3u.Resource;
import listfix.model.enums.PlaylistEntryStatus;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;

public abstract class PlaylistEntry implements Cloneable
{
  // logger
  /**
   * The list of folders we know don't exist.
   */
  public static List<String> NonExistentDirectories = new ArrayList<>();

  // Status of this item.
  protected PlaylistEntryStatus _status = PlaylistEntryStatus.Exists;

  // Has this item been fixed?
  protected boolean _isFixed;

  // The file this entry belongs to.
  protected final Playlist playlist;
  protected final Media media;

  /**
   * The track this entry was read from, with its title and other metadata. Null if it was not read from an M3U or M3U8 playlist.
   */
  Resource m3uTrack;


  /**
   * Returns the _status.
   */
  public PlaylistEntryStatus getStatus()
  {
    return _status;
  }

  // Construct an M3U URL entry.

  protected PlaylistEntry(Playlist playlist, Media media)
  {
    this.playlist = playlist;
    this.media = media;
  }

  protected void copyTo(PlaylistEntry target)
  {
    target._status = this._status;
    target.m3uTrack = this.m3uTrack;
  }

  public void markFixedIfFound()
  {
    if (getStatus() == PlaylistEntryStatus.Found)
    {
      _isFixed = true;
    }
  }

  public Media getMedia()
  {
    return this.media;
  }

  public abstract String getTrackFolder();

  public abstract String getTrackFileName();

  // check the file system for existence if we don't already know the file exists.
  protected abstract boolean exists();

  public abstract void recheckFoundStatus();

  public boolean isFound()
  {
    return getStatus() == PlaylistEntryStatus.Found;
  }

  public boolean isFixed()
  {
    return _isFixed;
  }

  public void setFixed(boolean fixed)
  {
    _isFixed = fixed;
  }

  public abstract boolean isURL();

  public abstract boolean isRelative();

  /**
   * Finds the media files with a file name similar to the file name of this entry.
   *
   * @param index Index of the media library to search in
   * @return The best matches, ordered by descending score
   */
  public List<PotentialPlaylistEntryMatch> findClosestMatches(ClosestMatchIndex index)
  {
    return index.findClosestMatches(getTrackFileName());
  }

  @Override
  public abstract Object clone();

  public static PlaylistEntry makePlaylistEntry(Playlist playlist, Media media)
  {
    Content content = media.getSource();
    try
    {
      URI uri = content.getURI();
      if (!"file".equalsIgnoreCase(uri.getScheme()))
      {
        return new UriPlaylistEntry(playlist, media);
      }
    }
    catch (URISyntaxException e)
    {
      // ignore
    }
    return new FilePlaylistEntry(playlist, media);
  }
}

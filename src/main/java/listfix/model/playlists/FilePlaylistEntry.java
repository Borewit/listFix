package listfix.model.playlists;

import io.github.borewit.lizzy.content.Content;
import io.github.borewit.lizzy.playlist.Media;
import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.config.IMediaLibrary;
import listfix.io.FileUtils;
import listfix.model.enums.PlaylistEntryStatus;
import listfix.util.FileUri;
import listfix.util.OperatingSystem;
import listfix.util.PathSanitizer;

import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

public class FilePlaylistEntry extends PlaylistEntry
{
  // This entry's File object.
  private static final boolean isWindows = File.separatorChar == '\\';
  protected Path trackPath;
  protected Path playlistPath;

  /**
   * True if the playlist refers to this track with a file: URI, instead of a path.
   */
  boolean uriNotation;

  public FilePlaylistEntry(Playlist playlist, Media media)
  {
    super(playlist, media);
    final String source = media.getSource().toString();
    this.uriNotation = FileUri.isFileUri(source);
    this.trackPath = parsePath(source);
    this.playlistPath = playlist.getPath();
    // should we skip the exists check?
    if (this.skipExistsCheck())
    {
      _status = PlaylistEntryStatus.Missing;
    }
    // if we should check, do so...
    else if (this.exists())
    {
      // file was found in its current location
      _status = PlaylistEntryStatus.Found;
    }
    else
    {
      // file was not found
      if (!this.trackPath.isAbsolute())
      {
        if (OperatingSystem.isWindows())
        {
          // try one more thing, winamp creates some stupid lists (saves out pseudo-relative lists where the entries are assumed to be on the same drive as where the list is found)
          // only attempt this hack on windows...

          if (Files.exists(playlistPath.getRoot().resolve(trackPath)))
          {
            _status = PlaylistEntryStatus.Found;
            this.trackPath = fromDriveToFolder(playlistPath, trackPath);
          }
          else
          {
            _status = PlaylistEntryStatus.Missing;
          }
        }
        else
        {
          _status = PlaylistEntryStatus.Missing;
        }
      }
      else
      {
        _status = PlaylistEntryStatus.Missing;
      }
    }
  }

  /**
   * Converts a path relative to the drive of the playlist, to a path relative to the folder of the playlist.
   *
   * @param playlistPath Absolute path of the playlist
   */
  static Path fromDriveToFolder(Path playlistPath, Path trackPath)
  {
    return playlistPath.getParent().relativize(playlistPath.getRoot().resolve(trackPath));
  }

  private static Path parsePath(String source)
  {
    if (!FileUri.isFileUri(source))
    {
      return convertPath(PathSanitizer.makePath(source));
    }
    final String uriPath = FileUri.toPath(source);
    if (!isWindows)
    {
      // A backslash is part of a name here, where it is a separator in a path of a playlist
      final Path path = Path.of(uriPath);
      if (path.getFileName() != null)
      {
        return path;
      }
    }
    return convertPath(PathSanitizer.makePath(uriPath));
  }

  /**
   * Updates the media with the location to write to the playlist.
   *
   * @param playlistDirectory Absolute path of the directory of the playlist, may be null
   * @param format            Format the playlist is written in
   * @param sameFormat        False if the playlist is converted to another format
   */
  void syncMedia(Path playlistDirectory, PlaylistFormat format, boolean sameFormat)
  {
    // These formats have no notation for a path
    final boolean uriOnly = format == PlaylistFormat.rss || format == PlaylistFormat.atom;
    this.uriNotation = uriOnly || (this.uriNotation && sameFormat);

    final String source = this.media.getSource().toString();
    if (this.uriNotation && FileUri.isFileUri(source) && (!uriOnly || FileUri.isValidAbsoluteUri(source))
      && isTrackPath(parsePath(source), playlistDirectory))
    {
      // Keep the URI as it was written in the playlist
      return;
    }
    Path path = this.trackPath;
    // A backslash in a path is read as a separator, so on other systems than Windows such a name needs a URI
    final boolean needsUri = uriOnly || !isWindows && path.toString().indexOf('\\') >= 0;
    if (needsUri && !path.isAbsolute() && playlistDirectory != null)
    {
      path = playlistDirectory.resolve(path).normalize();
    }
    if ((this.uriNotation || needsUri) && path.isAbsolute())
    {
      this.media.getSource().setURI(URI.create(path.toUri().toASCIIString()));
    }
    else
    {
      this.media.getSource().setURL(path.toString());
    }
  }

  /**
   * Tells if the given path, as read from the playlist, is the current path of this track.
   * That may have been made absolute, a relative path with the directory of the playlist.
   * On Windows a path like "/music/a.mp3" has no drive, it gets the drive of the playlist.
   */
  private boolean isTrackPath(Path path, Path playlistDirectory)
  {
    return this.trackPath.equals(path)
      || playlistDirectory != null && this.trackPath.equals(playlistDirectory.resolve(path));
  }

  private static Path convertPath(Path path)
  {
    String pathAsString = path.toString();
    if (isWindows)
    {
      if (pathAsString.startsWith("/") || pathAsString.startsWith("../") || pathAsString.startsWith("./"))
      {
        pathAsString = pathAsString.replace("/", "\\");
      }
    }
    else
    {
      if (pathAsString.startsWith("\\") || pathAsString.startsWith("..\\") || pathAsString.startsWith(".\\"))
      {
        pathAsString = pathAsString.replace("\\", "/");
      }
    }
    return Path.of(pathAsString);
  }

  /**
   * Update the filename portion of the track path
   *
   * @param filename New filename to assign
   */
  public void setFileName(String filename)
  {
    this.trackPath = this.trackPath.resolveSibling(filename);
    this.recheckFoundStatus();
  }

  /**
   * Todo: rename to resolved path
   *
   * @return Resolved path, relative to playlist folder
   */
  public Path getAbsolutePath()
  {
    return this.trackPath.isAbsolute() ? this.trackPath : this.playlistPath.getParent().resolve(this.trackPath).normalize();
  }

  private boolean skipExistsCheck()
  {
    return isFound() || FileUtils.isInAnyDirectory(this.getTrackFolder(), NonExistentDirectories, false);
  }


  /**
   * Searches the media library for a file with the file name of this entry, and points this entry to it.
   *
   * @return True if an existing file with this file name was found
   */
  public boolean findNewLocation(MediaFileIndex index, boolean caseInsensitiveExactMatching, boolean useRelativePath)
  {
    String trimmedFileName = this.getTrackFileName().trim();
    boolean caseSensitiveMatching = !isWindows && !caseInsensitiveExactMatching;
    String fileSearchResult = index.find(trimmedFileName, caseSensitiveMatching);
    // The media library may be outdated, do not replace the location by another one which does not exist
    if (fileSearchResult != null && Files.exists(Path.of(fileSearchResult)))
    {
      this.trackPath = Path.of(fileSearchResult);
      if (useRelativePath)
      {
        this.trackPath = FileUtils.getRelativePath(this.trackPath, this.playlistPath);
      }
      this.recheckFoundStatus();
      _isFixed = _status == PlaylistEntryStatus.Found;
      return true;
    }
    return false;
  }

  public boolean updatePathToMediaLibraryIfFoundOutside(IMediaLibrary dirLists, MediaFileIndex index, boolean caseInsensitiveExactMatching, boolean useRelativePath)
  {
    if (_status == PlaylistEntryStatus.Found && !this.isInMediaLibrary(dirLists, index))
    {
      return findNewLocation(index, caseInsensitiveExactMatching, useRelativePath);
    }
    return false;
  }

  private boolean isInMediaLibrary(IMediaLibrary mediaLibrary, MediaFileIndex index)
  {
    // The media library has absolute paths, the path of the track may be relative to the playlist
    final String path = this.getAbsolutePath().toString();
    return FileUtils.isInAnyDirectory(path, mediaLibrary.getMediaDirectories(), isWindows)
      // The files may be listed with a UNC path, while the media directory is on a mapped drive
      || index.contains(path, !isWindows);
  }

  public Path getTrackPath()
  {
    return this.trackPath;
  }

  public void setTrackPath(Path trackPath)
  {
    this.trackPath = trackPath;
  }

  public Path getPlaylistPath()
  {
    return this.playlistPath;
  }

  public void update(Path track)
  {
    this.trackPath = track;
    Content content = new Content(track.toString());
    this.media.setSource(content);
  }

  @Override
  protected boolean exists()
  {
    return Files.exists(this.getAbsolutePath());
  }

  @Override
  protected void copyTo(PlaylistEntry target)
  {
    super.copyTo(target);
    if (target instanceof FilePlaylistEntry)
    {
      FilePlaylistEntry filePlaylistEntry = (FilePlaylistEntry) target;
      filePlaylistEntry.trackPath = this.trackPath;
      filePlaylistEntry.playlistPath = this.playlistPath;
      filePlaylistEntry.uriNotation = this.uriNotation;
    }
  }

  @Override
  public FilePlaylistEntry clone()
  {
    FilePlaylistEntry clone = new FilePlaylistEntry(this.playlist, this.media);
    this.copyTo(clone);
    return clone;
  }

  @Override
  public void recheckFoundStatus()
  {
    _status = this.exists() ? PlaylistEntryStatus.Found : PlaylistEntryStatus.Missing;
  }

  @Override
  public String getTrackFolder()
  {
    Path parent = this.trackPath.getParent();
    return parent == null ? "" : parent.toString();
  }

  @Override
  public String getTrackFileName()
  {
    return this.trackPath.getFileName().toString();
  }

  @Override
  public boolean isURL()
  {
    return false;
  }

  @Override
  public boolean isRelative()
  {
    return !this.trackPath.isAbsolute();
  }

  @Override
  public boolean equals(Object other)
  {
    return other instanceof FilePlaylistEntry &&
      this.getIdentity().equals(((FilePlaylistEntry) other).getIdentity());
  }

  @Override
  public int hashCode()
  {
    return this.getIdentity().hashCode();
  }

  /**
   * The same for each notation of the path of a file.
   */
  private Path getIdentity()
  {
    return this.getAbsolutePath().toAbsolutePath().normalize();
  }
}

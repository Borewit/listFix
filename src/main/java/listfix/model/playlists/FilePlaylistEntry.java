package listfix.model.playlists;

import io.github.borewit.lizzy.content.Content;
import io.github.borewit.lizzy.playlist.Media;
import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.config.IMediaLibrary;
import listfix.io.FileUtils;
import listfix.model.enums.PlaylistEntryStatus;
import listfix.util.ArrayFunctions;
import listfix.util.FileUri;
import listfix.util.OperatingSystem;
import listfix.util.PathSanitizer;

import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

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

          Path reconstructedTrackPath = playlistPath.getRoot().resolve(trackPath);

          Files.exists(reconstructedTrackPath);

          if (Files.exists(reconstructedTrackPath))
          {
            _status = PlaylistEntryStatus.Found;
            this.trackPath = playlistPath.relativize(reconstructedTrackPath);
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
    this.trackPath = this.trackPath.getParent().resolve(filename);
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
    String[] emptyPaths = new String[NonExistentDirectories.size()];
    NonExistentDirectories.toArray(emptyPaths);
    return isFound() || ArrayFunctions.containsStringPrefixingAnotherString(emptyPaths, this.getTrackFolder(), false);
  }


  public boolean findNewLocationFromFileList(Collection<String> fileList, boolean caseInsensitiveExactMatching, boolean useRelativePath)
  {
    String fileSearchResult = null;
    String trimmedFileName = this.getTrackFileName().trim();
    boolean caseSensitiveMatching = !isWindows && !caseInsensitiveExactMatching;
    String candidateFileName;
    for (String file : fileList)
    {
      // Get the filename from the media library entry that we're looking at so we can compare it directly to the filename we're searching for.
      candidateFileName = Path.of(file).getFileName().toString();

      if (caseSensitiveMatching ? candidateFileName.equals(trimmedFileName) : candidateFileName.equalsIgnoreCase(trimmedFileName))
      {
        fileSearchResult = file;
        break;
      }
    }
    if (fileSearchResult != null)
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

  public boolean updatePathToMediaLibraryIfFoundOutside(IMediaLibrary dirLists, boolean caseInsensitiveExactMatching, boolean useRelativePath)
  {
    if (_status == PlaylistEntryStatus.Found && !ArrayFunctions.containsStringPrefixingAnotherString(dirLists.getMediaDirectories(), this.getTrackFolder(), FilePlaylistEntry.isWindows))
    {
      return findNewLocationFromFileList(dirLists.getNestedMediaFiles(), caseInsensitiveExactMatching, useRelativePath);
    }
    return false;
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
      this.getAbsolutePath().equals(((FilePlaylistEntry) other).getAbsolutePath());
  }

  @Override
  public int hashCode()
  {
    return this.trackPath.hashCode();
  }
}

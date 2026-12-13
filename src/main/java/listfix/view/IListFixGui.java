package listfix.view;

import io.github.borewit.lizzy.playlist.PlaylistFormat;
import listfix.config.IApplicationConfiguration;
import listfix.model.playlists.Playlist;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;

public interface IListFixGui
{
  void openPlaylist(Path playlistFile);

  void openNewTabForPlaylist(Playlist playlist);

  void openFileListDrop(List<File> droppedFiles);

  void openPathListDrop(List<Path> droppedFiles);

  /**
   * Add playlist folder to playlist configuration
   * @param folder Folder to add
   */
  void addPlaylistFolder(File folder);

  /**
   * Saves the playlist. If it does not fit in its text encoding, the user is offered to save it as M3U8.
   *
   * @return False if the playlist has not been saved, because the user declined that
   */
  boolean savePlaylist(Playlist playlist) throws InterruptedException, IOException, ExecutionException;

  boolean savePlaylist(Playlist playlist, File saveAsPath, PlaylistFormat format) throws InterruptedException, IOException, ExecutionException;

  boolean showPlaylistSaveAsDialog(Playlist list);

  IApplicationConfiguration getApplicationConfiguration();
}

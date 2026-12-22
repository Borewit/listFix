package listfix.view.support;

import listfix.io.FileDeleter;
import listfix.io.playlists.LizzyPlaylistUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Tells exactly what is going to be deleted, or why it is not.
 */
public final class DeleteQuestion
{
  private DeleteQuestion()
  {
  }

  /**
   * listFix() does not delete music or video, so it refuses to delete a folder which contains any.
   *
   * @param paths Playlists and folders to delete
   * @return The message why nothing is deleted, or empty if deleting is allowed
   * @throws IOException if a folder cannot be read, so it is unknown what would be deleted
   */
  public static Optional<String> refusal(List<Path> paths) throws IOException
  {
    final List<Path> foldersWithMedia = new ArrayList<>();
    long mediaFiles = 0;
    for (Path folder : folders(paths))
    {
      final long count = FileDeleter.findFiles(folder).stream().filter(FileDeleter::isMedia).count();
      if (count > 0)
      {
        foldersWithMedia.add(folder);
        mediaFiles += count;
      }
    }
    if (foldersWithMedia.isEmpty())
    {
      return Optional.empty();
    }
    final boolean single = foldersWithMedia.size() == 1;
    return Optional.of("Cannot delete " + describe(foldersWithMedia, "folder") + ", as " + (single ? "it contains " : "they contain ")
      + count(mediaFiles, "music or video file") + "."
      + "\n\nlistFix() only deletes playlists, and folders without music or video. Nothing has been deleted."
      + "\n\nTo delete " + (single ? "this folder" : "these folders") + ", use a file manager, like Windows Explorer.");
  }

  /**
   * @param paths Playlists and folders to delete
   * @throws IOException if a folder cannot be read, so it is unknown what would be deleted
   */
  public static String make(List<Path> paths) throws IOException
  {
    final List<Path> folders = folders(paths);
    final List<Path> playlists = paths.stream().filter(path -> !folders.contains(path)).collect(Collectors.toList());

    final List<String> parts = new ArrayList<>();
    if (!playlists.isEmpty())
    {
      parts.add(describe(playlists, "playlist"));
    }
    if (!folders.isEmpty())
    {
      parts.add(describe(folders, "folder"));
    }
    final StringBuilder question = new StringBuilder("Are you sure you want to delete " + String.join(" and ", parts) + "?");

    if (!folders.isEmpty())
    {
      final List<Path> files = new ArrayList<>();
      for (Path folder : folders)
      {
        files.addAll(FileDeleter.findFiles(folder));
      }
      final long others = files.stream().filter(file -> !LizzyPlaylistUtil.isPlaylist(file)).count();
      question.append("\n\nEverything in ").append(folders.size() == 1 ? "this folder" : "these folders").append(" is deleted: ")
        .append(count(files.size() - others, "playlist")).append(", and ").append(count(others, "other file")).append(".");
    }

    question.append("\n\nThis cannot be undone.");
    return question.toString();
  }

  private static List<Path> folders(List<Path> paths)
  {
    return paths.stream().filter(Files::isDirectory).collect(Collectors.toList());
  }

  private static String describe(List<Path> paths, String type)
  {
    return paths.size() == 1
      ? String.format("the %s \"%s\"", type, paths.get(0).getFileName())
      : count(paths.size(), type);
  }

  private static String count(long number, String type)
  {
    return number + " " + type + (number == 1 ? "" : "s");
  }
}

package listfix.view.support;

import listfix.io.FileDeleter;
import listfix.io.playlists.LizzyPlaylistUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tells exactly what is going to be deleted.
 */
public final class DeleteQuestion
{
  private DeleteQuestion()
  {
  }

  /**
   * @param paths          Playlists and folders to delete
   * @param usesRecycleBin True if these are moved to the recycle bin
   * @throws IOException if a folder cannot be read, so it is unknown what would be deleted
   */
  public static String make(List<Path> paths, boolean usesRecycleBin) throws IOException
  {
    final List<Path> folders = paths.stream().filter(Files::isDirectory).collect(Collectors.toList());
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

    question.append("\n\n").append(usesRecycleBin
      ? "It is moved to the recycle bin, if the drive has one."
      : "This cannot be undone.");
    return question.toString();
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

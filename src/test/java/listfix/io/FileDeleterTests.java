package listfix.io;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class FileDeleterTests
{
  @TempDir
  Path tempDir;

  private Path folder;
  private Path playlist;

  /**
   * The access control list of the unreadable folder before listing was denied, on Windows.
   */
  private List<AclEntry> readableAcl;

  @BeforeEach
  public void createFolder() throws IOException
  {
    this.folder = Files.createDirectory(tempDir.resolve("Playlists"));
    this.playlist = Files.createFile(folder.resolve("test.m3u8"));
    Files.createFile(Files.createDirectories(folder.resolve("Sub").resolve("Deeper")).resolve("song.mp3"));
  }

  @AfterEach
  public void makeReadableForCleanup() throws IOException
  {
    Path unreadable = folder.resolve("Unreadable");
    if (!Files.exists(unreadable, LinkOption.NOFOLLOW_LINKS))
    {
      return;
    }
    if (this.readableAcl != null)
    {
      Files.getFileAttributeView(unreadable, AclFileAttributeView.class).setAcl(this.readableAcl);
    }
    else
    {
      Files.setPosixFilePermissions(unreadable, PosixFilePermissions.fromString("rwx------"));
    }
  }

  @Test
  public void deletesFolderWithSubfoldersCompletely() throws IOException
  {
    FileDeleter.delete(folder);

    assertFalse(Files.exists(folder));
    assertTrue(Files.exists(tempDir));
  }

  @Test
  public void deletesOnlyTheGivenFile() throws IOException
  {
    FileDeleter.delete(playlist);

    assertFalse(Files.exists(playlist));
    assertTrue(Files.exists(folder.resolve("Sub").resolve("Deeper").resolve("song.mp3")));
  }

  @Test
  public void throwsIfNotFound()
  {
    assertThrows(NoSuchFileException.class, () -> FileDeleter.delete(tempDir.resolve("missing.m3u8")));
  }

  @Test
  public void musicAndVideoAreMediaButPlaylistsAreNot()
  {
    assertTrue(FileDeleter.isMedia(Path.of("song.MP3")));
    assertTrue(FileDeleter.isMedia(Path.of("clip.mp4")));
    assertFalse(FileDeleter.isMedia(Path.of("list.m3u8")));
    assertFalse(FileDeleter.isMedia(Path.of("list.asx")));
    assertFalse(FileDeleter.isMedia(Path.of("cover.jpg")));
  }

  @Test
  public void videoFormatsOutsideThePlaybackListAreMedia()
  {
    assertTrue(FileDeleter.isMedia(Path.of("movie.mkv")));
    assertTrue(FileDeleter.isMedia(Path.of("clip.MOV")));
    assertTrue(FileDeleter.isMedia(Path.of("recording.m2ts")));
  }

  @Test
  public void recognizesMediaInTurkishLocale()
  {
    Locale original = Locale.getDefault();
    Locale.setDefault(Locale.forLanguageTag("tr-TR"));
    try
    {
      // In Turkish, "I".toLowerCase() is a dotless i
      assertTrue(FileDeleter.isMedia(Path.of("clip.AVI")));
      assertTrue(FileDeleter.isMedia(Path.of("tune.MID")));
      assertTrue(FileDeleter.isMedia(Path.of("movie.MKV")));
    }
    finally
    {
      Locale.setDefault(original);
    }
  }

  @Test
  public void skipsWhatIsInsideASelectedFolder()
  {
    Path other = tempDir.resolve("Playlists 2.m3u8");

    assertEquals(List.of(folder, other), FileDeleter.withoutNested(List.of(folder, playlist, other)));
  }

  @Test
  public void findsLinkToFolderWithoutItsContents() throws IOException
  {
    Path target = Files.createDirectory(tempDir.resolve("Music"));
    Files.createFile(target.resolve("other.mp3"));
    Path link = folder.resolve("Link");
    try
    {
      Files.createSymbolicLink(link, target);
    }
    catch (IOException | UnsupportedOperationException e)
    {
      assumeTrue(false, "Not allowed to create a symbolic link");
    }

    assertEquals(Set.of(playlist, folder.resolve("Sub").resolve("Deeper").resolve("song.mp3"), link),
      Set.copyOf(FileDeleter.findFiles(folder)));
  }

  @Test
  public void doesNotGoIntoAJunctionWhenDeleting() throws IOException
  {
    Path junction = createStandInForJunction();

    List<Path> items = FileUtils.listForDelete(folder, junction::equals);

    assertTrue(items.contains(junction), "The junction itself is deleted");
    assertFalse(items.contains(junction.resolve("outside.mp3")), "Not what it points to");
    assertTrue(items.indexOf(junction) < items.indexOf(folder), "Contents before the folder");
    assertEquals(folder, items.get(items.size() - 1));
  }

  @Test
  public void deletesOnlyTheJunctionIfThatIsSelected() throws IOException
  {
    Path junction = createStandInForJunction();

    assertEquals(List.of(junction), FileUtils.listForDelete(junction, junction::equals));
  }

  @Test
  public void countsAJunctionAsOneFile() throws IOException
  {
    Path junction = createStandInForJunction();

    assertEquals(Set.of(playlist, folder.resolve("Sub").resolve("Deeper").resolve("song.mp3"), junction),
      Set.copyOf(FileUtils.findFiles(folder, junction::equals)));
  }

  @Test
  public void anOrdinaryFolderIsNotAWindowsLink()
  {
    assertFalse(FileUtils.isWindowsLink(folder));
  }

  @Test
  public void aLinkNamedLikeMusicIsNotMusic()
  {
    Path link = folder.resolve("Album.mp3");

    assertFalse(FileDeleter.isMedia(link, link::equals));
    assertTrue(FileDeleter.isMedia(folder.resolve("song.mp3"), link::equals));
  }

  @Test
  public void listsAJunctionWhichCannotBeRead() throws IOException
  {
    Path junction = createUnreadableFolder();

    assertTrue(FileUtils.listForDelete(folder, junction::equals).contains(junction));
    assertTrue(FileUtils.findFiles(folder, junction::equals).contains(junction));
  }

  @Test
  public void stopsAtAnOrdinaryFolderWhichCannotBeRead() throws IOException
  {
    createUnreadableFolder();

    assertThrows(AccessDeniedException.class, () -> FileUtils.listForDelete(folder, path -> false));
  }

  @Test
  @EnabledOnOs(OS.WINDOWS)
  public void deletesARealJunctionButNotWhatItPointsTo() throws IOException, InterruptedException
  {
    Path target = Files.createDirectory(tempDir.resolve("Target"));
    Path outside = Files.createFile(target.resolve("outside.mp3"));
    Path junction = createJunction(folder.resolve("Link"), target);

    assertTrue(FileUtils.isWindowsLink(junction));
    assertFalse(FileUtils.isWindowsLink(target), "The folder it points to is not a link");
    assertEquals(Set.of(playlist, folder.resolve("Sub").resolve("Deeper").resolve("song.mp3"), junction),
      Set.copyOf(FileDeleter.findFiles(folder)));

    FileDeleter.delete(folder);

    assertFalse(Files.exists(folder));
    assertTrue(Files.exists(outside), "What the junction points to is kept");
  }

  @Test
  @EnabledOnOs(OS.WINDOWS)
  public void deletesASelectedRealJunctionButNotWhatItPointsTo() throws IOException, InterruptedException
  {
    Path target = Files.createDirectory(tempDir.resolve("Target"));
    Path outside = Files.createFile(target.resolve("outside.mp3"));
    Path junction = createJunction(folder.resolve("Link"), target);

    FileDeleter.delete(junction);

    assertFalse(Files.exists(junction, LinkOption.NOFOLLOW_LINKS));
    assertTrue(Files.exists(outside), "What the junction points to is kept");
    assertTrue(Files.exists(playlist), "The folder with the junction is kept");
  }

  @Test
  @EnabledOnOs(OS.WINDOWS)
  public void deletesARealJunctionToAFolderWhichIsGone() throws IOException, InterruptedException
  {
    Path target = Files.createDirectory(tempDir.resolve("Target"));
    Path junction = createJunction(folder.resolve("Broken"), target);
    Files.delete(target);

    assertTrue(FileUtils.isWindowsLink(junction));

    FileDeleter.delete(folder);

    assertFalse(Files.exists(folder));
  }

  private static Path createJunction(Path junction, Path target) throws IOException, InterruptedException
  {
    Process process = new ProcessBuilder("cmd", "/c", "mklink", "/J", junction.toString(), target.toString())
      .redirectErrorStream(true)
      .start();
    String output = new String(process.getInputStream().readAllBytes());
    assertEquals(0, process.waitFor(), output);
    return junction;
  }

  /**
   * Like a junction to a folder which does not exist anymore, this folder cannot be listed.
   */
  private Path createUnreadableFolder() throws IOException
  {
    Set<String> views = FileSystems.getDefault().supportedFileAttributeViews();
    assumeTrue(views.contains("posix") || views.contains("acl"), "Cannot deny reading a folder on this file system");
    Path unreadable = Files.createDirectory(folder.resolve("Unreadable"));
    if (views.contains("posix"))
    {
      Files.setPosixFilePermissions(unreadable, Set.of());
    }
    else
    {
      denyListing(unreadable);
    }
    assumeTrue(!Files.isReadable(unreadable), "Running with rights to read anything");
    return unreadable;
  }

  /**
   * Windows has no POSIX permissions: put an entry in front of the access control list,
   * which denies the current user to list the folder.
   */
  private void denyListing(Path unreadable) throws IOException
  {
    AclFileAttributeView view = Files.getFileAttributeView(unreadable, AclFileAttributeView.class);
    UserPrincipal user = unreadable.getFileSystem().getUserPrincipalLookupService()
      .lookupPrincipalByName(System.getProperty("user.name"));
    this.readableAcl = view.getAcl();
    List<AclEntry> acl = new ArrayList<>();
    acl.add(AclEntry.newBuilder()
      .setType(AclEntryType.DENY)
      .setPrincipal(user)
      .setPermissions(AclEntryPermission.LIST_DIRECTORY)
      .build());
    acl.addAll(this.readableAcl);
    view.setAcl(acl);
  }

  /**
   * Linux has no junctions, so the tests treat this ordinary folder as one.
   */
  private Path createStandInForJunction() throws IOException
  {
    Path junction = Files.createDirectory(folder.resolve("Junction"));
    Files.createFile(junction.resolve("outside.mp3"));
    return junction;
  }
}

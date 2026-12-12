package listfix.config;

import listfix.exceptions.MediaDirNotFoundException;
import listfix.json.JsonMediaLibrary;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class MediaLibraryConfigurationTests
{
  @Test
  public void normalizeFileSetToUNC()
  {

    Set<String> fileList = new TreeSet<>();
    fileList.add("\\\\DiskStation\\music\\Album\\track01.mp3");
    fileList.add("\\\\DiskStation\\music\\Album\\track02.mp3");
    fileList.add("\\\\DiskStation\\music\\Album\\track03.mp3");
    // fileList.add("M:\\Album\\track04.mp3");
    int originalLength = fileList.size();

    MediaLibraryConfiguration.normalizeFileSetToUNC(fileList);
    assertEquals(originalLength, fileList.size(), "Should not remove any files from Set");
    String[] files = fileList.toArray(new String[0]);
    assertAll("String",
      () -> assertEquals("\\\\DiskStation\\music\\Album\\track01.mp3", files[0]),
      () -> assertEquals("\\\\DiskStation\\music\\Album\\track02.mp3", files[1]),
      () -> assertEquals("\\\\DiskStation\\music\\Album\\track03.mp3", files[2])
      // () -> assertEquals( "\\\\DiskStation\\music\\Album\\track04.mp3", files[3])
    );
  }

  @Test
  public void removeMediaDirKeepsSiblingWithTheSameNamePrefix() throws MediaDirNotFoundException
  {
    // Keep the configuration in memory, to avoid touching the user's media library on disk
    MediaLibraryConfiguration configuration = new MediaLibraryConfiguration()
    {
      @Override
      public void write()
      {
      }
    };
    configuration.initPojo();
    JsonMediaLibrary library = configuration.getConfig();
    library.getMediaDirectories().addAll(List.of("C:\\Music", "C:\\Music2"));
    library.getNestedDirectories().addAll(List.of("C:\\Music", "C:\\Music\\Album", "C:\\Music2", "C:\\Music2\\Album"));
    library.getNestedMediaFiles().addAll(List.of("C:\\Music\\Album\\track.mp3", "C:\\Music2\\Album\\track.mp3"));

    configuration.removeMediaDir("C:\\Music");

    assertEquals(Set.of("C:\\Music2"), library.getMediaDirectories());
    assertEquals(Set.of("C:\\Music2", "C:\\Music2\\Album"), library.getNestedDirectories());
    assertEquals(Set.of("C:\\Music2\\Album\\track.mp3"), library.getNestedMediaFiles());
  }
}

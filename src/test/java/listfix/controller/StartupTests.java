package listfix.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loads the configuration like the application does when it starts.
 * The controller is a singleton which reads the home directory of the user, so this runs in a Java process with another one.
 */
public class StartupTests
{
  @TempDir
  Path home;

  public static final class Main
  {
    private Main()
    {
    }

    public static void main(String[] args) throws Exception
    {
      final ListFixController controller = ListFixController.getInstance();
      // Writes the configuration as it has been loaded
      controller.getMediaLibraryConfiguration().write();
      System.out.println("reminder=" + controller.getShowMediaDirWindow());
    }
  }

  @Test
  public void keepsMediaDirectoryWhichIsNotAvailable() throws IOException, InterruptedException
  {
    Path dataDir = Files.createDirectory(this.home.resolve(".listFix()"));
    Path configuration = Files.writeString(dataDir.resolve("mediaLibrary.json"), "{\"directories\": [\"/not connected\"],"
      + " \"nestedDirectories\": [\"/not connected\"], \"nestedMediaFiles\": [\"/not connected/track01.mp3\"]}");
    Path output = this.home.resolve("output.txt");

    Process process = new ProcessBuilder(
      Path.of(System.getProperty("java.home"), "bin", "java").toString(),
      "-Duser.home=" + this.home, "-cp", System.getProperty("java.class.path") + File.pathSeparator + System.getProperty("jdk.module.path", ""),
      Main.class.getName())
      .redirectErrorStream(true).redirectOutput(output.toFile()).start();
    assertTrue(process.waitFor(60, TimeUnit.SECONDS));

    String log = Files.readString(output, StandardCharsets.UTF_8);
    assertEquals(0, process.exitValue(), log);
    assertTrue(log.contains("reminder=false"), log);
    String saved = Files.readString(configuration);
    assertTrue(saved.contains("\"directories\" : [ \"/not connected\" ]"), saved);
    assertTrue(saved.contains("/not connected/track01.mp3"), saved);
  }
}

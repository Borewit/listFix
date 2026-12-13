package listfix.model.playlists;

import listfix.comparators.MatchedPlaylistEntryComparator;
import listfix.io.IPlaylistOptions;
import listfix.util.FileNameTokenizer;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ClosestMatchIndexTests
{
  private static final IPlaylistOptions options = PlaylistClosestMatchTests.playlistOptions;

  private static final String[] WORDS = {
    "love", "the", "night", "Blue", "sky", "of", "Dancing", "rain", "my", "heart", "Summer", "road", "home", "fire", "x", "II",
    "live", "remix", "feat", "Don't", "stop", "01", "02", "03", "10", "moon", "River", "gold", "time", "again"};

  private static final String[] SEPARATORS = {" ", " - ", "_", ".", ""};

  private static final String[] EXTENSIONS = {".mp3", ".flac", ".opus", ""};

  /**
   * Generates file names from a small vocabulary, so the names have many tokens in common and scores are often equal.
   */
  private static String generateFileName(Random random)
  {
    StringBuilder name = new StringBuilder();
    int wordCount = 1 + random.nextInt(6);
    for (int i = 0; i < wordCount; i++)
    {
      if (i > 0)
      {
        name.append(SEPARATORS[random.nextInt(SEPARATORS.length)]);
      }
      name.append(WORDS[random.nextInt(WORDS.length)]);
    }
    return name.append(EXTENSIONS[random.nextInt(EXTENSIONS.length)]).toString();
  }

  private static List<String> generateMediaLibrary(Random random, int size)
  {
    List<String> mediaFiles = new ArrayList<>(size);
    for (int i = 0; i < size; i++)
    {
      mediaFiles.add("music" + File.separator + "Album " + random.nextInt(50) + File.separator + generateFileName(random));
    }
    return mediaFiles;
  }

  private static String normalize(String fileName)
  {
    return Pattern.compile("(([a-z])([A-Z]))").matcher(Pattern.compile("'").matcher(fileName).replaceAll("")).replaceAll("$2 $3").toLowerCase();
  }

  /**
   * The search as it was done before the index was introduced: score every media file, in the order of the media library.
   */
  private static List<PotentialPlaylistEntryMatch> searchWholeMediaLibrary(String fileName, List<String> mediaFiles)
  {
    List<PotentialPlaylistEntryMatch> matches = new ArrayList<>();
    String entryName = normalize(fileName);
    int max = options.getMaxClosestResults();
    for (String mediaFilePath : mediaFiles)
    {
      File mediaFile = new File(mediaFilePath);
      int score = new FileNameTokenizer(options).score(entryName, normalize(mediaFile.getName()));
      if (score > 0)
      {
        if (matches.size() < max)
        {
          matches.add(new PotentialPlaylistEntryMatch(mediaFile.toPath(), score));
        }
        else if (matches.get(max - 1).getScore() < score)
        {
          matches.set(max - 1, new PotentialPlaylistEntryMatch(mediaFile.toPath(), score));
        }
        matches.sort(new MatchedPlaylistEntryComparator());
      }
    }
    return matches;
  }

  private static List<String> describe(List<PotentialPlaylistEntryMatch> matches)
  {
    return matches.stream().map(match -> match.getScore() + ": " + match.getTrack()).collect(Collectors.toList());
  }

  @Test
  public void returnsTheSameMatchesAsSearchingTheWholeMediaLibrary()
  {
    Random random = new Random(351);
    List<String> mediaFiles = generateMediaLibrary(random, 3000);
    ClosestMatchIndex index = new ClosestMatchIndex(mediaFiles, options);

    int entriesWithMatches = 0;
    for (int i = 0; i < 300; i++)
    {
      String fileName = generateFileName(random);
      List<String> expected = describe(searchWholeMediaLibrary(fileName, mediaFiles));
      assertEquals(expected, describe(index.findClosestMatches(fileName)), "Matches for " + fileName);
      if (!expected.isEmpty())
      {
        entriesWithMatches++;
      }
    }
    assertTrue(entriesWithMatches > 200, "The generated names should have matches, to make this a meaningful test");
  }

  @Test
  public void ordersMatchesByDescendingScore()
  {
    List<String> mediaFiles = List.of(
      "music" + File.separator + "Blue Moon.mp3",
      "music" + File.separator + "Blue Moon River.mp3",
      "music" + File.separator + "Something else.mp3");
    ClosestMatchIndex index = new ClosestMatchIndex(mediaFiles, options);

    List<String> names = index.findClosestMatches("blue_moon_river.flac").stream()
      .map(match -> match.getTrack().getFileName().toString()).collect(Collectors.toList());

    assertEquals(List.of("Blue Moon River.mp3", "Blue Moon.mp3"), names);
  }

  @Test
  public void limitsTheNumberOfMatches()
  {
    List<String> mediaFiles = new ArrayList<>();
    for (int i = 0; i < 100; i++)
    {
      mediaFiles.add("music" + File.separator + "song " + i + ".mp3");
    }
    ClosestMatchIndex index = new ClosestMatchIndex(mediaFiles, options);

    assertEquals(options.getMaxClosestResults(), index.findClosestMatches("song.mp3").size());
  }

  @Test
  public void findsNothingWithoutACommonToken()
  {
    ClosestMatchIndex index = new ClosestMatchIndex(List.of("music" + File.separator + "Blue Moon.mp3"), options);

    assertTrue(index.findClosestMatches("Red Sun.mp3").isEmpty());
    assertTrue(index.findClosestMatches("the.mp3").isEmpty(), "An ignored word is not a token");
    assertTrue(new ClosestMatchIndex(List.of(), options).findClosestMatches("Blue Moon.mp3").isEmpty(), "Empty media library");
    assertFalse(index.findClosestMatches("BlueSky.mp3").isEmpty(), "Camel case is split into tokens");
  }
}

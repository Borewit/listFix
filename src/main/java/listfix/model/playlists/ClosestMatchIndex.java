package listfix.model.playlists;

import listfix.comparators.MatchedPlaylistEntryComparator;
import listfix.io.IPlaylistOptions;
import listfix.util.FileNameTokenizer;

import java.io.File;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Finds the media files of the media library with a file name similar to a given file name.
 * <p>
 * The file names of the media library are split into tokens once, when the index is built.
 * A media file can only be a match if it shares a token with the file name searched for,
 * so a search only scores the media files listed for one of its tokens, instead of the whole media library.
 * <p>
 * An index does not change after it has been built, and can be used by multiple threads.
 */
public final class ClosestMatchIndex
{
  private static final Pattern APOS_PATTERN = Pattern.compile("'");
  private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("(([a-z])([A-Z]))");
  private static final String[] NO_TOKENS = new String[0];
  private static final MatchedPlaylistEntryComparator matchComparator = new MatchedPlaylistEntryComparator();

  private final FileNameTokenizer tokenizer;
  private final int maxClosestResults;

  /**
   * Paths of the media files, in the order of the media library.
   */
  private final String[] mediaFiles;

  /**
   * Tokens of the file name, for each media file.
   */
  private final String[][] mediaFileTokens;

  /**
   * Maps a token to the media files which have that token in their file name, in the order of the media library.
   */
  private final Map<String, int[]> mediaFilesByToken;

  /**
   * @param mediaFiles      Paths of the media files in the media library
   * @param playlistOptions Options, which provide the words to ignore and the maximum number of matches
   */
  public ClosestMatchIndex(Collection<String> mediaFiles, IPlaylistOptions playlistOptions)
  {
    this.tokenizer = new FileNameTokenizer(playlistOptions);
    this.maxClosestResults = playlistOptions.getMaxClosestResults();
    this.mediaFiles = mediaFiles.toArray(new String[0]);
    this.mediaFileTokens = new String[this.mediaFiles.length][];

    final Map<String, String> uniqueTokens = new HashMap<>();
    final Map<String, List<Integer>> filesByToken = new HashMap<>();
    for (int fileIndex = 0; fileIndex < this.mediaFiles.length; fileIndex++)
    {
      final List<String> tokens = this.tokenizer.tokenize(normalize(new File(this.mediaFiles[fileIndex]).getName()));
      final String[] fileTokens = tokens.isEmpty() ? NO_TOKENS : new String[tokens.size()];
      for (int i = 0; i < fileTokens.length; i++)
      {
        // The same tokens occur in many file names, keep a single instance of each
        final String token = uniqueTokens.computeIfAbsent(tokens.get(i), key -> key);
        fileTokens[i] = token;
        final List<Integer> files = filesByToken.computeIfAbsent(token, key -> new ArrayList<>());
        if (files.isEmpty() || files.get(files.size() - 1) != fileIndex)
        {
          files.add(fileIndex);
        }
      }
      this.mediaFileTokens[fileIndex] = fileTokens;
    }

    this.mediaFilesByToken = new HashMap<>(filesByToken.size() * 2);
    filesByToken.forEach((token, files) -> this.mediaFilesByToken.put(token, files.stream().mapToInt(Integer::intValue).toArray()));
  }

  /**
   * Removes apostrophes and adds spaces between lowercase and capital letters, so the name is tokenized by camel case.
   */
  private static String normalize(String fileName)
  {
    return CAMEL_CASE_PATTERN.matcher(APOS_PATTERN.matcher(fileName).replaceAll("")).replaceAll("$2 $3").toLowerCase();
  }

  /**
   * Finds the media files with a file name similar to the given file name.
   *
   * @param fileName File name to look for, without a folder
   * @return The best matches, ordered by descending score
   */
  public List<PotentialPlaylistEntryMatch> findClosestMatches(String fileName)
  {
    final Map<String, Integer> tokenCounts = FileNameTokenizer.countTokens(this.tokenizer.tokenize(normalize(fileName)));

    // Select the media files sharing at least one token, any other media file has a score of zero
    final BitSet candidates = new BitSet(this.mediaFiles.length);
    for (String token : tokenCounts.keySet())
    {
      final int[] files = this.mediaFilesByToken.get(token);
      if (files != null)
      {
        for (int fileIndex : files)
        {
          candidates.set(fileIndex);
        }
      }
    }

    // Score the candidates in the order of the media library, which decides between matches with an equal score
    final List<PotentialPlaylistEntryMatch> matches = new ArrayList<>();
    for (int fileIndex = candidates.nextSetBit(0); fileIndex >= 0; fileIndex = candidates.nextSetBit(fileIndex + 1))
    {
      final int score = this.tokenizer.score(tokenCounts, this.mediaFileTokens[fileIndex]);
      if (score > 0)
      {
        // Only keep the top X highest-rated matches (default is 20), anything more than that has a good chance of using too much memory
        // on systems w/ huge media libraries, too little RAM, or when fixing excessively large playlists
        if (matches.size() < this.maxClosestResults)
        {
          matches.add(new PotentialPlaylistEntryMatch(new File(this.mediaFiles[fileIndex]).toPath(), score));
          matches.sort(matchComparator);
        }
        else if (matches.get(this.maxClosestResults - 1).getScore() < score)
        {
          matches.set(this.maxClosestResults - 1, new PotentialPlaylistEntryMatch(new File(this.mediaFiles[fileIndex]).toPath(), score));
          matches.sort(matchComparator);
        }
      }
    }
    return matches;
  }
}

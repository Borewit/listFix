package listfix.util;

import listfix.io.IPlaylistOptions;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;


public class FileNameTokenizer
{
  private static final String separators = " .-_[]{},/\\`'~!@#$%^\"&*()+=|:;";
  public List<String> ignoreList = new ArrayList<>();

  public FileNameTokenizer(IPlaylistOptions filePathOptions)
  {
    StringTokenizer tokenMaker = new StringTokenizer(filePathOptions.getIgnoredSmallWords(), " ,;|");
    while (tokenMaker.hasMoreTokens())
    {
      ignoreList.add(tokenMaker.nextToken());
    }
  }

  public int score(String filename1, String filename2)
  {
    return scoreMatchingTokens(splitFileName(filename1), splitFileName(filename2));
  }


  public String removeExtensionFromFileName(String name)
  {
    String result = name;
    int index = name.lastIndexOf(".");
    if (index >= 0)
    {
      result = name.substring(0, index);
    }
    return result;
  }

  public static File changeExtension(File f, String newExtension)
  {
    int i = f.getName().lastIndexOf('.');
    String name = f.getName().substring(0, i);
    return new File(f.getParent(), name + newExtension);
  }

  public String getExtensionFromFileName(String name)
  {
    int ix = name.lastIndexOf('.');
    if (ix >= 0 && ix < name.length() - 1)
      return name.substring(ix + 1);
    else
      return "";
  }

  private List<String> splitFileName(String fileName)
  {
    fileName = removeExtensionFromFileName(fileName);
    StringTokenizer tokenMaker = new StringTokenizer(fileName, separators);
    int tokenCount = tokenMaker.countTokens();
    List<String> result = new ArrayList<>();
    String token = "";
    for (int i = 0; i < tokenCount; i++)
    {
      token = tokenMaker.nextToken();
      if (token.length() > 1 && !ignoreList.contains(token))
      {
        result.add(token);
      }
    }
    return result;
  }

  /**
   * Splits a file name into its tokens, the extension and the ignored words are left out.
   */
  public List<String> tokenize(String fileName)
  {
    return splitFileName(fileName);
  }

  /**
   * Counts how often each token occurs.
   */
  public static Map<String, Integer> countTokens(List<String> tokens)
  {
    Map<String, Integer> counts = new HashMap<>();
    for (String token : tokens)
    {
      counts.merge(token, 1, Integer::sum);
    }
    return counts;
  }

  private int scoreMatchingTokens(List<String> array1, List<String> array2)
  {
    return score(countTokens(array1), array2.toArray(new String[0]));
  }

  /**
   * Scores the similarity of two file names, by the tokens they have in common.
   *
   * @param tokenCounts1 Number of occurrences of each token of the first file name
   * @param tokens2      Tokens of the second file name
   * @return Zero if the file names have no token in common, otherwise a score which increases with the similarity
   */
  public int score(Map<String, Integer> tokenCounts1, String[] tokens2)
  {
    Map<String, Integer> tokenCounts2 = null;
    for (String token : tokens2)
    {
      if (tokenCounts1.containsKey(token))
      {
        if (tokenCounts2 == null)
        {
          tokenCounts2 = new HashMap<>();
        }
        tokenCounts2.merge(token, 1, Integer::sum);
      }
    }
    if (tokenCounts2 == null)
    {
      return 0;
    }
    int result = tokenCounts2.size() == 1 ? 1 : (int) Math.pow(3.0, tokenCounts2.size());
    for (Map.Entry<String, Integer> entry : tokenCounts2.entrySet())
    {
      int count = Math.min(tokenCounts1.get(entry.getKey()), entry.getValue());
      result = result + ((entry.getKey().length() - 1) * count);
    }
    return result;
  }
}

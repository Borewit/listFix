package listfix.view.controls;

import listfix.model.BatchMatchItem;
import listfix.model.playlists.PotentialPlaylistEntryMatch;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MatchComboBoxModelTests
{
  private final PotentialPlaylistEntryMatch best = new PotentialPlaylistEntryMatch(Path.of("Music", "best.mp3"), 90);
  private final PotentialPlaylistEntryMatch second = new PotentialPlaylistEntryMatch(Path.of("Music", "second.mp3"), 50);

  @Test
  public void offersSkipBeforeTheMatches()
  {
    ClosestMatchesSearchScrollableResultsPanel.MatchComboBoxModel model = new ClosestMatchesSearchScrollableResultsPanel.MatchComboBoxModel();
    BatchMatchItem item = new BatchMatchItem(0, null, List.of(best, second));

    model.setMatchedItem(item);

    assertEquals(3, model.getSize());
    assertNull(model.getElementAt(0), "< skip >");
    assertSame(best, model.getElementAt(1));
    assertSame(best, item.getSelectedMatch(), "The best match stays selected");
  }

  @Test
  public void choosingSkipSelectsNoMatch()
  {
    ClosestMatchesSearchScrollableResultsPanel.MatchComboBoxModel model = new ClosestMatchesSearchScrollableResultsPanel.MatchComboBoxModel();
    BatchMatchItem item = new BatchMatchItem(0, null, List.of(best, second));
    model.setMatchedItem(item);

    model.setSelectedItem(model.getElementAt(0));

    assertNull(item.getSelectedMatch());
    assertEquals(-1, item.getSelectedIx());
  }
}

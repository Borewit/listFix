package listfix.model;

import listfix.model.playlists.PlaylistEntry;
import listfix.model.playlists.PotentialPlaylistEntryMatch;

import java.util.List;

/**
 * Serves to model the multiple matches that result for a single playlist entry during a closest matches search.
 * Should probably be renamed to make this more explicit.
 */
public class BatchMatchItem
{
  private final int playlistIndex;
  private final PlaylistEntry _entry;
  private final List<PotentialPlaylistEntryMatch> matches;
  private PotentialPlaylistEntryMatch selectedMatch;
  private boolean accepted = true;

  /**
   * @param playlistIndex Position of the entry in its playlist, the first entry is 0
   */
  public BatchMatchItem(int playlistIndex, PlaylistEntry entry, List<PotentialPlaylistEntryMatch> matches)
  {
    this.playlistIndex = playlistIndex;
    this._entry = entry;
    this.matches = matches;
    this.selectedMatch = matches.size() > 0 ? matches.get(0) : null;
  }

  /**
   * Returns the number of the entry as shown in the playlist editor, the first entry is 1.
   */
  public int getPlaylistNumber()
  {
    return this.playlistIndex + 1;
  }

  public PlaylistEntry getEntry()
  {
    return _entry;
  }

  public List<PotentialPlaylistEntryMatch> getMatches()
  {
    return this.matches;
  }

  /**
   * @return Index of the selected match, or -1 if the entry is skipped
   */
  public int getSelectedIx()
  {
    return this.selectedMatch == null ? -1 : this.matches.indexOf(this.selectedMatch);
  }

  @Deprecated // Use setSelectedMatch()
  public void setSelectedIx(int ix)
  {
    this.selectedMatch = this.matches.get(ix);
  }

  public void setSelectedMatch(PotentialPlaylistEntryMatch selectedMatch)
  {
    this.selectedMatch = selectedMatch;
  }

  public PotentialPlaylistEntryMatch getSelectedMatch()
  {
    return this.selectedMatch;
  }

  /**
   * @return False if the user excluded this match, so the entry is kept as it is; the selected match is kept as well
   */
  public boolean isAccepted()
  {
    return this.accepted;
  }

  public void setAccepted(boolean accepted)
  {
    this.accepted = accepted;
  }
}

package listfix.view.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.swing.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ConfirmationTests
{
  @ParameterizedTest(name = "choice {0} confirms: {1}")
  @CsvSource({
    JOptionPane.YES_OPTION + ", true",
    JOptionPane.NO_OPTION + ", false",
    // Escape, or the close button of the dialog
    JOptionPane.CLOSED_OPTION + ", false"})
  public void onlyConfirmsIfConfirmButtonIsChosen(int choice, boolean confirmed)
  {
    Confirmation confirmation = new Confirmation((parent, question, title, options, defaultOption) -> choice);

    assertEquals(confirmed, confirmation.confirm(null, "Delete?", "Delete"));
    assertEquals(confirmed, confirmation.confirmDiscard(null, "Discard?", "Discard", "Discard changes"));
  }

  @Test
  public void noIsSelectedInitially()
  {
    AtomicReference<String> selected = new AtomicReference<>();

    confirmationWhichReports(selected).confirm(null, "Delete?", "Delete");

    assertEquals(UIManager.getString("OptionPane.noButtonText"), selected.get());
  }

  @Test
  public void cancelIsSelectedInitiallyWhenDiscardingChanges()
  {
    AtomicReference<String> selected = new AtomicReference<>();

    confirmationWhichReports(selected).confirmDiscard(null, "Discard?", "Discard", "Discard changes");

    assertEquals("Cancel", selected.get());
  }

  /**
   * @param selected Receives the text of the button which is selected initially
   */
  private static Confirmation confirmationWhichReports(AtomicReference<String> selected)
  {
    return new Confirmation((parent, question, title, options, defaultOption) -> {
      selected.set(options[defaultOption]);
      return JOptionPane.CLOSED_OPTION;
    });
  }
}

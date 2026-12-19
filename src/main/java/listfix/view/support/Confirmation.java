package listfix.view.support;

import listfix.view.controls.JTransparentTextArea;

import javax.swing.*;
import java.awt.*;

/**
 * Asks the user to confirm an action which cannot be undone.
 * Only choosing the button which confirms the action does so, closing the dialog or pressing Escape does not.
 * The other button is selected initially, so pressing Enter does not confirm the action either.
 */
public final class Confirmation
{
  /**
   * Shows a dialog with a question.
   */
  @FunctionalInterface
  interface Prompt
  {
    /**
     * @param options       Text of the buttons
     * @param defaultOption Index of the button which is selected initially
     * @return Index of the button chosen by the user, or {@link JOptionPane#CLOSED_OPTION}
     */
    int show(Component parent, String question, String title, String[] options, int defaultOption);
  }

  private static final int CONFIRM = 0;
  private static final int CANCEL = 1;

  private final Prompt prompt;

  public Confirmation()
  {
    this(Confirmation::showDialog);
  }

  Confirmation(Prompt prompt)
  {
    this.prompt = prompt;
  }

  /**
   * Asks a question to answer with yes or no, where no is selected initially.
   *
   * @return True if the user has chosen yes
   */
  public boolean confirm(Component parent, String question, String title)
  {
    final String[] options = {UIManager.getString("OptionPane.yesButtonText"), UIManager.getString("OptionPane.noButtonText")};
    return this.prompt.show(parent, question, title, options, CANCEL) == CONFIRM;
  }

  /**
   * Asks to confirm that changes are lost, where cancel is selected initially.
   *
   * @param discardText Text of the button which confirms the action
   * @return True if the user has chosen to discard the changes
   */
  public boolean confirmDiscard(Component parent, String question, String title, String discardText)
  {
    return this.prompt.show(parent, question, title, new String[]{discardText, "Cancel"}, CANCEL) == CONFIRM;
  }

  private static int showDialog(Component parent, String question, String title, String[] options, int defaultOption)
  {
    return JOptionPane.showOptionDialog(parent, new JTransparentTextArea(question), title,
      JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[defaultOption]);
  }
}

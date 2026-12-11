package com.vaultvision.ui;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * All pop-ups go through here so they share one behaviour: always attached to the main window
 * (never hidden behind it), cursor already in the input field, and Cancel returns null.
 */
final class Dialogs {

    private Dialogs() {
    }

    static void info(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    static void error(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.ERROR_MESSAGE);
    }

    /** Yes/No question where pressing Enter by accident answers "No" (used before exiting). */
    static boolean confirmDefaultNo(Component parent, String title, String message) {
        Object[] options = {"Yes", "No"};
        int choice = JOptionPane.showOptionDialog(parent, message, title, JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, options, options[1]);
        return choice == 0;
    }

    static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(parent, message, title, JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    /** Returns the text entered, or null if the user cancelled. */
    static String askText(Component parent, String title, String message, JTextField field) {
        JPanel panel = form(new String[]{message}, new JComponent[]{field});
        return show(parent, title, panel, field) ? field.getText() : null;
    }

    static String askText(Component parent, String title, String message, String initialValue, int maxLength) {
        JTextField field = InputFilter.maxLength(new JTextField(25), maxLength);
        field.setText(initialValue);
        field.selectAll();
        return askText(parent, title, message, field);
    }

    static String askAccountNumber(Component parent, String title) {
        return askText(parent, title, "Account number:", InputFilter.digits(new JTextField(15), 12));
    }

    static String askAmount(Component parent, String title, String message) {
        return askText(parent, title, message, InputFilter.maxLength(new JTextField(15), 20));
    }

    /** PIN is typed into a masked field. Returns null if cancelled; caller should wipe the array after use. */
    static char[] askPin(Component parent, String title, String message) {
        JPasswordField field = InputFilter.digits(new JPasswordField(6), 4);
        JPanel panel = form(new String[]{message}, new JComponent[]{field});
        return show(parent, title, panel, field) ? field.getPassword() : null;
    }

    /** Asks for a new PIN twice. Returns {pin, confirm} or null if cancelled. */
    static char[][] askNewPin(Component parent, String title) {
        JPasswordField pin = InputFilter.digits(new JPasswordField(6), 4);
        JPasswordField confirm = InputFilter.digits(new JPasswordField(6), 4);
        JPanel panel = form(new String[]{"New 4-digit PIN:", "Confirm new PIN:"}, new JComponent[]{pin, confirm});
        return show(parent, title, panel, pin) ? new char[][]{pin.getPassword(), confirm.getPassword()} : null;
    }

    static boolean show(Component parent, String title, JComponent content, JComponent focus) {
        JOptionPane pane = new JOptionPane(content, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        JDialog dialog = pane.createDialog(parent, title);
        if (focus != null) {
            // JOptionPane focuses the OK button by default; put the cursor in the input field instead,
            // every time the dialog is shown (including when a form reopens after a validation error)
            dialog.addWindowFocusListener(new WindowAdapter() {
                @Override
                public void windowGainedFocus(WindowEvent e) {
                    focus.requestFocusInWindow();
                    dialog.removeWindowFocusListener(this);
                }
            });
        }
        dialog.setVisible(true); // blocks until closed
        dialog.dispose();
        Object value = pane.getValue();
        return value instanceof Integer && (Integer) value == JOptionPane.OK_OPTION;
    }

    /** Two-column label/field layout. */
    static JPanel form(String[] labels, JComponent[] fields) {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 5, 5, 5);
        c.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < labels.length; i++) {
            c.gridy = i;
            c.gridx = 0;
            c.fill = GridBagConstraints.NONE;
            c.weightx = 0;
            panel.add(new JLabel(labels[i]), c);
            c.gridx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1;
            panel.add(fields[i], c);
        }
        return panel;
    }
}

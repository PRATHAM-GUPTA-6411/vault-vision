package com.vaultvision.ui;

import com.vaultvision.service.BankException;
import com.vaultvision.service.BankRules;
import com.vaultvision.service.BankService;
import com.vaultvision.service.ValidationException;
import com.vaultvision.util.Money;
import com.vaultvision.util.Validator;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.util.Arrays;
import java.util.List;

/**
 * "Open a New Account" form. If anything is invalid, the form reopens with the user's input kept
 * and every problem listed in red at the top.
 */
final class CreateAccountForm {

    private static final String TITLE = "Open a New Account";

    private final JTextField name = InputFilter.maxLength(new JTextField(25), Validator.NAME_MAX);
    private final JTextField address = InputFilter.maxLength(new JTextField(25), Validator.ADDRESS_MAX);
    private final JTextField phone = InputFilter.digits(new JTextField(25), 10);
    private final JTextField email = InputFilter.maxLength(new JTextField(25), Validator.EMAIL_MAX);
    private final JTextField aadhaar = InputFilter.digits(new JTextField(25), 12);
    private final JTextField opening = InputFilter.maxLength(new JTextField(25), 20);
    private final JPasswordField pin = InputFilter.digits(new JPasswordField(25), 4);
    private final JPasswordField confirmPin = InputFilter.digits(new JPasswordField(25), 4);
    private final JLabel errors = new JLabel();
    private final JPanel panel = new JPanel(new BorderLayout(0, 10));

    CreateAccountForm() {
        errors.setForeground(new Color(180, 0, 0));
        errors.setVisible(false);
        errors.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));

        String[] labels = {
                "Full name:",
                "Address:",
                "Mobile number (10 digits):",
                "Email:",
                "Aadhaar number (12 digits):",
                "Opening deposit (min " + Money.format(BankRules.MIN_BALANCE) + "):",
                "4-digit PIN:",
                "Confirm PIN:"
        };
        JComponent[] fields = {name, address, phone, email, aadhaar, opening, pin, confirmPin};
        panel.add(errors, BorderLayout.NORTH);
        panel.add(Dialogs.form(labels, fields), BorderLayout.CENTER);
    }

    /** Shows the form until the account is opened or the user cancels. Returns the account number or null. */
    Long show(Component parent, BankService bank) {
        JComponent firstFocus = name;
        while (Dialogs.show(parent, TITLE, panel, firstFocus)) {
            char[] p = pin.getPassword();
            char[] c = confirmPin.getPassword();
            try {
                return bank.openAccount(name.getText(), address.getText(), phone.getText(), email.getText(),
                        aadhaar.getText(), opening.getText(), p, c);
            } catch (ValidationException e) {
                showErrors(e.getErrors());
                firstFocus = name;
            } catch (BankException e) {
                Dialogs.error(parent, TITLE, e.getMessage());
                return null;
            } finally {
                Arrays.fill(p, '\0');
                Arrays.fill(c, '\0');
            }
        }
        return null;
    }

    private void showErrors(List<String> list) {
        StringBuilder html = new StringBuilder("<html><b>Please fix the following:</b><ul style='margin-left:15px'>");
        for (String e : list) {
            html.append("<li>").append(escape(e)).append("</li>");
        }
        errors.setText(html.append("</ul></html>").toString());
        errors.setVisible(true);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}

package com.vaultvision.ui;

import com.vaultvision.db.AccountRepository.Field;
import com.vaultvision.model.Account;
import com.vaultvision.service.BankException;
import com.vaultvision.service.BankRules;
import com.vaultvision.service.BankService;
import com.vaultvision.service.ValidationException;
import com.vaultvision.util.Money;
import com.vaultvision.util.Validator;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.util.Arrays;

/** Full-screen main menu. Each button runs one flow; every flow can be cancelled at any step. */
public final class MainWindow extends JFrame {

    private static final long serialVersionUID = 1L;
    private final transient BankService bank;

    public MainWindow(BankService bank, BufferedImage background) {
        this.bank = bank;
        setTitle("Vault Vision");
        setUndecorated(true);
        // Explicit screen-sized bounds, then maximise (works the same on every OS and screen size)
        setBounds(GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                .getDefaultConfiguration().getBounds());
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) { // Alt+F4
                confirmExit();
            }
        });

        BackgroundPanel root = new BackgroundPanel(background);
        root.setLayout(new BorderLayout());
        root.add(windowControls(), BorderLayout.NORTH);
        root.add(menu(), BorderLayout.WEST);
        setContentPane(root);

        // Esc also asks before exiting
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "exit");
        root.getActionMap().put("exit", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                confirmExit();
            }
        });
    }

    // ---------------------------------------------------------------- layout

    private JPanel windowControls() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        bar.setOpaque(false);
        RoundedButton minimize = new RoundedButton("\u2014");
        RoundedButton close = new RoundedButton("X");
        for (RoundedButton b : new RoundedButton[]{minimize, close}) {
            b.setPreferredSize(new Dimension(50, 36));
            b.setFont(new Font("Arial", Font.BOLD, 14));
            bar.add(b);
        }
        minimize.setToolTipText("Minimize");
        close.setToolTipText("Exit");
        minimize.addActionListener(e -> setState(JFrame.ICONIFIED));
        close.addActionListener(e -> confirmExit());
        return bar;
    }

    private JPanel menu() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(10, 70, 10, 10);

        Object[][] items = {
                {"Open a New Account", (Runnable) this::openAccount},
                {"Modify Account", (Runnable) this::modifyAccount},
                {"View Account Details", (Runnable) this::viewAccount},
                {"Deposit", (Runnable) this::deposit},
                {"Withdraw", (Runnable) this::withdraw},
                {"Exit", (Runnable) this::confirmExit},
        };
        int row = 0;
        for (Object[] item : items) {
            RoundedButton button = new RoundedButton((String) item[0]);
            button.setPreferredSize(new Dimension(250, 50));
            Runnable action = (Runnable) item[1];
            button.addActionListener(e -> action.run());
            gbc.gridy = row++;
            panel.add(button, gbc);
        }
        return panel;
    }

    private void confirmExit() {
        if (Dialogs.confirmDefaultNo(this, "Exit", "Are you sure you want to exit Vault Vision?")) {
            dispose();
            System.exit(0);
        }
    }

    // ---------------------------------------------------------------- sign-in shared by every flow

    /** Asks for the account number, then the PIN. Returns null if the user cancels or is refused. */
    private Account signIn(String title) {
        Account account;
        while (true) {
            String number = Dialogs.askAccountNumber(this, title);
            if (number == null) return null;
            if (number.isBlank()) {
                Dialogs.error(this, title, "Please enter your account number.");
                continue;
            }
            try {
                account = bank.findUsableAccount(number);
                break;
            } catch (BankException e) {
                Dialogs.error(this, title, e.getMessage());
                if (e.endsFlow()) return null;
            }
        }
        while (true) {
            char[] pin = Dialogs.askPin(this, title, "PIN for account " + account.getAccountNumber() + ":");
            if (pin == null) return null;
            try {
                return bank.verifyPin(account.getAccountNumber(), pin);
            } catch (BankException e) {
                Dialogs.error(this, title, e.getMessage());
                if (e.endsFlow()) return null;
            } finally {
                Arrays.fill(pin, '\0');
            }
        }
    }

    // ---------------------------------------------------------------- flows

    private void openAccount() {
        Long acno = new CreateAccountForm().show(this, bank);
        if (acno != null) {
            Dialogs.info(this, "Account Opened", "Account opened successfully!\n\n"
                    + "Your account number is: " + acno + "\n\n"
                    + "Please note it down. You will need it with your PIN for every transaction.");
        }
    }

    private void viewAccount() {
        String title = "View Account Details";
        Account a = signIn(title);
        if (a == null) return;
        String details = "<html><table cellpadding='3'>"
                + row("Account No.", String.valueOf(a.getAccountNumber()))
                + row("Name", a.getName())
                + row("Address", a.getAddress())
                + row("Mobile", a.getPhone())
                + row("Email", a.getEmail())
                + row("Aadhaar", a.getMaskedAadhaar())
                + row("Status", a.getStatus())
                + row("Balance", "<b>" + Money.format(a.getBalance()) + "</b>")
                + "</table></html>";
        JOptionPane.showMessageDialog(this, details, title, JOptionPane.INFORMATION_MESSAGE);
    }

    private static String row(String label, String value) {
        String safe = value.startsWith("<b>") ? value
                : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<tr><td><b>" + label + ":</b></td><td>" + safe + "</td></tr>";
    }

    private void deposit() {
        String title = "Deposit";
        Account a = signIn(title);
        if (a == null) return;
        BigDecimal amount = askAmount(title, "Amount to deposit (max " + Money.format(BankRules.MAX_TRANSACTION) + "):");
        if (amount == null) return;
        if (!Dialogs.confirm(this, title, "Deposit " + Money.format(amount) + " into account " + a.getAccountNumber() + "?")) {
            return;
        }
        try {
            BigDecimal balance = bank.deposit(a.getAccountNumber(), amount);
            Dialogs.info(this, title, "Deposited " + Money.format(amount) + " successfully.\n\nNew balance: " + Money.format(balance));
        } catch (BankException e) {
            Dialogs.error(this, title, e.getMessage());
        }
    }

    private void withdraw() {
        String title = "Withdraw";
        Account a = signIn(title);
        if (a == null) return;
        BigDecimal available = bank.availableToWithdraw(a);
        if (available.signum() == 0) {
            Dialogs.error(this, title, "No funds available to withdraw.\nA minimum balance of "
                    + Money.format(BankRules.MIN_BALANCE) + " must be kept in the account.");
            return;
        }
        BigDecimal amount = askAmount(title, "<html>Available to withdraw: <b>" + Money.format(available)
                + "</b><br>Amount to withdraw:</html>");
        if (amount == null) return;
        if (!Dialogs.confirm(this, title, "Withdraw " + Money.format(amount) + " from account " + a.getAccountNumber() + "?")) {
            return;
        }
        try {
            BigDecimal balance = bank.withdraw(a.getAccountNumber(), amount);
            Dialogs.info(this, title, "Withdrew " + Money.format(amount) + " successfully.\n\nRemaining balance: " + Money.format(balance));
        } catch (BankException e) {
            Dialogs.error(this, title, e.getMessage());
        }
    }

    /** Keeps asking until a valid amount is entered or the user cancels. */
    private BigDecimal askAmount(String title, String message) {
        while (true) {
            String text = Dialogs.askAmount(this, title, message);
            if (text == null) return null;
            try {
                return bank.parseTransactionAmount(text);
            } catch (BankException e) {
                Dialogs.error(this, title, e.getMessage());
            }
        }
    }

    private void modifyAccount() {
        String title = "Modify Account";
        Account a = signIn(title);
        if (a == null) return;

        String[] options = {"Name", "Address", "Mobile number", "Email", "PIN"};
        Object choice = JOptionPane.showInputDialog(this, "What would you like to change?", title,
                JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        if (choice == null) return;

        if ("PIN".equals(choice)) {
            changePin(title, a);
            return;
        }
        Field field;
        String current;
        int maxLength;
        switch ((String) choice) {
            case "Name":
                field = Field.NAME;
                current = a.getName();
                maxLength = Validator.NAME_MAX;
                break;
            case "Address":
                field = Field.ADDRESS;
                current = a.getAddress();
                maxLength = Validator.ADDRESS_MAX;
                break;
            case "Mobile number":
                field = Field.PHONE;
                current = a.getPhone();
                maxLength = 10;
                break;
            default:
                field = Field.EMAIL;
                current = a.getEmail();
                maxLength = Validator.EMAIL_MAX;
                break;
        }

        String input = current;
        while (true) {
            input = field == Field.PHONE
                    ? Dialogs.askText(this, title, "New " + choice + ":", withText(InputFilter.digits(new JTextField(25), 10), input))
                    : Dialogs.askText(this, title, "New " + choice + ":", input, maxLength);
            if (input == null) return;
            try {
                String value = bank.prepareFieldUpdate(a, field, input);
                if (!Dialogs.confirm(this, title, "Change " + choice + "\nfrom: " + current + "\nto:     " + value + " ?")) {
                    return;
                }
                bank.updateField(a.getAccountNumber(), field, value);
                Dialogs.info(this, title, choice + " updated successfully.");
                return;
            } catch (ValidationException e) {
                Dialogs.error(this, title, e.getMessage());
            } catch (BankException e) {
                Dialogs.error(this, title, e.getMessage());
                return;
            }
        }
    }

    private static JTextField withText(JTextField field, String text) {
        field.setText(text);
        field.selectAll();
        return field;
    }

    private void changePin(String title, Account a) {
        while (true) {
            char[][] pins = Dialogs.askNewPin(this, title);
            if (pins == null) return;
            try {
                bank.changePin(a.getAccountNumber(), pins[0], pins[1]);
                Dialogs.info(this, title, "PIN changed successfully.");
                return;
            } catch (ValidationException e) {
                Dialogs.error(this, title, e.getMessage());
            } catch (BankException e) {
                Dialogs.error(this, title, e.getMessage());
                return;
            } finally {
                Arrays.fill(pins[0], '\0');
                Arrays.fill(pins[1], '\0');
            }
        }
    }
}

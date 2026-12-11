package com.vaultvision.ui;

import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;

/** Limits what can be typed or pasted into a field: a maximum length, and optionally digits only. */
public final class InputFilter extends DocumentFilter {

    private final int maxLength;
    private final boolean digitsOnly;

    private InputFilter(int maxLength, boolean digitsOnly) {
        this.maxLength = maxLength;
        this.digitsOnly = digitsOnly;
    }

    public static <T extends JTextComponent> T digits(T field, int maxLength) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new InputFilter(maxLength, true));
        return field;
    }

    public static <T extends JTextComponent> T maxLength(T field, int maxLength) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new InputFilter(maxLength, false));
        return field;
    }

    @Override
    public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr) throws BadLocationException {
        replace(fb, offset, 0, text, attr);
    }

    @Override
    public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
        if (text == null) text = "";
        if (digitsOnly) text = text.replaceAll("\\D", ""); // pasted "98765 43210" becomes "9876543210"
        int room = maxLength - (fb.getDocument().getLength() - length);
        if (room <= 0) {
            if (text.isEmpty()) super.replace(fb, offset, length, "", attrs);
            return;
        }
        if (text.length() > room) text = text.substring(0, room);
        super.replace(fb, offset, length, text, attrs);
    }
}

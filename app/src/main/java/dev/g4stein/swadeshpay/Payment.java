package dev.g4stein.swadeshpay;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Locally parsed instructions only; never a proof of identity, payment, or settlement. */
public final class Payment {
    public static final String DEMO_URI =
            "upi://pay?pa=demo%40invalid&pn=Practice%20payee&am=150.00&cu=INR";
    private static final int MAX_PAYLOAD = 4096;
    private static final BigDecimal LIMIT = new BigDecimal("5000.00");
    private static final Pattern VPA = Pattern.compile(
            "[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}@[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}");
    private static final Pattern AMOUNT = Pattern.compile("[0-9]{1,7}(?:\\.[0-9]{1,2})?");
    private static final Pattern KEY = Pattern.compile("[a-z0-9_]{1,32}");
    private static final Pattern ZERO = Pattern.compile("0{1,7}(?:\\.0{1,2})?");
    private static final String PREFIX = "upi://pay?";

    public final String vpa;
    public final String name;
    public final String note;
    public final String reference;
    public final String amount;
    public final boolean dynamic;

    private Payment(String vpa, String name, String note, String reference, String amount,
                    boolean dynamic) {
        this.vpa = vpa;
        this.name = name;
        this.note = note;
        this.reference = reference;
        this.amount = amount;
        this.dynamic = dynamic;
    }

    public static Payment parse(String payload) {
        if (payload == null || payload.isEmpty() || payload.length() > MAX_PAYLOAD) {
            throw invalid("Scan or paste a valid UPI payment QR.");
        }
        rejectUnsafeCharacters(payload);
        // Parsed by hand instead of java.net.URI: many printed shop QRs carry raw spaces or
        // symbols in pn/tn, which URI rejects. Keys, the VPA and amounts stay strictly validated.
        String link = payload.trim();
        if (!link.regionMatches(true, 0, PREFIX, 0, PREFIX.length()) || link.indexOf('#') >= 0
                || link.length() == PREFIX.length()) {
            throw invalid("This is not a supported UPI payment QR.");
        }

        Map<String, String> fields = new HashMap<>();
        String[] entries = link.substring(PREFIX.length()).split("&", -1);
        if (entries.length > 48) throw invalid("The UPI link contains too many fields.");
        for (String entry : entries) {
            int pos = entry.indexOf('=');
            if (pos < 1) throw invalid("The UPI link contains an invalid field.");
            String key = decode(entry.substring(0, pos)).toLowerCase(Locale.ROOT);
            if (!KEY.matcher(key).matches()) throw invalid("The UPI link contains an invalid field.");
            String value = decode(entry.substring(pos + 1));
            if (fields.containsKey(key)) {
                throw invalid("The UPI link repeats a field. Use another QR or enter the payee manually.");
            }
            fields.put(key, value);
        }

        String currency = fields.get("cu");
        if (currency != null && !currency.trim().isEmpty() && !"INR".equalsIgnoreCase(currency.trim())) {
            throw invalid("Only INR amounts are supported.");
        }
        // These fields are only caution signals. References, notes and signatures aren't forwarded.
        boolean dynamic = fields.containsKey("tr") || fields.containsKey("tid")
                || fields.containsKey("sign") || fields.containsKey("mc")
                || fields.containsKey("mam") || fields.containsKey("orgid")
                || fields.containsKey("url") || fields.containsKey("invoice");
        String reference = safeText(fields.get("tr"), 128, "checkout reference");
        if (reference.isEmpty()) reference = safeText(fields.get("tid"), 128, "checkout reference");
        String vpa;
        try {
            vpa = validatedVpa(fields.get("pa"));
        } catch (IllegalArgumentException e) {
            throw invalid("This QR doesn't contain a valid UPI ID. Use another QR or enter the payee manually.");
        }
        return new Payment(vpa, safeText(fields.get("pn"), 96, "payee name"),
                safeText(fields.get("tn"), 160, "QR note"), reference, qrAmount(fields.get("am")), dynamic);
    }

    /** Static QRs often carry am= or am=0 to mean "payer enters the amount". */
    private static String qrAmount(String raw) {
        if (raw == null) return "";
        String value = raw.trim();
        if (value.isEmpty() || ZERO.matcher(value).matches()) return "";
        try {
            return validatedAmount(value);
        } catch (IllegalArgumentException e) {
            throw invalid("The amount in this QR isn't usable: " + e.getMessage());
        }
    }

    public static Payment manual(String vpa, String name, String amount) {
        if (amount != null) rejectUnsafeCharacters(amount);
        return new Payment(validatedVpa(vpa), safeText(name, 96, "label"), "", "",
                amount == null || amount.trim().isEmpty() ? "" : validatedAmount(amount), false);
    }

    public static String validatedAmount(String amount) {
        if (amount == null) throw invalid("Enter an amount in rupees.");
        rejectUnsafeCharacters(amount);
        String normalized = amount.trim();
        if (!AMOUNT.matcher(normalized).matches()) {
            throw invalid("Enter rupees using digits and up to two decimal places.");
        }
        BigDecimal money = new BigDecimal(normalized);
        if (money.signum() <= 0) throw invalid("Enter an amount greater than ₹0.");
        if (money.compareTo(LIMIT) > 0) throw invalid("This helper limits amounts to ₹5,000.");
        return money.setScale(2).toPlainString();
    }

    private static String validatedVpa(String raw) {
        if (raw != null) rejectUnsafeCharacters(raw);
        String value = raw == null ? "" : raw.trim();
        if (!VPA.matcher(value).matches()) {
            throw invalid("Enter a valid UPI ID, such as name@bank.");
        }
        return value;
    }

    private static String safeText(String value, int max, String field) {
        if (value == null) return "";
        rejectUnsafeCharacters(value);
        String trimmed = value.trim();
        if (trimmed.codePointCount(0, trimmed.length()) > max) {
            throw invalid("The " + field + " is too long.");
        }
        return trimmed;
    }

    private static String decode(String value) {
        StringBuilder decoded = new StringBuilder(value.length());
        for (int i = 0; i < value.length();) {
            char c = value.charAt(i);
            if (c == '%') {
                ByteArrayOutputStream encoded = new ByteArrayOutputStream();
                while (i < value.length() && value.charAt(i) == '%') {
                    if (i + 2 >= value.length()) throw invalid("The UPI link has invalid encoding.");
                    int high = asciiHex(value.charAt(i + 1));
                    int low = asciiHex(value.charAt(i + 2));
                    if (high < 0 || low < 0) throw invalid("The UPI link has invalid encoding.");
                    encoded.write((high << 4) | low);
                    i += 3;
                }
                try {
                    decoded.append(StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(encoded.toByteArray())));
                } catch (CharacterCodingException e) {
                    throw invalid("The UPI link has invalid text encoding.");
                }
            } else {
                decoded.append(c == '+' ? ' ' : c);
                i++;
            }
        }
        String result = decoded.toString();
        rejectUnsafeCharacters(result);
        return result;
    }

    private static int asciiHex(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    }

    private static void rejectUnsafeCharacters(String text) {
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            int type = Character.getType(cp);
            if (Character.isISOControl(cp) || type == Character.FORMAT || type == Character.SURROGATE
                    || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR) {
                throw invalid("The payment details contain hidden or unsupported characters.");
            }
            i += Character.charCount(cp);
        }
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }
}

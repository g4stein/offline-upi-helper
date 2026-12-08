package dev.g4stein.swadeshpay;

import org.junit.Test;
import static org.junit.Assert.*;

public class PaymentTest {
    private static final String BASE = "upi://pay?pa=shop%40bank";

    @Test public void parsesPracticeQr() {
        Payment payment = Payment.parse(Payment.DEMO_URI);
        assertEquals("demo@invalid", payment.vpa);
        assertEquals("Practice payee", payment.name);
        assertEquals("150.00", payment.amount);
        assertFalse(payment.dynamic);
    }

    @Test public void parsesRealisticStaticWithNoAmount() {
        Payment payment = Payment.parse(BASE + "&pn=Market+Shop&tn=Oil%20%26%20filter");
        assertEquals("shop@bank", payment.vpa);
        assertEquals("Market Shop", payment.name);
        assertEquals("Oil & filter", payment.note);
        assertEquals("", payment.reference);
        assertEquals("", payment.amount);
        assertFalse(payment.dynamic);
    }

    @Test public void supportsEncodedUnicodeNames() {
        assertEquals("किराना दुकान", Payment.parse(BASE
                + "&pn=%E0%A4%95%E0%A4%BF%E0%A4%B0%E0%A4%BE%E0%A4%A8%E0%A4%BE%20%E0%A4%A6%E0%A5%81%E0%A4%95%E0%A4%BE%E0%A4%A8").name);
    }

    @Test public void detectsCheckoutSignals() {
        Payment checkout = Payment.parse(BASE + "&tr=ORDER%2F101&am=250.50&cu=INR");
        assertTrue(checkout.dynamic);
        assertEquals("ORDER/101", checkout.reference);
        assertEquals("250.50", checkout.amount);
        assertTrue(Payment.parse(BASE + "&sign=anything").dynamic);
        assertTrue(Payment.parse(BASE + "&mc=5411").dynamic);
        assertTrue(Payment.parse(BASE + "&mam=2").dynamic);
        assertEquals("ID-7", Payment.parse(BASE + "&tid=ID-7").reference);
    }

    @Test public void preventsDuplicateAndCaseAliasedParameters() {
        rejects(() -> Payment.parse(BASE + "&PA=evil@bank"));
        rejects(() -> Payment.parse(BASE + "&%70a=evil@bank"));
        rejects(() -> Payment.parse(BASE + "&am=10&Am=1"));
        rejects(() -> Payment.parse(BASE + "&cu=INR&cu=USD"));
    }

    @Test public void rejectsWrongLinkTypesAndFragments() {
        for (String input : new String[]{"https://pay?pa=shop@bank", "upi://collect?pa=shop@bank",
                "upi://pay/?pa=shop@bank", "upi://pay:123?pa=shop@bank", "upi://abc@pay?pa=shop@bank",
                "upi://pay?pa=shop@bank#fragment", "upi://pay?pa=shop@bank&",
                "upi://pay", "upi:pay?pa=shop@bank", "upi://pay?pn=Store", ""}) {
            rejects(() -> Payment.parse(input));
        }
    }

    @Test public void rejectsMalformedAndSpoofingText() {
        for (String suffix : new String[]{"&pn=%FF", "&pn=%E2%80%AEevil", "&pn=One%0ATwo",
                "&pn=%00", "&pn=%ED%A0%80", "&pn=%C0%80", "&pn=%GG", "&pn=%", "&x=%E2%80%8B"}) {
            rejects(() -> Payment.parse(BASE + suffix));
        }
    }

    @Test public void rejectsForeignCurrencyAndInvalidEmbeddedAmounts() {
        for (String suffix : new String[]{"&cu=USD", "&am=-10", "&am=-0",
                "&am=NaN", "&am=1E2", "&am=50.001", "&am=5000.01", "&am=0.000"}) {
            rejects(() -> Payment.parse(BASE + suffix));
        }
    }

    @Test public void acceptsCommonPrintedShopQrShapes() {
        Payment spaced = Payment.parse("upi://pay?pa=ram.kirana@okaxis&pn=Ram Kirana Store&tn=Milk | bread&cu=INR");
        assertEquals("ram.kirana@okaxis", spaced.vpa);
        assertEquals("Ram Kirana Store", spaced.name);
        assertEquals("Milk | bread", spaced.note);
        assertEquals("A&B", Payment.parse(BASE + "&pn=A%26B").name);
        assertEquals("shop@bank", Payment.parse("  UPI://PAY?pa=shop@bank  ").vpa);
        rejects(() -> Payment.parse(BASE.replace("shop", "sh op")));
        rejects(() -> Payment.parse("upi://pay?p a=shop@bank"));
    }

    @Test public void emptyOrZeroQrAmountMeansPayerEntersIt() {
        for (String suffix : new String[]{"&am=", "&am=0", "&am=0.00", "&am=00.0", "&am= 0 "}) {
            Payment payment = Payment.parse(BASE + suffix + "&cu=INR");
            assertEquals(suffix, "", payment.amount);
        }
        assertEquals("", Payment.parse(BASE + "&cu=").amount);
        assertEquals("10.00", Payment.parse(BASE + "&am=10&cu=inr").amount);
    }

    @Test public void manualAmountNormalizesAndChecksBoundaries() {
        assertEquals("1.20", Payment.validatedAmount("1.2"));
        assertEquals("5000.00", Payment.validatedAmount("5000"));
        assertEquals("0.01", Payment.validatedAmount("0.01"));
        assertEquals("", Payment.manual("shop@bank", "Store", "").amount);
        assertEquals("15.00", Payment.manual(" shop@bank ", " Store ", "15").amount);
        rejects(() -> Payment.validatedAmount(null));
        rejects(() -> Payment.validatedAmount("5,000"));
        rejects(() -> Payment.validatedAmount("5000.01"));
        rejects(() -> Payment.validatedAmount("１２"));
        rejects(() -> Payment.manual("http://x@bank", "", "2"));
        rejects(() -> Payment.manual("shop@example@bank", "", "2"));
        rejects(() -> Payment.manual("shop@bank", "", "\u0009"));
    }

    @Test public void rejectsOversizedPayloadAndFields() {
        StringBuilder oversize = new StringBuilder(BASE).append("&unknown=");
        for (int i = 0; i < 4100; i++) oversize.append('A');
        rejects(() -> Payment.parse(oversize.toString()));
        StringBuilder name = new StringBuilder(BASE).append("&pn=");
        for (int i = 0; i < 97; i++) name.append('A');
        rejects(() -> Payment.parse(name.toString()));
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
            fail("Expected a validation failure");
        } catch (IllegalArgumentException expected) {
            assertFalse(expected.getMessage().isEmpty());
        }
    }
}

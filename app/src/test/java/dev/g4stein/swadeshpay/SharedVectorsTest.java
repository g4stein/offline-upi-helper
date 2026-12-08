package dev.g4stein.swadeshpay;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Runs testdata/upi-qr-vectors.json, the parser cases shared with the web app. */
public class SharedVectorsTest {
    private static final String[] PAYMENT_FIELDS = {"vpa", "name", "note", "reference", "amount"};
    private static JSONObject vectors;

    @BeforeClass public static void load() throws Exception {
        String path = System.getProperty("upiVectors", "../testdata/upi-qr-vectors.json");
        vectors = new JSONObject(new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8));
        assertEquals("vector file version", 1, vectors.getInt("version"));
    }

    @Test public void parseCases() throws JSONException {
        JSONArray cases = vectors.getJSONArray("parse");
        assertTrue("parse cases present", cases.length() > 0);
        Set<String> ids = new HashSet<>();
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String id = c.getString("id");
            assertTrue("duplicate vector id " + id, ids.add(id));
            String input = input(c);
            Payment payment;
            try {
                payment = Payment.parse(input);
            } catch (IllegalArgumentException rejected) {
                if (c.getBoolean("ok")) failures.add(id + ": rejected (" + rejected.getMessage() + ")");
                continue;
            }
            if (!c.getBoolean("ok")) { failures.add(id + ": accepted, expected rejection"); continue; }
            for (String field : PAYMENT_FIELDS) {
                if (c.has(field) && !c.getString(field).equals(field(payment, field))) {
                    failures.add(id + ": " + field + " was '" + field(payment, field) + "', expected '" + c.getString(field) + "'");
                }
            }
            if (c.has("dynamic") && c.getBoolean("dynamic") != payment.dynamic) {
                failures.add(id + ": dynamic was " + payment.dynamic);
            }
        }
        assertNoFailures(failures);
    }

    @Test public void manualCases() throws JSONException {
        JSONArray cases = vectors.getJSONArray("manual");
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String id = c.getString("id");
            Payment payment;
            try {
                payment = Payment.manual(c.getString("vpa"), c.getString("label"), c.getString("amount"));
            } catch (IllegalArgumentException rejected) {
                if (c.getBoolean("ok")) failures.add(id + ": rejected (" + rejected.getMessage() + ")");
                continue;
            }
            if (!c.getBoolean("ok")) { failures.add(id + ": accepted, expected rejection"); continue; }
            if (!c.getString("expectVpa").equals(payment.vpa)) failures.add(id + ": vpa was '" + payment.vpa + "'");
            if (!c.getString("expectName").equals(payment.name)) failures.add(id + ": name was '" + payment.name + "'");
            if (!c.getString("expectAmount").equals(payment.amount)) failures.add(id + ": amount was '" + payment.amount + "'");
            assertFalse(id + ": manual entry is never a checkout QR", payment.dynamic);
        }
        assertNoFailures(failures);
    }

    @Test public void amountCases() throws JSONException {
        JSONArray cases = vectors.getJSONArray("amount");
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String input = c.isNull("input") ? null : c.getString("input");
            String label = "amount '" + input + "'";
            try {
                String value = Payment.validatedAmount(input);
                if (!c.getBoolean("ok")) failures.add(label + ": accepted as " + value);
                else if (!c.getString("value").equals(value)) failures.add(label + ": was " + value);
            } catch (IllegalArgumentException rejected) {
                if (c.getBoolean("ok")) failures.add(label + ": rejected (" + rejected.getMessage() + ")");
            }
        }
        assertNoFailures(failures);
    }

    private static String input(JSONObject c) throws JSONException {
        StringBuilder text = new StringBuilder(c.getString("input"));
        JSONObject append = c.optJSONObject("inputAppend");
        if (append != null) {
            String repeat = append.getString("repeat");
            for (int n = append.getInt("times"); n > 0; n--) text.append(repeat);
        }
        return text.toString();
    }

    private static String field(Payment p, String name) {
        switch (name) {
            case "vpa": return p.vpa;
            case "name": return p.name;
            case "note": return p.note;
            case "reference": return p.reference;
            case "amount": return p.amount;
            default: throw new IllegalArgumentException(name);
        }
    }

    private static void assertNoFailures(List<String> failures) {
        if (!failures.isEmpty()) fail(failures.size() + " vector(s) failed:\n  " + String.join("\n  ", failures));
    }
}

"""Tests for tools/build_tokens.py; standard library only."""

import copy
import json
from pathlib import Path
import unittest

from build_tokens import ROOT, SOURCE, contrast, css, kotlin, validate

TOKENS = json.loads((ROOT / SOURCE).read_text(encoding="utf-8"))


class ContrastTests(unittest.TestCase):
    def test_known_ratios(self):
        self.assertAlmostEqual(21.0, contrast("#000000", "#FFFFFF"), places=2)
        self.assertAlmostEqual(1.0, contrast("#777777", "#777777"), places=2)

    def test_repo_tokens_pass(self):
        self.assertEqual([], validate(TOKENS))


class ValidationTests(unittest.TestCase):
    def mutate(self, fn):
        tokens = copy.deepcopy(TOKENS)
        fn(tokens)
        return validate(tokens)

    def test_low_text_contrast_fails(self):
        errors = self.mutate(lambda t: t["color"]["light"].update(inkSoft="#9A9088"))
        self.assertTrue(any("inkSoft on paper" in e and "needs 7.0" in e for e in errors))

    def test_dark_theme_checked_too(self):
        errors = self.mutate(lambda t: t["color"]["dark"].update(warn="#5A4A30"))
        self.assertTrue(any(e.startswith("dark: warn on warnPaper") for e in errors))

    def test_pure_white_rejected(self):
        errors = self.mutate(lambda t: t["color"]["light"].update(card="#ffffff"))
        self.assertTrue(any("pure white/black" in e for e in errors))

    def test_missing_colour_in_one_theme(self):
        errors = self.mutate(lambda t: t["color"]["dark"].pop("focus"))
        self.assertTrue(any("colour names differ" in e for e in errors))

    def test_small_type_and_targets_rejected(self):
        def shrink(t):
            t["type"]["scale"]["small"]["size"] = 14
            t["size"]["minTarget"] = 40
        errors = self.mutate(shrink)
        self.assertTrue(any("type.small" in e for e in errors))
        self.assertTrue(any("touch targets" in e for e in errors))


class OutputTests(unittest.TestCase):
    def test_css_has_both_themes_and_reduced_motion(self):
        text = css(TOKENS)
        self.assertIn("--sp-paper: #F7F1E3;", text)
        self.assertIn(":root[data-theme=\"dark\"]", text)
        self.assertNotIn("prefers-color-scheme", text)  # light first, dark only on request
        self.assertIn("prefers-reduced-motion", text)
        self.assertIn("--sp-text-body: 1.125rem;", text)

    def test_kotlin_constants(self):
        text = kotlin(TOKENS)
        self.assertIn("val ledger = Color(0xFF8A1C1C)", text)
        self.assertIn("val body = TypeSpec(18, 400, 1.5f)", text)
        self.assertIn("const val primaryButton = 56", text)

    def test_generated_files_are_current(self):
        for path, text in ((Path("web/src/styles/tokens.css"), css(TOKENS)),
                           (Path("app/src/main/java/dev/g4stein/swadeshpay/ui/theme/Tokens.kt"), kotlin(TOKENS))):
            self.assertEqual(text, (ROOT / path).read_text(encoding="utf-8"), f"{path} is stale")


if __name__ == "__main__":
    unittest.main()

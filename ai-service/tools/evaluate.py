"""
How good is the AI?  Run:   python tools/evaluate.py

1. 5-fold cross-validation on the training data (data/complaints.csv):
   the data is split into 5 parts; the model learns from 4 parts and is tested
   on the 5th, five times, and we take the average.
2. A separate hand-written test set (data/test_complaints.csv) that the model
   never learns from. These sentences are written differently from the training
   data, so this is the more honest score.
"""

import csv
import sys
from pathlib import Path

from sklearn.metrics import accuracy_score, classification_report
from sklearn.model_selection import cross_val_score
from sklearn.pipeline import make_pipeline
from sklearn.feature_extraction.text import TfidfVectorizer

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from model import STOP_WORDS, ComplaintAI, clean, load_examples, make_classifier  # noqa: E402

BASE = Path(__file__).resolve().parent.parent


def cross_validation():
    texts, categories, urgencies = load_examples()
    for name, labels in (("category", categories), ("urgency", urgencies)):
        pipe = make_pipeline(TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True, stop_words=STOP_WORDS),
                             make_classifier())
        scores = cross_val_score(pipe, texts, labels, cv=5)
        print(f"5-fold cross-validation, {name}: {scores.mean():.1%} (+/- {scores.std():.1%})")


def hand_test():
    ai = ComplaintAI()
    rows = list(csv.DictReader((BASE / "data" / "test_complaints.csv").open(encoding="utf-8")))
    got_cat, got_urg, want_cat, want_urg = [], [], [], []
    for r in rows:
        result = ai.analyze(r["text"])
        got_cat.append(result["category"])
        got_urg.append(result["urgency"])
        want_cat.append(r["category"])
        want_urg.append(r["urgency"])
        if result["category"] != r["category"] or result["urgency"] != r["urgency"]:
            print(f"  miss: {r['text']!r}: got {result['category']}/{result['urgency']}, "
                  f"expected {r['category']}/{r['urgency']}")
    print(f"\nHand-written test set ({len(rows)} complaints):")
    print(f"  category accuracy: {accuracy_score(want_cat, got_cat):.1%}")
    print(f"  urgency accuracy:  {accuracy_score(want_urg, got_urg):.1%}")
    print("\nCategory report:\n" + classification_report(want_cat, got_cat, zero_division=0))
    print("Urgency report:\n" + classification_report(want_urg, got_urg, zero_division=0))


if __name__ == "__main__":
    cross_validation()
    hand_test()

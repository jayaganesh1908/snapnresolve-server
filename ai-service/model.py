"""
The SnapNResolve AI (scikit-learn).

For a new complaint it works out:
  1. category  - which department should fix it (Electrical, Plumbing, IT Hardware, Sanitation, Maintenance)
  2. urgency   - High / Medium / Low, and an urgency score from 0 to 100
  3. reasons   - the words that made it decide, so the admin can see WHY
  4. duplicate - whether the same problem was already reported (text similarity)

How it works (simple version):
  * TF-IDF turns each complaint into numbers: words that are important in this
    complaint but rare in others get a higher number.
  * Logistic Regression learns from data/complaints.csv which words point to which
    department, and which words point to which urgency.
  * Some words are always dangerous (shock, fire, sparking...). If one appears,
    urgency is set to High no matter what the model says. This is a safety rule.
  * For duplicates we compare the new complaint with open complaints from the same
    building using cosine similarity (1.0 = same words, 0.0 = nothing in common).

The model trains itself when the service starts (it takes under a second),
so there is no saved model file to keep in sync with the code.
"""

import csv
import re
from pathlib import Path

import numpy as np
from sklearn.feature_extraction.text import ENGLISH_STOP_WORDS, TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics.pairwise import cosine_similarity

DATA_FILE = Path(__file__).resolve().parent / "data" / "complaints.csv"

CATEGORIES = ["Electrical", "Plumbing", "IT Hardware", "Sanitation", "Maintenance"]

# urgency score range for each urgency level
URGENCY_BANDS = {"High": (80, 98), "Medium": (50, 79), "Low": (20, 49)}

# if any of these appear, the problem is dangerous: always High (safety rule)
SAFETY_WORDS = [
    "spark", "sparking", "shock", "electrocut", "fire", "smoke", "smoking", "burning",
    "short circuit", "exposed wire", "live wire", "flood", "flooding", "burst", "gas leak",
    "collapsed", "falling", "fell", "stuck with people", "sharp edges", "shattered", "explosion", "blast",
]

# word pairs that are worth showing as one reason
PHRASES = {"tube light", "switch board", "short circuit", "burning smell", "live wire", "exposed wire",
           "water cooler", "plug point", "smart board", "wash basin", "dead animal", "sharp edges"}

# single words that mean nothing on their own in a reason
REASON_SKIP = {"not", "no", "room", "floor", "near", "working", "turning", "coming", "making", "lab", "hall"}

# a duplicate needs at least this much similarity (0..1)
DUPLICATE_THRESHOLD = 0.28

# normal English stop words, but keep words that matter for complaints
# (scikit-learn's list even contains "fire" and "not"!)
KEEP = {"not", "no", "nor", "off", "down", "fire", "empty", "full", "top", "bottom", "back", "front", "side"}
STOP_WORDS = list(ENGLISH_STOP_WORDS - KEEP)

# for the duplicate check we also ignore words that almost every complaint has,
# so two complaints match on WHAT is broken, not on "not working" or "room 204"
GENERIC_WORDS = set(STOP_WORDS) | {
    "not", "no", "working", "work", "works", "properly", "room", "floor", "lab", "block", "hall",
    "near", "very", "since", "days", "day", "today", "yesterday", "morning", "please", "fix", "sir",
    "problem", "issue", "again", "first", "second", "third", "ground", "girls", "boys", "staff",
    "classroom", "class", "corridor", "inside", "outside", "entire", "whole", "kindly", "urgent",
}


def clean(text: str) -> str:
    """lower case, keep letters/numbers, single spaces"""
    text = (text or "").lower().replace("wi-fi", "wifi")
    text = re.sub(r"[^a-z0-9]+", " ", text)
    return re.sub(r"\s+", " ", text).strip()


def core_words(text: str) -> str:
    """only the meaningful words, used for the duplicate check ("fan sparking")"""
    return " ".join(w for w in clean(text).split() if w not in GENERIC_WORDS and not w.isdigit())


def load_examples(path: Path = DATA_FILE):
    texts, categories, urgencies = [], [], []
    with path.open(encoding="utf-8") as f:
        for row in csv.DictReader(f):
            texts.append(clean(row["text"]))
            categories.append(row["category"])
            urgencies.append(row["urgency"])
    return texts, categories, urgencies


def make_classifier() -> LogisticRegression:
    """Logistic Regression with light regularisation.
    New scikit-learn (1.10+) calls the setting `alpha`, older versions call it `C` (C = 1 / alpha)."""
    try:
        return LogisticRegression(alpha=0.1, max_iter=3000)
    except TypeError:
        return LogisticRegression(C=10, max_iter=3000)


class ComplaintAI:
    def __init__(self, data_file: Path = DATA_FILE):
        self.texts, self.categories, self.urgencies = load_examples(data_file)
        self.core_texts = [core_words(t) for t in self.texts]

        # one TF-IDF for both models: single words and pairs of words ("not working")
        self.vectorizer = TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True, stop_words=STOP_WORDS)
        x = self.vectorizer.fit_transform(self.texts)
        self.words = np.array(self.vectorizer.get_feature_names_out())

        self.category_model = make_classifier()
        self.category_model.fit(x, self.categories)

        self.urgency_model = make_classifier()
        self.urgency_model.fit(x, self.urgencies)

    # ------------------------------------------------------------------ helpers

    def _top_words(self, x_row, model, label: str, n: int = 3):
        """the words in this complaint that pushed the model most towards `label`"""
        class_index = list(model.classes_).index(label)
        coef = model.coef_[class_index]
        idx = x_row.indices
        if len(idx) == 0:
            return []
        contribution = x_row.data * coef[idx]
        order = np.argsort(contribution)[::-1]
        words = [self.words[idx[i]] for i in order if contribution[i] > 0]
        # show single words, plus a few word pairs that mean something together
        chosen = []
        for w in words:
            if " " in w and not (w.startswith(("not ", "no ")) or w in PHRASES):
                continue
            if w in REASON_SKIP:      # means nothing on its own ("not", "room"...)
                continue
            if any(w in c or c in w for c in chosen):
                continue
            chosen.append(w)
            if len(chosen) == n:
                break
        return chosen

    @staticmethod
    def _safety_words_in(text: str):
        found = []
        for w in SAFETY_WORDS:
            if re.search(r"\b" + re.escape(w), text):
                found.append(w)
        # "spark" and "sparking" both match: keep only the longer word
        return [w for w in found if not any(o != w and o.startswith(w) for o in found)]

    # --------------------------------------------------------------- main work

    def analyze(self, description: str, spot: str = "", candidates=None) -> dict:
        text = clean(f"{description} {spot or ''}")
        x = self.vectorizer.transform([text])
        row = x[0]

        # 1. department
        cat_probs = self.category_model.predict_proba(x)[0]
        cat_index = int(np.argmax(cat_probs))
        category = str(self.category_model.classes_[cat_index])
        category_confidence = float(cat_probs[cat_index])

        # 2. urgency
        urg_probs = dict(zip(self.urgency_model.classes_, self.urgency_model.predict_proba(x)[0]))
        urgency = max(urg_probs, key=urg_probs.get)
        low, high = URGENCY_BANDS[urgency]
        urgency_score = round(low + (high - low) * float(urg_probs[urgency]))

        reasons = []
        safety = self._safety_words_in(text)
        if safety:
            urgency = "High"
            urgency_score = max(urgency_score, 90 + min(8, 2 * len(safety)))
            reasons.append(f"Safety words found: \"{', '.join(safety[:3])}\" - always treated as High urgency")
        else:
            urg_words = self._top_words(row, self.urgency_model, urgency)
            if urg_words:
                reasons.append(f"{urgency} urgency because of: \"{', '.join(urg_words)}\"")
            else:
                reasons.append(f"{urgency} urgency (no strong urgency words found)")

        cat_words = self._top_words(row, self.category_model, category)
        sure = f"{round(category_confidence * 100)}% sure"
        if cat_words:
            reasons.append(f"Sent to {category} ({sure}) because of: \"{', '.join(cat_words)}\"")
        else:
            reasons.append(f"Sent to {category} ({sure}) - no clear department words")
        if category_confidence < 0.5:
            reasons.append("The AI is not very sure about the department - the admin can change it")

        # 3. duplicate check
        duplicate_id, similarity = self.find_duplicate(text, category, candidates or [])

        return {
            "category": category,
            "category_confidence": round(category_confidence, 2),
            "urgency": urgency,
            "urgency_score": int(min(100, max(0, urgency_score))),
            "reasons": reasons,
            "ai_source": "ml",
            "duplicate_id": duplicate_id,
            "similarity": similarity,
        }

    def find_duplicate(self, text: str, category: str, candidates):
        """candidates: open complaints from the same building,
        each {"id": 12, "description": "...", "spot": "...", "category": "Electrical"}
        Returns (id of the most similar one, similarity) or (None, None)."""
        pool = [c for c in candidates
                if c.get("id") is not None and c.get("description")
                and (not c.get("category") or c.get("category") == category)]
        mine = core_words(text)
        if not pool or not mine:
            return None, None
        others = [core_words(f"{c['description']} {c.get('spot') or ''}") for c in pool]
        corpus = self.core_texts + [mine] + others

        # two ways of comparing, averaged:
        #   parts of words ("smell" in "smells"/"smelling", "spark" in "sparks")
        #   whole words and word pairs ("tube light")
        char_vec = TfidfVectorizer(analyzer="char_wb", ngram_range=(3, 4), sublinear_tf=True).fit(corpus)
        word_vec = TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True).fit(corpus)
        char_sim = cosine_similarity(char_vec.transform([mine]), char_vec.transform(others))[0]
        word_sim = cosine_similarity(word_vec.transform([mine]), word_vec.transform(others))[0]
        scores = 0.5 * char_sim + 0.5 * word_sim

        best = int(np.argmax(scores))
        best_score = float(scores[best])
        if best_score < DUPLICATE_THRESHOLD:
            return None, None
        return int(pool[best]["id"]), round(min(best_score, 1.0), 2)

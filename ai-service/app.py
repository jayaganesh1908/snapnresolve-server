"""
SnapNResolve AI service (Flask).

The Java server calls this; the app never calls it directly.

  GET  /health    -> {"status": "ok", ...}
  POST /analyze   -> department, urgency, reasons and duplicate check for one complaint

  Request body for /analyze:
  {
    "description": "The fan in room 204 is sparking",
    "spot": "Room 204",                       (optional)
    "candidates": [                           (optional: open complaints from the same building)
      {"id": 12, "description": "...", "spot": "...", "category": "Electrical"}
    ]
  }

  Answer:
  {
    "category": "Electrical", "category_confidence": 0.93,
    "urgency": "High", "urgency_score": 94,
    "reasons": ["Safety words found: ...", "Sent to Electrical (93% sure) because of: ..."],
    "ai_source": "ml",
    "duplicate_id": 12, "similarity": 0.61          (null, null when there is no duplicate)
  }

If SNR_AI_KEY is set, every /analyze call must send the same value in the
X-AI-Key header (so only our Java server can use it once it is online).

Run on your laptop:   python app.py          (port 8001)
Online (Render):      gunicorn app:app
"""

import hmac
import os

from flask import Flask, jsonify, request

from model import CATEGORIES, ComplaintAI

app = Flask(__name__)
ai = ComplaintAI()  # trains once, when the service starts

API_KEY = os.environ.get("SNR_AI_KEY", "").strip()
MAX_CANDIDATES = 200


def error(status: int, message: str):
    return jsonify({"status": status, "message": message}), status


@app.get("/")
@app.get("/health")
def health():
    return jsonify({
        "status": "ok",
        "service": "snapnresolve-ai",
        "model": "tf-idf + logistic regression (scikit-learn)",
        "training_examples": len(ai.texts),
        "categories": CATEGORIES,
    })


@app.post("/analyze")
def analyze():
    if API_KEY and not hmac.compare_digest(request.headers.get("X-AI-Key", ""), API_KEY):
        return error(401, "Wrong or missing X-AI-Key.")

    body = request.get_json(silent=True)
    if not isinstance(body, dict):
        return error(400, "Send JSON like {\"description\": \"...\"}.")

    description = body.get("description")
    if not isinstance(description, str) or len(description.strip()) < 3:
        return error(400, "description is required.")
    if len(description) > 2000:
        return error(400, "description is too long (max 2000 characters).")

    spot = body.get("spot") if isinstance(body.get("spot"), str) else ""
    candidates = body.get("candidates") or []
    if not isinstance(candidates, list):
        return error(400, "candidates must be a list.")
    candidates = [c for c in candidates[:MAX_CANDIDATES] if isinstance(c, dict)]

    return jsonify(ai.analyze(description.strip(), spot, candidates))


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=int(os.environ.get("PORT", "8001")))

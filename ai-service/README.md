# SnapNResolve AI service

The AI part of SnapNResolve, written in Python with scikit-learn.
The Java server sends it each new complaint, and it answers with:

| Field | Meaning |
|---|---|
| `category` | the department that should fix it: Electrical, Plumbing, IT Hardware, Sanitation or Maintenance |
| `category_confidence` | how sure the AI is (0 to 1) |
| `urgency` / `urgency_score` | High (80–98), Medium (50–79) or Low (20–49) |
| `reasons` | the words that made it decide, shown to the admin |
| `duplicate_id` / `similarity` | an open complaint in the same building that looks like the same problem |

## How it works

1. **TF-IDF** turns each complaint into numbers (important words get bigger numbers).
2. **Logistic Regression** learns from `data/complaints.csv` (625 example campus complaints)
   which words point to which department and which urgency.
3. **Safety rule:** words like *shock, fire, sparking, flooding, falling* always make it High.
4. **Duplicates:** the new complaint is compared with open complaints from the same
   building and department using cosine similarity, after removing common words
   like "not working" and "room 204". 0.28 or more counts as a duplicate.

The model trains itself in about a second when the service starts.

## Results (`python tools/evaluate.py`)

| Test | Department | Urgency |
|---|---|---|
| 5-fold cross-validation on the training data | 98.9% | 95.4% |
| 40 hand-written test complaints (never used for training) | 95.0% | 97.5% |

## Run it on your laptop

```
cd ai-service
pip install -r requirements.txt
python app.py
```
It starts on http://localhost:8001. Check http://localhost:8001/health

Tests: `python -m pytest -q`

## Files

| File | What it is |
|---|---|
| `app.py` | the web service (Flask): `/health` and `/analyze` |
| `model.py` | the AI: training, prediction, reasons, duplicate check |
| `data/complaints.csv` | training examples, made by `tools/make_dataset.py` |
| `data/test_complaints.csv` | hand-written test complaints |
| `tools/evaluate.py` | prints the accuracy numbers above |
| `test_app.py` | automatic tests |

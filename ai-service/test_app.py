"""
Quick checks for the AI service.   Run:   python -m pytest -q
"""

import app as service

client = service.app.test_client()


def analyze(description, **extra):
    res = client.post("/analyze", json={"description": description, **extra})
    assert res.status_code == 200, res.get_json()
    return res.get_json()


def test_health():
    res = client.get("/health")
    assert res.status_code == 200
    assert res.get_json()["status"] == "ok"


def test_sparking_fan_is_electrical_and_high():
    r = analyze("The fan in room 204 is sparking")
    assert r["category"] == "Electrical"
    assert r["urgency"] == "High"
    assert r["urgency_score"] >= 80
    assert r["ai_source"] == "ml"
    assert r["reasons"]


def test_departments():
    assert analyze("Projector in the seminar hall is not turning on")["category"] == "IT Hardware"
    assert analyze("Water tap in the washroom is leaking")["category"] == "Plumbing"
    assert analyze("Garbage not cleared near the canteen for two days")["category"] == "Sanitation"
    assert analyze("Bench in room 305 is broken")["category"] == "Maintenance"


def test_small_problem_is_low():
    r = analyze("Notice board paint is peeling off")
    assert r["urgency"] == "Low"
    assert 20 <= r["urgency_score"] <= 49


def test_duplicate_found_in_same_category():
    r = analyze("Ceiling fan in room 204 is giving sparks", candidates=[
        {"id": 5, "description": "Fan sparking in room 204", "category": "Electrical"},
        {"id": 6, "description": "Projector not working", "category": "IT Hardware"},
    ])
    assert r["duplicate_id"] == 5
    assert r["similarity"] >= 0.28


def test_different_problem_is_not_duplicate():
    r = analyze("Fan not working in room 204", candidates=[
        {"id": 9, "description": "Tube light not working in room 204", "category": "Electrical"},
    ])
    assert r["duplicate_id"] is None
    assert r["similarity"] is None


def test_bad_requests():
    assert client.post("/analyze", json={}).status_code == 400
    assert client.post("/analyze", data="hello").status_code == 400
    assert client.post("/analyze", json={"description": "x" * 2001}).status_code == 400

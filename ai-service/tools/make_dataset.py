"""
Makes the training data for the SnapNResolve AI: data/complaints.csv

Each row is one example complaint, the department it belongs to (category)
and how urgent it is (urgency).

We did not have real complaints from our college yet, so the examples are
built from typical campus problems: a thing (fan, tap, projector...), a problem
(not working, leaking, sparking...) and a place (room, lab, corridor...).
The problem decides the urgency:
    Low    = small trouble, can wait
    Medium = something stopped working / hygiene issue
    High   = danger to people (shock, fire, flooding, falling parts...)

Run it again any time:   python tools/make_dataset.py
The same seed gives the same file every time.
"""

import csv
import random
from pathlib import Path

random.seed(644)  # BCA644

PLACES = [
    "room 101", "room 204", "room 312", "classroom 5", "the computer lab", "the physics lab",
    "the chemistry lab", "the library", "the staff room", "the seminar hall", "the corridor",
    "the first floor", "the second floor", "the ground floor", "the canteen", "the auditorium",
    "the girls washroom", "the boys washroom", "the reading room", "the exam hall",
    "the office", "near the stairs", "near the entrance", "the hostel block", "the parking area",
]

OPENERS = ["", "", "", "Please check, ", "Urgent: ", "Sir, ", "Kindly fix: ", "Complaint: ", "Hello, "]
CLOSERS = ["", "", "", " please fix it", " since yesterday", " since 2 days", " from morning",
           " it is very disturbing", " students are facing problem", " kindly look into it"]

# category -> things that break, and problems at each urgency level
DATA = {
    "Electrical": {
        "things": ["fan", "ceiling fan", "tube light", "light", "bulb", "switch board", "switch", "socket",
                   "plug point", "AC", "air conditioner", "power supply", "wiring", "extension board",
                   "street light", "MCB", "lights", "exhaust fan"],
        "Low": ["is making noise", "is flickering", "is very slow", "switch is loose", "cover is missing",
                "is dim", "regulator is not working", "is rotating slowly", "light is blinking"],
        "Medium": ["is not working", "has stopped working", "is not turning on", "no power in the room",
                   "fuse has blown", "AC is not cooling", "half the lights are off", "keeps tripping",
                   "is dead", "power keeps going off", "is not switching on", "has no power supply"],
        "High": ["is sparking", "gave an electric shock", "smoke is coming out", "wire is exposed and hanging",
                 "burning smell is coming", "short circuit happened", "caught fire", "is very hot and smoking",
                 "is sparking near students", "open live wire on the floor"],
    },
    "Plumbing": {
        "things": ["tap", "water tap", "pipe", "water cooler", "wash basin", "flush", "drain", "water tank",
                   "RO water purifier", "sink", "shower", "toilet pipe", "drinking water tap", "overhead tank",
                   "basin pipe", "urinal pipe"],
        "Low": ["is dripping slowly", "has low water pressure", "is loose", "handle is stiff",
                "water is a little slow", "makes a sound", "cover is missing", "is dripping at night",
                "keeps dripping", "is dripping a little"],
        "Medium": ["is leaking", "has no water", "is blocked", "is not draining", "flush is not working",
                   "water cooler is not cooling", "is leaking water on the floor", "no drinking water",
                   "is choked", "water is coming dirty", "is leaking from below and the floor is wet",
                   "water is leaking under the sink"],
        "High": ["has burst and water is flooding", "is flooding the floor", "water is overflowing everywhere",
                 "is leaking near the switch board", "sewage water is overflowing", "pipe burst and water is gushing",
                 "flooded the whole corridor", "water is leaking on electric wires", "tank is overflowing on stairs"],
    },
    "IT Hardware": {
        "things": ["projector", "computer", "PC", "printer", "Wi-Fi", "wifi", "router", "LAN port", "keyboard",
                   "mouse", "monitor", "smart board", "CCTV camera", "speaker", "biometric machine", "internet",
                   "lab system", "UPS", "scanner", "CPU"],
        "Low": ["mouse is not working", "keys are stuck", "is slow", "display is dim", "is showing wrong time",
                "cable is loose", "sound is low", "has a small scratch", "is a bit slow to start", "few keys are not working"],
        "Medium": ["is not turning on", "is not working before class", "is down in the whole block",
                   "is not booting", "paper is jammed", "has no internet", "keeps disconnecting",
                   "is showing blue screen", "is not connecting", "has no display", "won't switch on", "is not switching on",
                   "shows no signal", "HDMI is not working", "is not projecting", "is not printing"],
        "High": ["systems are down during the exam", "smoke is coming from the CPU", "UPS battery is swelling",
                 "is giving burning smell", "server is down for the whole college during exams",
                 "is sparking and smoking", "online exam systems crashed", "UPS is making a loud blast sound"],
    },
    "Sanitation": {
        "things": ["washroom", "toilet", "dustbin", "garbage", "corridor", "canteen", "classroom floor", "urinal",
                   "drainage", "water cooler area", "stairs", "girls washroom", "boys washroom", "dining area",
                   "kitchen", "lab floor"],
        "Low": ["is full", "floor is dusty", "has cobwebs", "has papers on the floor", "is not swept",
                "has a little dust", "needs mopping", "dustbin lid is broken", "has wrappers lying around"],
        "Medium": ["is smelling bad", "garbage not cleared for 2 days", "is very dirty", "has no soap",
                   "is stinking", "dustbin is overflowing", "is not cleaned for days", "has bad smell",
                   "has no water for cleaning", "has stains and is unhygienic",
                   "is overflowing with garbage", "garbage is overflowing"],
        "High": ["sewage is overflowing", "has a dead animal", "mosquitoes are breeding in stagnant water",
                 "rats are running in the kitchen", "garbage is burning and smoke is spreading",
                 "human waste is on the floor", "dirty drain water is entering the canteen",
                 "is infested with cockroaches near food"],
    },
    "Maintenance": {
        "things": ["door", "window", "bench", "chair", "desk", "ceiling", "wall", "lift", "stair railing",
                   "floor tiles", "notice board", "lock", "glass pane", "roof", "cupboard", "gate", "table",
                   "door handle", "black board", "curtain"],
        "Low": ["is squeaking", "paint is peeling", "is a little loose", "has a scratch", "is shaking slightly",
                "screw is missing", "is dusty and old", "is not straight", "makes noise when opened"],
        "Medium": ["is broken", "is not closing", "lock is broken", "tiles are cracked", "lift is very slow",
                   "is damaged", "cannot be opened", "is wobbling", "hinge is broken", "is jammed"],
        "High": ["ceiling plaster is falling", "lift is stuck with people inside", "glass is broken with sharp edges",
                 "railing is broken on the stairs", "big crack in the wall", "roof is leaking and falling",
                 "ceiling fan mount is about to fall", "door glass shattered", "part of the ceiling collapsed"],
    },
}

URGENCY_COUNTS = {"Low": 40, "Medium": 45, "High": 40}   # examples per category per urgency


def sentence(thing: str, problem: str) -> str:
    place = random.choice(PLACES)
    pattern = random.choice([
        "{o}The {t} in {p} {pr}{c}",
        "{o}{t} {pr} in {p}{c}",
        "{o}In {p} the {t} {pr}{c}",
        "{o}The {t} {pr}{c}",
        "{o}{p}: {t} {pr}{c}",
    ])
    text = pattern.format(o=random.choice(OPENERS), t=thing, p=place, pr=problem, c=random.choice(CLOSERS))
    text = text.strip()
    return text[0].upper() + text[1:] + random.choice([".", "", ".", "!"])


def main() -> None:
    rows = []
    for category, parts in DATA.items():
        for urgency, count in URGENCY_COUNTS.items():
            for _ in range(count):
                rows.append((sentence(random.choice(parts["things"]), random.choice(parts[urgency])),
                             category, urgency))
    random.shuffle(rows)
    out = Path(__file__).resolve().parent.parent / "data" / "complaints.csv"
    with out.open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["text", "category", "urgency"])
        w.writerows(rows)
    print(f"wrote {len(rows)} examples to {out}")


if __name__ == "__main__":
    main()

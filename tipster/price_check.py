import os, sys, json
from datetime import datetime, timedelta, timezone
sys.path.insert(0, os.path.dirname(__file__))
import generate as g
api = g.OddsApi(os.environ["ODDS_API_KEY"])
now = datetime.now(timezone.utc)
evs = []
for lg in ("soccer_epl", "soccer_efl_champ", "soccer_spain_la_liga", "soccer_italy_serie_a", "soccer_netherlands_eredivisie", "soccer_spl"):
    try:
        if api.get(f"/sports/{lg}/events", commenceTimeFrom=g.iso(now), commenceTimeTo=g.iso(now + timedelta(days=5))):
            evs += [dict(e, league=lg) for e in api.get(f"/sports/{lg}/odds", regions="eu", markets="h2h,totals", oddsFormat="decimal", commenceTimeFrom=g.iso(now), commenceTimeTo=g.iso(now + timedelta(days=5)))[:3]]
    except RuntimeError as e: print(e)
    if len(evs) >= 6: break
print("credits after bulk", api.remaining)
g.MIN_WIN_PROB = 0
for ev in evs[:6]:
    est = {(c["market"], c["pick"], c["point"]): c for c in g.build_candidates([ev])}
    try: r = api.get(f"/sports/{ev['sport_key']}/events/{ev['id']}/odds", regions="eu", markets="btts,double_chance,alternate_totals", oddsFormat="decimal")
    except RuntimeError as e: print(e); continue
    real = {}
    for b in r.get("bookmakers", []):
        for m in b["markets"]:
            for o in m["outcomes"]:
                n, k = o["name"], None
                if m["key"] == "btts": k = ("btts", n.lower(), None)
                elif m["key"] == "alternate_totals": k = ("totals", n.lower(), o.get("point"))
                elif m["key"] == "double_chance":
                    h, a, d = ev["home_team"] in n, ev["away_team"] in n, "draw" in n.lower()
                    k = ("double_chance", "12" if h and a else "1X" if h and d else "X2" if a and d else n, None)
                real.setdefault(k, []).append(o["price"])
    print("CHECK", ev["home_team"], "v", ev["away_team"], "credits", api.remaining, "books", len(r.get("bookmakers", [])))
    for k, c in est.items():
        if k in real: print("ROW", json.dumps([k[0], k[1], k[2], c["odds"], round(c["market_prob"], 3), round(sum(real[k]) / len(real[k]), 3), len(real[k]), c["approx_odds"]]))

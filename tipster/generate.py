"""Daily football tips generator for the Matchday Tips Android app.

Runs once a day (GitHub Actions, see .github/workflows/daily-tips.yml):

  1. Settles yesterday's slips against final scores and updates the track record.
  2. Pulls today's fixtures and bookmaker odds from The Odds API.
  3. Asks Claude (with web search for team news and form) to review the
     candidate selections and estimate how likely each one is to win.
  4. Builds three slips with the highest combined win chance that fit the
     odds targets:
        safe   - 3-5 games, total odds 3-5
        double - 1-2 games, total odds about 2
        multi  - 5-7 games, total odds 10-20
  5. Writes data/tips.json (read by the app) and data/history.json.

Environment:
  ODDS_API_KEY       required  - https://the-odds-api.com
  CLAUDE_CODE_OAUTH_TOKEN  optional - Claude subscription token from `claude setup-token`;
                     the review then runs through the Claude Code CLI
  ANTHROPIC_API_KEY  optional  - Claude API key (used instead of the token when set)
                     With neither, picks use bookmaker probabilities only.
  TIPS_TIMEZONE      optional  - default Africa/Nairobi
  TIPS_LEAGUES       optional  - "top" (default) or "all" or comma list of sport keys
"""

from __future__ import annotations

import json
import math
import os
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path
from zoneinfo import ZoneInfo

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data"
TIPS_FILE = DATA / "tips.json"
HISTORY_FILE = DATA / "history.json"

ODDS_API = "https://api.the-odds-api.com/v4"
MODEL = "claude-opus-5-5"

# Leagues used when TIPS_LEAGUES=top. Kept short so the free Odds API plan
# (500 credits a month) lasts: only leagues with games today are charged.
TOP_LEAGUES = [
    "soccer_epl",
    "soccer_uefa_champs_league",
    "soccer_spain_la_liga",
    "soccer_italy_serie_a",
    "soccer_germany_bundesliga",
    "soccer_france_ligue_one",
    "soccer_uefa_europa_league",
    "soccer_uefa_europa_conference_league",
    "soccer_netherlands_eredivisie",
    "soccer_portugal_primeira_liga",
    "soccer_efl_champ",
    "soccer_spl",
    "soccer_turkey_super_league",
    "soccer_belgium_first_div",
]

# Leagues whose games appear in the app's Watch tab.
WATCH_LEAGUES = ["soccer_uefa_champs_league", "soccer_epl"]

SLIP_SPECS = [
    {
        "id": "safe",
        "title": "Safe Picks",
        "subtitle": "3-5 games · total odds 3-5",
        "min_legs": 3, "max_legs": 5, "min_odds": 3.0, "max_odds": 5.0,
        "leg_min_odds": 1.15, "leg_max_odds": 1.75,
    },
    {
        "id": "double",
        "title": "2 Odds",
        "subtitle": "1-2 games · total odds about 2",
        "min_legs": 1, "max_legs": 2, "min_odds": 1.85, "max_odds": 2.35,
        "leg_min_odds": 1.25, "leg_max_odds": 2.35,
    },
    {
        "id": "multi",
        "title": "Multibet",
        "subtitle": "5-7 games · total odds 10-20",
        "min_legs": 5, "max_legs": 7, "min_odds": 10.0, "max_odds": 20.0,
        "leg_min_odds": 1.25, "leg_max_odds": 2.6,
    },
]


# --------------------------------------------------------------------------- #
# Odds API
# --------------------------------------------------------------------------- #

class OddsApi:
    def __init__(self, key: str):
        self.key = key
        self.remaining = None

    def get(self, path: str, **params):
        params["apiKey"] = self.key
        url = f"{ODDS_API}{path}?{urllib.parse.urlencode(params)}"
        req = urllib.request.Request(url, headers={"User-Agent": "matchday-tips/1.0"})
        for attempt in range(5):
            time.sleep(1.2)  # the free plan rejects rapid-fire requests
            try:
                with urllib.request.urlopen(req, timeout=30) as resp:
                    self.remaining = resp.headers.get("x-requests-remaining", self.remaining)
                    return json.loads(resp.read().decode())
            except urllib.error.HTTPError as e:
                body = e.read().decode(errors="replace")[:300]
                if e.code == 429 and attempt < 4:
                    time.sleep(5 * (attempt + 1))
                    continue
                raise RuntimeError(f"Odds API {path} -> HTTP {e.code}: {body}") from None


def iso(dt: datetime) -> str:
    return dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def pick_leagues(api: OddsApi, setting: str) -> list[dict]:
    sports = api.get("/sports")  # free
    soccer = [s for s in sports if s["key"].startswith("soccer_") and s.get("active")
              and not s.get("has_outrights")]
    if setting == "all":
        return soccer
    wanted = TOP_LEAGUES if setting == "top" else [k.strip() for k in setting.split(",") if k.strip()]
    order = {k: i for i, k in enumerate(wanted)}
    return sorted([s for s in soccer if s["key"] in order], key=lambda s: order[s["key"]])


def fetch_today_odds(api: OddsApi, leagues: list[dict], start: datetime, end: datetime) -> list[dict]:
    events = []
    window = {"commenceTimeFrom": iso(start), "commenceTimeTo": iso(end)}
    for lg in leagues:
        try:
            if not api.get(f"/sports/{lg['key']}/events", **window):  # free: skip empty leagues
                continue
            odds = api.get(f"/sports/{lg['key']}/odds", regions="eu", markets="h2h,totals",
                           oddsFormat="decimal", **window)
        except RuntimeError as e:
            print(f"Skipping {lg['title']}: {e}")
            continue
        for ev in odds:
            ev["league"] = lg["title"]
            events.append(ev)
    return events


# --------------------------------------------------------------------------- #
# Candidates: every reasonable selection with a market (bookmaker) probability
# --------------------------------------------------------------------------- #

# --------------------------------------------------------------------------- #
# Goals model: bookmakers' bulk odds only carry the main goals line (2.5), so
# Over/Under 1.5 and 3.5 and Both Teams To Score are priced from a Poisson
# model fitted to each match's 1X2 and Over/Under 2.5 probabilities.
# --------------------------------------------------------------------------- #

GOAL_MARGIN = 1.06  # typical bookmaker margin, so estimated odds stay realistic
MAX_GOALS = 10


def _pmf(lam: float) -> list[float]:
    out, p = [], math.exp(-lam)
    for k in range(MAX_GOALS + 1):
        out.append(p)
        p *= lam / (k + 1)
    return out


def score_probs(lh: float, la: float) -> dict:
    ph, pa = _pmf(lh), _pmf(la)
    home = draw = away = 0.0
    total = [0.0] * (2 * MAX_GOALS + 1)
    for i, x in enumerate(ph):
        for j, y in enumerate(pa):
            q = x * y
            total[i + j] += q
            if i > j:
                home += q
            elif i == j:
                draw += q
            else:
                away += q
    def over(line):
        return 1 - sum(total[: int(line) + 1])
    return {"home": home, "draw": draw, "away": away,
            "over": {1.5: over(1.5), 2.5: over(2.5), 3.5: over(3.5)},
            "btts": (1 - ph[0]) * (1 - pa[0])}


def fit_goals(ph: float, pd: float, pa: float, po25: float) -> tuple[float, float]:
    """Expected goals (home, away) that best reproduce the market probabilities."""
    def err(lh, la):
        m = score_probs(lh, la)
        return ((m["home"] - ph) ** 2 + (m["draw"] - pd) ** 2 + (m["away"] - pa) ** 2
                + (m["over"][2.5] - po25) ** 2)
    best = min(((lh / 10, la / 10) for lh in range(2, 41, 2) for la in range(2, 41, 2)),
               key=lambda g: err(*g))
    for step in (0.05, 0.01):
        lh0, la0 = best
        best = min(((lh0 + i * step, la0 + j * step) for i in range(-4, 5) for j in range(-4, 5)
                    if lh0 + i * step > 0.05 and la0 + j * step > 0.05), key=lambda g: err(*g))
    return best


def build_candidates(events: list[dict]) -> list[dict]:
    out = []
    for ev in events:
        home, away = ev["home_team"], ev["away_team"]
        h2h_probs = {"home": [], "draw": [], "away": []}
        h2h_prices = {"home": [], "draw": [], "away": []}
        totals = {}  # point -> {"over": ([p], [price]), "under": ...}

        for bm in ev.get("bookmakers", []):
            for m in bm.get("markets", []):
                outs = m.get("outcomes", [])
                if m["key"] == "h2h" and len(outs) == 3:
                    inv = sum(1 / o["price"] for o in outs)
                    for o in outs:
                        side = "home" if o["name"] == home else "away" if o["name"] == away else "draw"
                        h2h_probs[side].append((1 / o["price"]) / inv)
                        h2h_prices[side].append(o["price"])
                elif m["key"] == "totals" and len(outs) == 2:
                    point = outs[0].get("point")
                    if point is None or any(o.get("point") != point for o in outs):
                        continue
                    inv = sum(1 / o["price"] for o in outs)
                    slot = totals.setdefault(point, {"over": ([], []), "under": ([], [])})
                    for o in outs:
                        side = o["name"].lower()
                        if side in slot:
                            slot[side][0].append((1 / o["price"]) / inv)
                            slot[side][1].append(o["price"])

        base = {
            "event_id": ev["id"], "sport_key": ev["sport_key"], "league": ev["league"],
            "home": home, "away": away, "kickoff": ev["commence_time"],
        }

        def add(market, pick, label, probs, prices, approx=False, point=None):
            if len(probs) < 3:  # need a real consensus, not one odd bookmaker
                return
            p = sum(probs) / len(probs)
            price = sum(prices) / len(prices)
            cid = f"{ev['id']}|{market}|{pick}" + (f"|{point:g}" if point is not None else "")
            out.append({**base, "id": cid, "market": market, "pick": pick,
                        "label": label, "market_prob": round(p, 4), "odds": round(price, 2),
                        "approx_odds": approx, "point": point, "books": len(probs)})

        names = {"home": home, "draw": "Draw", "away": away}
        for side in ("home", "draw", "away"):
            add("h2h", side, f"{names[side]} to win" if side != "draw" else "Draw",
                h2h_probs[side], h2h_prices[side])

        for point, sides in totals.items():
            if point not in (1.5, 2.5, 3.5):  # standard lines only: no pushes, easy to find at any bookmaker
                continue
            for side in ("over", "under"):
                add("totals", side, f"{side.title()} {point:g} goals", sides[side][0], sides[side][1],
                    point=point)

        # Goals markets the bulk odds don't carry, priced from the goals model.
        main = totals.get(2.5)
        if main and len(main["over"][0]) >= 3 and all(len(h2h_probs[k]) >= 3 for k in h2h_probs):
            avg = {k: sum(v) / len(v) for k, v in h2h_probs.items()}
            po25 = sum(main["over"][0]) / len(main["over"][0])
            m = score_probs(*fit_goals(avg["home"], avg["draw"], avg["away"], po25))
            books = len(h2h_probs["home"])

            def derived(market, pick, label, prob, point=None):
                suffix = f"|{point:g}" if point is not None else ""
                out.append({**base, "id": f"{ev['id']}|{market}|{pick}{suffix}", "market": market,
                            "pick": pick, "label": label, "market_prob": round(prob, 4),
                            "odds": round(1 / (prob * GOAL_MARGIN), 2), "approx_odds": True,
                            "point": point, "books": books})

            for point in (1.5, 3.5):
                if point in totals and len(totals[point]["over"][0]) >= 3:
                    continue  # real bookmaker prices already added
                derived("totals", "over", f"Over {point:g} goals", m["over"][point], point)
                derived("totals", "under", f"Under {point:g} goals", 1 - m["over"][point], point)
            derived("btts", "yes", "Both teams to score", m["btts"])
            derived("btts", "no", "Both teams to score: No", 1 - m["btts"])

    # Keep selections that can sit on a slip: not too short, not long shots.
    return [c for c in out if 1.15 <= c["odds"] <= 2.6 and c["market_prob"] >= 0.36]


# --------------------------------------------------------------------------- #
# Claude review
# --------------------------------------------------------------------------- #

REVIEW_SCHEMA = {
    "type": "object",
    "properties": {
        "picks": {
            "type": "array",
            "items": {
                "type": "object",
                "properties": {
                    "id": {"type": "string"},
                    "win_probability": {"type": "integer"},
                    "reason": {"type": "string"},
                },
                "required": ["id", "win_probability", "reason"],
                "additionalProperties": False,
            },
        },
    },
    "required": ["picks"],
    "additionalProperties": False,
}

SYSTEM_PROMPT = """You are a careful football analyst choosing selections for daily betting slips.
The people reading your picks want them to win as often as possible, so you prefer
selections you are confident in over ones that merely pay well.

You get today's fixtures with candidate selections. Each candidate has an id, the
bookmaker consensus probability (margin removed) and average decimal odds.

Use web search to check the facts that move a result: injuries and suspensions of
key players, rotation (cup or European games either side), recent form, and
anything unusual such as a manager change or nothing to play for. For goals
picks, look at both sides' recent scoring and conceding, and missing strikers or
defenders. Search the
bigger games and any candidate you are unsure about; you do not need to search
every fixture.

Return the candidates you would back, each with your own win probability as a
whole-number percentage (1-99) and a reason of one or two short sentences a
fan would understand (name the key fact, no hype, no guarantees). The reason
must argue for that exact selection: for a goals line, say why the match will
finish over (or under) that number of goals. Leave out
anything you would not back. At most two candidates per fixture. Aim for
about 30-45 picks across as many different fixtures as you can, mixing
match-winner and goals selections, when the day has enough fixtures."""


def candidates_prompt(candidates: list[dict], today_label: str) -> str:
    by_event: dict[str, list[dict]] = {}
    for c in candidates:
        by_event.setdefault(c["event_id"], []).append(c)
    lines = []
    for evs in list(by_event.values())[:70]:
        e = evs[0]
        lines.append(f"\n{e['league']}: {e['home']} vs {e['away']} (kick-off {e['kickoff']})")
        for c in evs:
            lines.append(f"  - id={c['id']} | {c['label']} | market {c['market_prob']*100:.0f}% | odds {c['odds']}")
    return f"Today is {today_label}.\n\nFixtures and candidates:\n" + "\n".join(lines)


def claude_review(candidates: list[dict], today_label: str) -> dict[str, dict]:
    """Returns {candidate_id: {"ai_prob": float, "reason": str}}; empty if unavailable."""
    prompt = candidates_prompt(candidates, today_label)
    if os.environ.get("ANTHROPIC_API_KEY"):
        data = review_with_api(prompt)
    elif os.environ.get("CLAUDE_CODE_OAUTH_TOKEN"):
        data = review_with_claude_code(prompt)
    else:
        print("No Claude credentials set: using bookmaker probabilities only.")
        return {}
    if not data:
        return {}

    valid = {c["id"] for c in candidates}
    result = {}
    for p in data.get("picks", []):
        if p.get("id") in valid and isinstance(p.get("win_probability"), int):
            result[p["id"]] = {"ai_prob": min(max(p["win_probability"], 1), 99) / 100,
                               "reason": str(p.get("reason", "")).strip()}
    print(f"Claude backed {len(result)} of {len(candidates)} candidates.")
    return result


def parse_json_text(text: str) -> dict:
    return json.loads(text[text.find("{"): text.rfind("}") + 1])


def review_with_claude_code(prompt: str) -> dict | None:
    """Runs the review through the Claude Code CLI, signed in with a Claude
    subscription (CLAUDE_CODE_OAUTH_TOKEN). Uses the plan's usage limits."""
    cmd = [
        "claude", "-p",
        "--model", os.environ.get("TIPS_CLAUDE_MODEL", "opus"),
        "--output-format", "json",
        "--json-schema", json.dumps(REVIEW_SCHEMA),
        "--system-prompt", SYSTEM_PROMPT,
        "--allowedTools", "WebSearch",
        "--disallowedTools", "Bash", "Edit", "Write", "NotebookEdit",
    ]
    try:
        run = subprocess.run(cmd, input=prompt, capture_output=True, text=True, timeout=1500)
    except FileNotFoundError:
        print("Claude Code CLI not installed: using bookmaker probabilities only.")
        return None
    except subprocess.TimeoutExpired:
        print("Claude Code timed out: using bookmaker probabilities only.")
        return None
    try:
        out = json.loads(run.stdout)
    except json.JSONDecodeError:
        print(f"Claude Code failed (exit {run.returncode}): {(run.stderr or run.stdout)[-500:]}")
        return None
    if out.get("is_error") or run.returncode != 0:
        print(f"Claude Code reported an error: {str(out.get('result'))[:500]}")
        return None
    if isinstance(out.get("structured_output"), dict):
        return out["structured_output"]
    try:
        return parse_json_text(str(out.get("result", "")))
    except (json.JSONDecodeError, ValueError) as e:
        print(f"Could not read Claude's answer ({e}); using bookmaker probabilities only.")
        return None


def review_with_api(prompt: str) -> dict | None:
    """Runs the review on the Claude API (ANTHROPIC_API_KEY)."""
    import anthropic

    client = anthropic.Anthropic()
    messages = [{"role": "user", "content": prompt}]
    try:
        for _ in range(4):  # resume if a long web-search turn pauses
            with client.beta.messages.stream(
                model=MODEL,
                max_tokens=32000,
                betas=["server-side-fallback-2026-07-01"],
                fallbacks="default",
                system=SYSTEM_PROMPT,
                output_config={"effort": "high", "format": {"type": "json_schema", "schema": REVIEW_SCHEMA}},
                tools=[{"type": "web_search_20260318", "name": "web_search", "max_uses": 12}],
                messages=messages,
            ) as stream:
                msg = stream.get_final_message()
            if msg.stop_reason == "pause_turn":
                messages.append({"role": "assistant", "content": msg.content})
                continue
            break
        if msg.stop_reason == "refusal":
            print("Claude declined the request; using bookmaker probabilities only.")
            return None
        return parse_json_text("".join(b.text for b in msg.content if b.type == "text"))
    except anthropic.APIError as e:
        print(f"Claude API error ({type(e).__name__}): {e}; using bookmaker probabilities only.")
        return None
    except (json.JSONDecodeError, ValueError) as e:
        print(f"Could not read Claude's answer ({e}); using bookmaker probabilities only.")
        return None


# --------------------------------------------------------------------------- #
# Slip building
# --------------------------------------------------------------------------- #

def score_candidates(candidates: list[dict], review: dict[str, dict]) -> list[dict]:
    scored = []
    for c in candidates:
        r = review.get(c["id"])
        if review and not r:
            continue  # Claude reviewed the day and did not back this one
        # Blend Claude's view with the market: guards against overconfidence on
        # either side and keeps picks the bookmakers also rate.
        p = (c["market_prob"] + r["ai_prob"]) / 2 if r else c["market_prob"]
        reason = r["reason"] if r else f"Bookmakers rate this at about {c['market_prob']*100:.0f}%."
        scored.append({**c, "prob": round(p, 4), "reason": reason, "ai_prob": r and r["ai_prob"]})
    return scored


def best_slip(pool: list[dict], spec: dict, exclude: set[str]) -> list[dict] | None:
    """Slip with the highest combined win chance whose total odds fit the spec.

    Depth-first search over picks sorted by win chance, one pick per match.
    Adding a leg can only lower the combined chance, so any branch already
    below the best slip found is cut off; branches over the odds cap are too.
    """
    cands = [c for c in pool if c["event_id"] not in exclude
             and spec["leg_min_odds"] <= c["odds"] <= spec["leg_max_odds"]]
    cands.sort(key=lambda c: c["prob"], reverse=True)
    cands = cands[:45]
    lo, hi = spec["min_odds"], spec["max_odds"]
    target = math.log(math.sqrt(lo * hi))
    top_leg = max((math.log(c["odds"]) for c in cands), default=0.0)
    best: list[dict] | None = None
    best_score = -math.inf
    chosen: list[dict] = []
    events: set[str] = set()

    def dfs(start: int, log_odds: float, log_p: float):
        nonlocal best, best_score
        n = len(chosen)
        if n >= spec["min_legs"] and math.log(lo) <= log_odds <= math.log(hi):
            # Highest combined win chance; tiny nudge toward the middle of the odds range.
            score = log_p - 0.02 * abs(log_odds - target)
            if score > best_score:
                best, best_score = list(chosen), score
        if n == spec["max_legs"]:
            return
        for i in range(start, len(cands)):
            c = cands[i]
            if c["event_id"] in events:
                continue
            lo2, lp2 = log_odds + math.log(c["odds"]), log_p + math.log(c["prob"])
            if lo2 > math.log(hi) or lp2 < best_score - 0.05:
                continue
            if lo2 + (spec["max_legs"] - n - 1) * top_leg < math.log(lo):
                continue  # can't reach the minimum odds even with the longest picks left
            chosen.append(c)
            events.add(c["event_id"])
            dfs(i + 1, lo2, lp2)
            chosen.pop()
            events.discard(c["event_id"])

    dfs(0, 0.0, 0.0)
    return best


def top_games(events: list[dict]) -> list[dict]:
    """Today's Champions League and Premier League games for the Watch tab."""
    games = []
    for ev in events:
        if ev["sport_key"] not in WATCH_LEAGUES:
            continue
        prices = {"home": [], "draw": [], "away": []}
        for bm in ev.get("bookmakers", []):
            for m in bm.get("markets", []):
                if m["key"] == "h2h":
                    for o in m["outcomes"]:
                        side = ("home" if o["name"] == ev["home_team"]
                                else "away" if o["name"] == ev["away_team"] else "draw")
                        prices[side].append(o["price"])
        avg = {k: (round(sum(v) / len(v), 2) if v else None) for k, v in prices.items()}
        games.append({"eventId": ev["id"], "sportKey": ev["sport_key"], "league": ev["league"], "home": ev["home_team"],
                      "away": ev["away_team"], "kickoff": ev["commence_time"],
                      "homeOdds": avg["home"], "drawOdds": avg["draw"], "awayOdds": avg["away"]})
    games.sort(key=lambda g: (WATCH_LEAGUES.index(g["sportKey"]), g["kickoff"]))
    return games


def build_slips(pool: list[dict]) -> list[dict]:
    used: set[str] = set()
    slips = []
    for spec in SLIP_SPECS:
        legs = best_slip(pool, spec, used) or best_slip(pool, spec, set())
        slip = {"id": spec["id"], "title": spec["title"], "subtitle": spec["subtitle"],
                "legs": [], "totalOdds": None, "winChance": None, "status": "pending"}
        if legs:
            legs.sort(key=lambda c: c["kickoff"])
            used |= {c["event_id"] for c in legs}
            slip["totalOdds"] = round(math.prod(c["odds"] for c in legs), 2)
            slip["winChance"] = round(math.prod(c["prob"] for c in legs) * 100)
            slip["legs"] = [{
                "eventId": c["event_id"], "sportKey": c["sport_key"], "league": c["league"],
                "home": c["home"], "away": c["away"], "kickoff": c["kickoff"],
                "market": c["market"], "pick": c["pick"], "point": c["point"],
                "label": c["label"], "odds": c["odds"], "approxOdds": c["approx_odds"],
                "confidence": round(c["prob"] * 100), "reason": c["reason"], "result": "pending",
            } for c in legs]
        slips.append(slip)
    return slips


# --------------------------------------------------------------------------- #
# Settling past slips
# --------------------------------------------------------------------------- #

def grade_leg(leg: dict, game: dict) -> str:
    scores = {s["name"]: int(s["score"]) for s in (game.get("scores") or [])}
    if leg["home"] not in scores or leg["away"] not in scores:
        return "void"
    h, a = scores[leg["home"]], scores[leg["away"]]
    m, p = leg["market"], leg["pick"]
    if m == "h2h":
        won = (p == "home" and h > a) or (p == "away" and a > h) or (p == "draw" and h == a)
    elif m == "btts":
        won = (h > 0 and a > 0) if p == "yes" else (h == 0 or a == 0)
    elif m == "double_chance":  # older slips in history
        won = (p == "1X" and h >= a) or (p == "X2" and a >= h) or (p == "12" and h != a)
    elif m == "totals":
        goals, line = h + a, float(leg["point"])
        if goals == line:
            return "void"
        won = goals > line if p == "over" else goals < line
    else:
        return "void"
    return "won" if won else "lost"


def slip_status(legs: list[dict]) -> str:
    results = [l["result"] for l in legs]
    if not results:
        return "none"
    if "lost" in results:
        return "lost"
    if "pending" in results:
        return "pending"
    if all(r == "void" for r in results):
        return "void"
    return "won"


def settle(api: OddsApi | None, history: list[dict], now: datetime) -> None:
    pending = [(day, slip, leg) for day in history for slip in day["slips"] for leg in slip["legs"]
               if leg["result"] == "pending"
               and datetime.fromisoformat(leg["kickoff"].replace("Z", "+00:00")) < now - timedelta(hours=2, minutes=30)]
    if not pending:
        return
    games: dict[str, dict] = {}
    if api:
        for sport in sorted({leg["sportKey"] for _, _, leg in pending}):
            try:
                for g in api.get(f"/sports/{sport}/scores", daysFrom=3):
                    games[g["id"]] = g
            except RuntimeError as e:
                print(f"Could not fetch scores for {sport}: {e}")
    for _, _, leg in pending:
        g = games.get(leg["eventId"])
        kickoff = datetime.fromisoformat(leg["kickoff"].replace("Z", "+00:00"))
        if g and g.get("completed"):
            leg["result"] = grade_leg(leg, g)
            if g.get("scores"):
                sc = {s["name"]: s["score"] for s in g["scores"]}
                leg["score"] = f"{sc.get(leg['home'], '?')}-{sc.get(leg['away'], '?')}"
        elif now - kickoff > timedelta(days=3):
            leg["result"] = "void"  # postponed or no longer reported
    for day in history:
        for slip in day["slips"]:
            slip["status"] = slip_status(slip["legs"])


def track_record(history: list[dict], days: int = 30) -> dict:
    record = {"days": days, "slips": {}, "legsWon": 0, "legsLost": 0}
    for day in history[-days:]:
        for slip in day["slips"]:
            r = record["slips"].setdefault(slip["id"], {"won": 0, "lost": 0})
            if slip["status"] in ("won", "lost"):
                r[slip["status"]] += 1
            for leg in slip["legs"]:
                if leg["result"] == "won":
                    record["legsWon"] += 1
                elif leg["result"] == "lost":
                    record["legsLost"] += 1
    return record


# --------------------------------------------------------------------------- #
# Main
# --------------------------------------------------------------------------- #

def load_json(path: Path, default):
    try:
        return json.loads(path.read_text())
    except (FileNotFoundError, json.JSONDecodeError):
        return default


def main() -> int:
    tz = ZoneInfo(os.environ.get("TIPS_TIMEZONE", "Africa/Nairobi"))
    now = datetime.now(timezone.utc)
    local_today = now.astimezone(tz).date()
    # Today's card: from now until 06:00 tomorrow local time (covers late
    # kick-offs in the Americas).
    end = datetime.combine(local_today + timedelta(days=1), datetime.min.time(), tz) + timedelta(hours=6)

    key = os.environ.get("ODDS_API_KEY")
    api = OddsApi(key) if key else None
    history = load_json(HISTORY_FILE, [])

    settle(api, history, now)

    if not api:
        print("ODDS_API_KEY is not set: cannot fetch fixtures.", file=sys.stderr)
        return 1

    leagues = pick_leagues(api, os.environ.get("TIPS_LEAGUES", "top"))
    events = fetch_today_odds(api, leagues, now, end)
    candidates = build_candidates(events)
    print(f"{len(events)} fixtures, {len(candidates)} candidate selections.")

    review = claude_review(candidates, local_today.strftime("%A %d %B %Y")) if candidates else {}
    slips = build_slips(score_candidates(candidates, review))

    date_key = local_today.isoformat()
    history = [d for d in history if d["date"] != date_key]
    history.append({"date": date_key, "slips": slips})
    history = history[-60:]

    tips = {
        "date": date_key,
        "timezone": str(tz),
        "generatedAt": iso(now),
        "aiReviewed": bool(review),
        "fixturesScanned": len(events),
        "slips": slips,
        "topGames": top_games(events),
        "record": track_record(history[:-1]),
        "recent": list(reversed(history[-8:-1])),
    }
    DATA.mkdir(parents=True, exist_ok=True)
    TIPS_FILE.write_text(json.dumps(tips, indent=2, ensure_ascii=False) + "\n")
    HISTORY_FILE.write_text(json.dumps(history, indent=1, ensure_ascii=False) + "\n")
    print(f"Wrote {TIPS_FILE.relative_to(ROOT)}; Odds API credits left: {api.remaining}")
    for s in slips:
        print(f"  {s['title']}: {len(s['legs'])} legs, odds {s['totalOdds']}, win chance {s['winChance']}%")
    return 0


if __name__ == "__main__":
    sys.exit(main())

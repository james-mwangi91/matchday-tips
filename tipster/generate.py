"""Daily football tips generator for the Matchday Tips Android app.

Runs every day (GitHub Actions, see .github/workflows/daily-tips.yml). With
--if-needed it leaves tips already published for today alone and only settles
earlier days, so the schedule can try several times without changing the slips:

  1. Settles yesterday's slips against final scores and updates the track record.
  2. Pulls today's fixtures and bookmaker odds from The Odds API.
  3. Asks Claude (with web search for team news and form) to review the
     candidate selections and estimate how likely each one is to win.
  4. Builds four slips with the highest combined win chance that fit the
     odds targets:
        banker - the single safest pick at odds of about 1.35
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

# Used only when the leagues above have few games (winter and summer breaks,
# midweek), so the app is not empty. Checking for games is free; odds are not.
BACKUP_LEAGUES = [
    "soccer_fa_cup",
    "soccer_england_efl_cup",
    "soccer_africa_cup_of_nations",
    "soccer_england_league1",
    "soccer_england_league2",
    "soccer_spain_segunda_division",
    "soccer_italy_serie_b",
    "soccer_germany_bundesliga2",
    "soccer_france_ligue_two",
    "soccer_greece_super_league",
    "soccer_austria_bundesliga",
    "soccer_switzerland_superleague",
    "soccer_denmark_superliga",
    "soccer_poland_ekstraklasa",
    "soccer_australia_aleague",
    "soccer_brazil_campeonato",
    "soccer_argentina_primera_division",
    "soccer_mexico_ligamx",
    "soccer_usa_mls",
    "soccer_norway_eliteserien",
    "soccer_sweden_allsvenskan",
    "soccer_japan_j_league",
]
ENOUGH_FIXTURES = 12
MAX_BACKUP_LEAGUES = 4  # also the most leagues read for tomorrow's games on a quiet day
CREDIT_RESERVE = 40  # below this, keep the credits for the main leagues

# Leagues whose games appear in the app's Watch tab.
WATCH_LEAGUES = ["soccer_uefa_champs_league", "soccer_epl"]
UPCOMING_DAYS = 14

# "limits" are tried in order: (min legs, max legs, shortest odds, longest odds).
# The first asks for more games at shorter prices, which gets more single picks
# right at the same total odds; the looser ones are for days with few games.
# "include" reserves a place for a market when it fits, "prefer" uses one when it
# costs little. README.md has the results of replaying these rules.
MIN_WIN_PROB = 0.70  # a team is only backed to win at this chance or better
MAX_UNDERS = 1       # Under 3.5 picks allowed on one slip
RECENT_DAYS = 3      # how far back the app's Results list goes

SLIP_SPECS = [
    {
        # On 1,428 match days from July 2019 the safest pick at 1.32-1.42 won about 72%.
        # It is chosen on its own and may also be on another slip.
        "id": "banker",
        "title": "Banker of the Day",
        "subtitle": "1 game · odds about 1.35",
        "min_odds": 1.25, "max_odds": 1.5, "include": [], "shares_games": True,
        "limits": [(1, 1, 1.32, 1.42), (1, 1, 1.25, 1.5)],
    },
    {
        "id": "safe",
        "title": "Safe Picks",
        "subtitle": "3-5 games · total odds 3-5",
        "min_odds": 3.0, "max_odds": 5.0, "include": [], "may_use_tomorrow": True,
        "limits": [(5, 5, 1.15, 1.35), (4, 5, 1.15, 1.45), (3, 5, 1.15, 1.75)],
    },
    {
        "id": "double",
        "title": "2 Odds",
        "subtitle": "1-2 games · total odds about 2",
        "min_odds": 1.85, "max_odds": 2.35, "include": [],
        "prefer": [("btts", "yes", None), ("totals", "over", 2.5)],
        "limits": [(2, 2, 1.15, 1.45), (2, 2, 1.15, 1.5), (1, 2, 1.25, 2.35)],
    },
    {
        "id": "multi",
        "title": "Multibet",
        "subtitle": "5-7 games · total odds 10-20",
        "min_odds": 10.0, "max_odds": 20.0, "include": [("btts", "yes", None), ("totals", "over", 2.5)],
        "may_use_tomorrow": True, "prefer": [("totals", "over", 0.5)],
        "limits": [(7, 7, 1.02, 1.5), (6, 7, 1.02, 1.6), (5, 7, 1.02, 2.6)],
    },
]
INCLUDE_ODDS = (1.02, 1.8)  # prices allowed for a reserved or preferred pick
# "prefer" uses the first of its markets that fits, as long as the slip keeps this
# share of its best win chance. On 480 past match days that put GG on two thirds of
# the 2 Odds slips (from 4%) with no measurable change in how often picks won.
PREFER_FLOOR = 0.94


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


def pick_leagues(sports: list[dict], setting: str) -> list[dict]:
    soccer = [s for s in sports if s["key"].startswith("soccer_") and s.get("active")
              and not s.get("has_outrights")]
    if setting == "all":
        return soccer
    wanted = TOP_LEAGUES if setting == "top" else [k.strip() for k in setting.split(",") if k.strip()]
    order = {k: i for i, k in enumerate(wanted)}
    return sorted([s for s in soccer if s["key"] in order], key=lambda s: order[s["key"]])


def fetch_today_odds(api: OddsApi, leagues: list[dict], start: datetime, end: datetime,
                     max_leagues: int | None = None, enough: int | None = None) -> list[dict]:
    """Odds for every game in the window. With max_leagues / enough, stops after
    that many leagues with games, or once that many games are found."""
    events = []
    charged = checked = 0
    window = {"commenceTimeFrom": iso(start), "commenceTimeTo": iso(end)}
    for lg in leagues:
        if (max_leagues is not None and charged >= max_leagues) or (enough is not None and len(events) >= enough):
            break
        checked += 1
        try:
            if not api.get(f"/sports/{lg['key']}/events", **window):  # free: skip empty leagues
                continue
            odds = api.get(f"/sports/{lg['key']}/odds", regions="eu", markets="h2h,totals",
                           oddsFormat="decimal", **window)
        except RuntimeError as e:
            print(f"Skipping {lg['title']}: {e}")
            continue
        charged += 1
        print(f"{lg['title']}: {len(odds)} games")
        for ev in odds:
            ev["league"] = lg["title"]
            events.append(ev)
    print(f"Checked {checked} of {len(leagues)} leagues in season: {', '.join(lg['key'][7:] for lg in leagues)}")
    return events


# --------------------------------------------------------------------------- #
# Candidates: every reasonable selection with a market (bookmaker) probability
# --------------------------------------------------------------------------- #

# --------------------------------------------------------------------------- #
# Goals model: bookmakers' bulk odds only carry the main goals line (2.5), so
# Over/Under 1.5 and 3.5 and Both Teams To Score are priced from a Poisson
# model fitted to each match's 1X2 and Over/Under 2.5 probabilities.
# --------------------------------------------------------------------------- #

# Bookmaker margins, so estimated odds match what bookmakers really offer. Set
# from real prices for six matches on 29 December 2026; the estimates were then
# within about 2% of them.
GOAL_MARGIN = 1.06
LINE_MARGINS = {("over", 0.5): 1.135, ("over", 1.5): 1.085, ("under", 3.5): 1.05, "btts": 1.075}
MAX_GOALS = 10
GOAL_PICKS = [("over", 0.5), ("over", 1.5), ("over", 2.5), ("over", 3.5), ("under", 3.5)]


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
            "over": {0.5: over(0.5), 1.5: over(1.5), 2.5: over(2.5), 3.5: over(3.5)},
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


# How often each kind of pick really lands compared with its margin-free
# bookmaker probability: logit(real) = a + b * logit(bookmaker). Fitted on 2019-23
# results from 11 leagues and checked on the seasons after that. Favourites land
# a little more often than their odds say; the goals model underrates BTTS.
CALIBRATION = {
    "win": (0.053, 1.068), "double_chance": (-0.044, 1.071), "btts": (0.068, 1.047),
    ("over", 0.5): (-0.239, 1.102), ("over", 1.5): (-0.042, 1.085), ("over", 2.5): (-0.006, 1.092), ("over", 3.5): (0.083, 1.233),
    ("under", 3.5): (-0.062, 1.092),
}


def calibrated(key, p: float) -> float:
    if key not in CALIBRATION or not 0 < p < 1:
        return p
    a, b = CALIBRATION[key]
    return 1 / (1 + math.exp(-(a + b * math.log(p / (1 - p)))))


def fair_price(p: float, margin: float = GOAL_MARGIN) -> float:
    """A bookmaker-like price for a pick with chance p. The margin is spread the
    way bookmakers do it: small on near-certain picks, larger on long shots."""
    lo, hi = 0.3, 1.0
    for _ in range(40):
        k = (lo + hi) / 2
        lo, hi = (k, hi) if p ** k + (1 - p) ** k > margin else (lo, k)
    return 1 / p ** lo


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
            key = (pick, point) if market == "totals" else "win"
            p = calibrated(key, sum(probs) / len(probs))
            price = sum(prices) / len(prices)
            cid = f"{ev['id']}|{market}|{pick}" + (f"|{point:g}" if point is not None else "")
            out.append({**base, "id": cid, "market": market, "pick": pick,
                        "label": label, "market_prob": round(p, 4), "odds": round(price, 2),
                        "approx_odds": approx, "point": point, "books": len(probs)})

        for side, name in (("home", home), ("away", away)):
            add("h2h", side, f"{name} to win", h2h_probs[side], h2h_prices[side])

        # Double chance, priced from the match-result odds (its own market isn't in
        # the bulk odds, so these prices are estimates too).
        if all(len(h2h_probs[k]) >= 3 for k in h2h_probs):
            avg_p = {k: sum(v) / len(v) for k, v in h2h_probs.items()}
            avg_o = {k: sum(v) / len(v) for k, v in h2h_prices.items()}
            for pick, a, b, label in (("1X", "home", "draw", f"{home} or draw"),
                                      ("X2", "away", "draw", f"{away} or draw"),
                                      ("12", "home", "away", f"{home} or {away} (no draw)")):
                out.append({**base, "id": f"{ev['id']}|double_chance|{pick}", "market": "double_chance",
                            "pick": pick, "label": label,
                            "market_prob": round(calibrated("double_chance", avg_p[a] + avg_p[b]), 4),
                            "odds": round(1 / (1 / avg_o[a] + 1 / avg_o[b]), 2), "approx_odds": True,
                            "point": None, "books": len(h2h_probs["home"])})

        for point, sides in totals.items():
            for side in ("over", "under"):
                if (side, point) not in GOAL_PICKS:
                    continue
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
                key = "btts" if market == "btts" else (pick, point)
                prob = calibrated(key, prob)
                price = fair_price(prob, LINE_MARGINS.get(key, GOAL_MARGIN))
                suffix = f"|{point:g}" if point is not None else ""
                out.append({**base, "id": f"{ev['id']}|{market}|{pick}{suffix}", "market": market,
                            "pick": pick, "label": label, "market_prob": round(prob, 4),
                            "odds": round(price, 2), "approx_odds": True,
                            "point": point, "books": books})

            for side, point in GOAL_PICKS:
                if point in totals and len(totals[point]["over"][0]) >= 3:
                    continue  # real bookmaker prices already added
                over = m["over"][point]
                derived("totals", side, f"{side.title()} {point:g} goals", over if side == "over" else 1 - over, point)
            derived("btts", "yes", "GG (both teams to score)", m["btts"])

    # Keep selections that can sit on a slip: not too short, not long shots, and
    # only strong favourites to win.
    return [c for c in out
            if (1.02 if c["point"] == 0.5 else 1.15) <= c["odds"] <= 2.6 and c["market_prob"] >= 0.36
            and (c["market"] != "h2h" or c["market_prob"] >= MIN_WIN_PROB)]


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
finish over (or under) that number of goals. Leave out anything you would not
back.

The only markets are over 0.5, 1.5, 2.5 and 3.5 goals, under 3.5 goals, double
chance (1X, X2, 12), both teams to score (GG) and a team to win. A win is only
offered for a team with at least a 70% chance; back it only if you agree.

The slips are built from many short-priced picks, so most of your picks should
have odds of 1.15 to 1.50. Cover as many different fixtures as you can, with at
most four candidates per fixture; aim for 45-60 picks when the day has enough
games. Give most weight to goals (over and GG) and double chance: a slip may
hold only one under 3.5, so back an under only where it is clearly the best pick
of the game. Always include the GG and Over 2.5 picks you rate best, up to odds
of about 1.80. Keep each probability honest: a pick you give 75% should win
about three times in four."""


def candidates_prompt(candidates: list[dict], today_label: str) -> str:
    quiet_day = len({c["event_id"] for c in candidates if not c.get("tomorrow")}) < ENOUGH_FIXTURES
    has_tomorrow = any(c.get("tomorrow") for c in candidates)
    by_event: dict[str, list[dict]] = {}
    for c in candidates:
        by_event.setdefault(c["event_id"], []).append(c)
    lines = []
    for evs in list(by_event.values())[:70]:
        e = evs[0]
        lines.append(f"\n{e['league']}: {e['home']} vs {e['away']} "
                     f"({'TOMORROW, ' if e.get('tomorrow') else ''}kick-off {e['kickoff']})")
        for c in evs:
            lines.append(f"  - id={c['id']} | {c['label']} | market {c['market_prob']*100:.0f}% | odds {c['odds']}")
    quiet = ""
    if quiet_day:
        quiet = ("\n\nFew fixtures today" + (", so some of tomorrow's are listed too" if has_tomorrow else "")
                 + ". The limits on picks per fixture and on odds do not "
                 "apply today. Rate every candidate, at any price, and leave out only those your research argues "
                 "against. Slips need a choice of prices from about 1.2 to 2.0. Stay just as honest about "
                 "the probabilities.")
    return f"Today is {today_label}.{quiet}\n\nFixtures and candidates:\n" + "\n".join(lines)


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
        if c["market"] == "h2h" and p < MIN_WIN_PROB:
            continue  # Claude's view brought it under the bar
        reason = r["reason"] if r else f"Bookmakers rate this at about {c['market_prob']*100:.0f}%."
        scored.append({**c, "prob": round(p, 4), "reason": reason, "ai_prob": r and r["ai_prob"]})
    return scored


def _best_fit(pool: list[dict], exclude: set[str], limits: tuple, lo: float, hi: float) -> list[dict] | None:
    """Picks with the highest combined win chance whose odds multiply to lo..hi,
    one per match. Works match by match, keeping the best set of picks for each
    (number of legs, total odds, number of Unders) reached so far."""
    min_legs, max_legs, leg_lo, leg_hi = limits
    by_event: dict[str, list[tuple]] = {}
    for c in pool:
        if c["event_id"] not in exclude and leg_lo <= c["odds"] <= leg_hi:
            under = c["market"] == "totals" and c["pick"] == "under"
            by_event.setdefault(c["event_id"], []).append((math.log(c["odds"]), math.log(c["prob"]), under, c))
    log_lo, log_hi = math.log(lo) - 1e-9, math.log(hi) + 1e-9
    best: list[dict[tuple, tuple]] = [{} for _ in range(max_legs + 1)]
    best[0][0, 0] = (0.0, 0.0, 0, ())
    for options in by_event.values():
        for n in range(max_legs - 1, -1, -1):  # downwards, so a match is used once
            for log_p, log_odds, unders, legs in list(best[n].values()):
                for o, p, under, c in options:
                    if log_odds + o > log_hi or unders + under > MAX_UNDERS:
                        continue
                    slot = (int((log_odds + o) * 200), unders + under)
                    old = best[n + 1].get(slot)
                    if old is None or log_p + p > old[0]:
                        best[n + 1][slot] = (log_p + p, log_odds + o, unders + under, legs + (c,))
    fits = [v for n in range(min_legs, max_legs + 1) for v in best[n].values() if v[1] >= log_lo]
    return list(max(fits, key=lambda v: v[0])[3]) if fits else None


def best_slip(pool: list[dict], spec: dict, exclude: set[str], limits: tuple,
              include: list[tuple]) -> list[dict] | None:
    """Best slip for these limits holding one pick from each market in include."""
    def fill(todo, taken, limits, lo, hi):
        if not todo:
            return _best_fit(pool, exclude | taken, limits, lo, hi)
        options = [c for c in pool if (c["market"], c["pick"], c["point"]) == todo[0]
                   and c["event_id"] not in exclude | taken
                   and INCLUDE_ODDS[0] <= c["odds"] <= INCLUDE_ODDS[1]]
        options.sort(key=lambda c: c["prob"], reverse=True)
        found = []
        for c in options[:5]:
            rest = fill(todo[1:], taken | {c["event_id"]},
                        (limits[0] - 1, limits[1] - 1, *limits[2:]), lo / c["odds"], hi / c["odds"])
            if rest is not None:
                found.append([c, *rest])
        return max(found, key=lambda legs: math.prod(x["prob"] for x in legs), default=None)

    return fill(include, set(), limits, spec["min_odds"], spec["max_odds"])


def find_slip(pool: list[dict], spec: dict, used: set[str]) -> list[dict] | None:
    """Tries fresh matches before reusing ones already on another slip, all the
    reserved markets before some of them, and strict limits before loose ones."""
    wanted = [spec["include"]] + [[m] for m in spec["include"] if len(spec["include"]) > 1]
    if spec["include"]:
        wanted.append([])
    for exclude in ((used, set()) if used else (set(),)):
        for include in wanted:
            # Reserved places only with the first two limits; the loosest is a last resort.
            for limits in spec["limits"][:2] if include else spec["limits"]:
                legs = best_slip(pool, spec, exclude, limits, include)
                if legs:
                    return preferred_slip(pool, spec, exclude, include, legs)
    return None


def preferred_slip(pool: list[dict], spec: dict, exclude: set[str], include: list[tuple],
                   legs: list[dict]) -> list[dict]:
    """The slip with a preferred market on it, if that costs little win chance."""
    floor = PREFER_FLOOR * math.prod(c["prob"] for c in legs)
    for market in spec.get("prefer", []):
        for limits in spec["limits"][:2]:
            other = best_slip(pool, spec, exclude, limits, include + [market])
            if other and math.prod(c["prob"] for c in other) >= floor:
                return other
    return legs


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


def upcoming_games(api: OddsApi, start: datetime) -> list[dict] | None:
    """Big games of the coming days for the Watch tab, or None if they can't be
    read. The fixture list costs no credits."""
    titles = {"soccer_uefa_champs_league": "UEFA Champions League", "soccer_epl": "EPL"}
    games = []
    for key in WATCH_LEAGUES:
        try:
            for ev in api.get(f"/sports/{key}/events", commenceTimeFrom=iso(start),
                              commenceTimeTo=iso(start + timedelta(days=UPCOMING_DAYS))):
                games.append({"eventId": ev["id"], "sportKey": key, "league": titles[key], "home": ev["home_team"],
                              "away": ev["away_team"], "kickoff": ev["commence_time"]})
        except RuntimeError as e:
            print(f"Could not read upcoming games for {key}: {e}")
            return None
    games.sort(key=lambda g: g["kickoff"])
    return games


def build_slips(pool: list[dict]) -> list[dict]:
    """Every slip uses today's games; those that may, add tomorrow's when today
    has too few to fill them."""
    today = [c for c in pool if not c.get("tomorrow")]
    used: set[str] = set()
    slips = []
    for spec in SLIP_SPECS:
        legs = find_slip(today, spec, used)
        if not legs and spec.get("may_use_tomorrow") and len(pool) > len(today):
            legs = find_slip(pool, spec, used)
        slip = {"id": spec["id"], "title": spec["title"], "subtitle": spec["subtitle"],
                "legs": [], "totalOdds": None, "winChance": None, "status": "pending"}
        if legs:
            legs.sort(key=lambda c: c["kickoff"])
            if not spec.get("shares_games"):
                used |= {c["event_id"] for c in legs}
            slip["totalOdds"] = round(math.prod(c["odds"] for c in legs), 2)
            slip["winChance"] = round(math.prod(c["prob"] for c in legs) * 100)
            slip["legs"] = [{
                "eventId": c["event_id"], "sportKey": c["sport_key"], "league": c["league"],
                "home": c["home"], "away": c["away"], "kickoff": c["kickoff"],
                "market": c["market"], "pick": c["pick"], "point": c["point"],
                "label": c["label"], "odds": c["odds"], "approxOdds": c["approx_odds"],
                "confidence": round(c["prob"] * 100), "marketProb": round(c["market_prob"] * 100),
                "aiProb": round(c["ai_prob"] * 100) if c["ai_prob"] else None, "reason": c["reason"], "result": "pending",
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
    elif m == "double_chance":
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


def recent_days(history: list[dict], today) -> list[dict]:
    """Finished days for the app's Results list, newest first."""
    oldest = (today - timedelta(days=RECENT_DAYS)).isoformat()
    return [d for d in reversed(history) if oldest <= d["date"] < today.isoformat()]


def track_record(history: list[dict], days: int = 30) -> dict:
    record = {"days": days, "slips": {}, "legsWon": 0, "legsLost": 0}
    picks = {}  # a pick on several slips, or on two days' slips, counts once
    for day in history[-days:]:
        for slip in day["slips"]:
            r = record["slips"].setdefault(slip["id"], {"won": 0, "lost": 0})
            if slip["status"] in ("won", "lost"):
                r[slip["status"]] += 1
            for leg in slip["legs"]:
                picks[leg["eventId"], leg["market"], leg["pick"], leg["point"]] = leg["result"]
    record["legsWon"] = sum(r == "won" for r in picks.values())
    record["legsLost"] = sum(r == "lost" for r in picks.values())
    return record


# --------------------------------------------------------------------------- #
# Main
# --------------------------------------------------------------------------- #

def load_json(path: Path, default):
    try:
        return json.loads(path.read_text())
    except (FileNotFoundError, json.JSONDecodeError):
        return default


def write_json(path: Path, data, indent: int) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=indent, ensure_ascii=False) + "\n")


def already_published(tips: dict, date_key: str) -> bool:
    """True when today's card is out and has nothing to gain from another try."""
    return tips.get("date") == date_key and (tips.get("aiReviewed") or not tips.get("fixturesScanned"))


def main(argv: list[str] | None = None) -> int:
    if_needed = "--if-needed" in (sys.argv[1:] if argv is None else argv)
    tz = ZoneInfo(os.environ.get("TIPS_TIMEZONE", "Africa/Nairobi"))
    now = datetime.now(timezone.utc)
    local_today = now.astimezone(tz).date()
    # Today's card: from now until 06:00 tomorrow local time (covers late
    # kick-offs in the Americas).
    end = datetime.combine(local_today + timedelta(days=1), datetime.min.time(), tz) + timedelta(hours=6)

    key = os.environ.get("ODDS_API_KEY")
    api = OddsApi(key) if key else None
    history = load_json(HISTORY_FILE, [])

    date_key = local_today.isoformat()
    published = load_json(TIPS_FILE, {})
    if if_needed and already_published(published, date_key):
        earlier = [d for d in history if d["date"] != date_key]
        settle(api, earlier, now)
        published["record"] = track_record(earlier)
        published["recent"] = recent_days(earlier, local_today)
        if api and (games := upcoming_games(api, end)) is not None:
            published["upcoming"] = games
        write_json(TIPS_FILE, published, 2)
        write_json(HISTORY_FILE, history, 1)
        print(f"Tips for {date_key} are already published; only checked earlier results.")
        return 0

    settle(api, history, now)

    if not api:
        print("ODDS_API_KEY is not set: cannot fetch fixtures.", file=sys.stderr)
        return 1

    setting = os.environ.get("TIPS_LEAGUES", "top")
    sports = api.get("/sports")  # free
    events = fetch_today_odds(api, pick_leagues(sports, setting), now, end)
    tomorrow = []
    if setting != "all" and len(events) < ENOUGH_FIXTURES:
        def credits_left():
            return int(float(api.remaining or 0)) >= CREDIT_RESERVE

        backup = pick_leagues(sports, ",".join(BACKUP_LEAGUES))
        seen = {lg["key"] for lg in backup} | set(TOP_LEAGUES)
        backup += [lg for lg in pick_leagues(sports, "all") if lg["key"] not in seen]
        if setting != "top":
            backup = []  # the leagues were chosen by hand
        if backup and credits_left():
            print(f"Only {len(events)} fixtures in the main leagues; looking at more leagues.")
            events += fetch_today_odds(api, backup, now, end, MAX_BACKUP_LEAGUES, ENOUGH_FIXTURES - len(events))
        if len(events) < ENOUGH_FIXTURES and credits_left():
            print(f"Only {len(events)} fixtures today; looking at tomorrow's.")
            tomorrow = fetch_today_odds(api, pick_leagues(sports, setting) + backup, end, end + timedelta(days=1),
                                        MAX_BACKUP_LEAGUES, ENOUGH_FIXTURES)
            have = {ev["id"] for ev in events}
            tomorrow = [ev for ev in tomorrow if ev["id"] not in have]
    candidates = build_candidates(events) + [{**c, "tomorrow": True} for c in build_candidates(tomorrow)]
    print(f"{len(events)} fixtures today, {len(tomorrow)} from tomorrow, {len(candidates)} candidate selections.")

    review = claude_review(candidates, local_today.strftime("%A %d %B %Y")) if candidates else {}
    scored = score_candidates(candidates, review)
    if len(events) < ENOUGH_FIXTURES:  # few enough to show in the log
        for c in candidates:
            mine = next((x for x in scored if x["id"] == c["id"]), None)
            print(f"  {'TOMORROW ' if c.get('tomorrow') else ''}{c['home']} v {c['away']} | {c['label']} | {c['odds']} | market {c['market_prob']:.0%} | "
                  + (f"used at {mine['prob']:.0%}" if mine else "not backed"))
    slips = build_slips(scored)

    history = [d for d in history if d["date"] != date_key]
    history.append({"date": date_key, "slips": slips})
    history = history[-60:]

    tips = {
        "date": date_key,
        "timezone": str(tz),
        "generatedAt": iso(now),
        "aiReviewed": bool(review),
        "fixturesScanned": len(events) + len(tomorrow),
        "slips": slips,
        "topGames": top_games(events),
        "upcoming": upcoming_games(api, end) or [],
        "record": track_record(history[:-1]),
        "recent": recent_days(history, local_today),
    }
    write_json(TIPS_FILE, tips, 2)
    write_json(HISTORY_FILE, history, 1)
    print(f"Wrote {TIPS_FILE.relative_to(ROOT)}; Odds API credits left: {api.remaining}")
    for s in slips:
        print(f"  {s['title']}: {len(s['legs'])} legs, odds {s['totalOdds']}, win chance {s['winChance']}%")
    return 0


if __name__ == "__main__":
    sys.exit(main())

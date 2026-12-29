# Matchday Tips (Android)

An Android app that shows AI-picked football tips for the day, in four slips:

| Tab | Games | Total odds |
|---|---|---|
| **Banker of the Day** | 1 | about 1.35 |
| **Safe** | 3–5 | 3–5 |
| **2 Odds** | 1–2 | about 2 |
| **Multi** | 5–7 | 10–20 |

The app also has a **Results** tab with a 30-day track record, a **Top Game** card with a
"Watch live" link you control, and an **ad banner** you can switch on later.

## How it works

```
GitHub Actions (every day, first try 00:23 Nairobi)
  └─ tipster/generate.py
       1. settles yesterday's slips against final scores
       2. pulls today's fixtures + bookmaker odds (The Odds API)
       3. Claude reviews the candidates, searching the web for injuries,
          rotation and form, and gives its own win probability per pick
       4. builds each slip to have the highest combined win chance that
          still fits its odds target
       5. commits data/tips.json  ──►  the app downloads it
```

The app holds no API keys. It just reads `data/tips.json` and `data/config.json`.

**Markets**: Over 0.5, 1.5, 2.5 and 3.5, Under 3.5, double chance (1X, X2, 12), GG (both teams to
score), and a win for a team with at least a 70% chance. A slip holds at most one Under 3.5. The
Multibet keeps a place for a GG and an Over 2.5 pick and usually one Over 0.5; 2 Odds uses GG when
it costs little win chance. Change these in `SLIP_SPECS`, `MIN_WIN_PROB` and `MAX_UNDERS` in
`tipster/generate.py`.

**Prices**: ones marked "~" are estimates; the free odds feed only carries match winner and Over/Under
2.5. Checked against real prices for six matches on 29 December 2026, they were within about 3%.

**Results list**: shows the last 3 days (`RECENT_DAYS`); the win rates cover 30.

**Quiet days**: when the 14 main leagues have fewer than 12 games, up to 4 more leagues
with games that day are added. If there are still fewer than 12,
Safe and Multibet may add tomorrow's games; the Banker and 2 Odds always use today's.

**Late runs**: GitHub can start scheduled jobs hours late, so there are four tries a day. The
first to get through publishes the tips; the others only check earlier results.

Win probability per pick = average of the bookmakers' probability (margin removed) and
Claude's estimate. Claude only gets to *veto* or *back* picks, so its mistakes are
damped by the market and vice versa.

## Setup (one time)

1. **Odds API key**: sign up at the-odds-api.com. A daily run costs about 2 credits per league
   with games that day (roughly 10-25 credits), plus a few for checking results. The free plan
   (500 credits a month) can run short in busy months; the $30 plan (20,000 credits) covers
   the top leagues easily and also `TIPS_LEAGUES=all` for every league in the world.
2. **Claude**, pick one:
   - **Your Claude subscription (Pro/Max)**: install Claude Code on your computer, run
     `claude setup-token` in a terminal and copy the token it prints. Runs use your plan's
     usage limits. Subscriptions are for personal use, so switch to an API key before
     the app goes public.
   - **Claude API key**: platform.claude.com → Billing (add credit) → API Keys → Create Key.
3. In GitHub → repo **Settings → Secrets and variables → Actions**, add the secret
   `ODDS_API_KEY`, plus either `CLAUDE_CODE_OAUTH_TOKEN` (subscription) or
   `ANTHROPIC_API_KEY` (API key; used when both are set).
   Optional variables: `TIPS_TIMEZONE` (default `Africa/Nairobi`), `TIPS_LEAGUES`
   (`top`, `all`, or a comma list of Odds API sport keys).
4. Run **Actions → Matchday Tips - daily AI tips → Run workflow** once to publish today's tips.
   After that it runs every day on its own (scheduled runs only fire from the default branch).

## Get the APK

Every push that changes `android/` builds the app. The newest test build is always at
https://github.com/james-mwangi91/matchday-tips/releases/download/test-build/matchday-tips.apk
(open it on your phone and allow "install unknown apps"; uninstall the old version first).

For the Play Store you need a signed release build. Create a keystore once
(Android Studio → Build → Generate Signed Bundle), then add these repo secrets:
`KEYSTORE_BASE64` (output of `base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`. The workflow then also produces a signed `.aab` for Play Console.

To open the project in Android Studio: **File → Open → `android`**.

## Day-to-day controls: `data/config.json`

Edit this file on GitHub (pencil icon) and the app picks it up on next refresh, no new release needed.

```json
{
  "notice": "Optional message shown at the top of the app",
  "watchAll": {
    "enabled": true,
    "url": "https://…your DStv link…",
    "buttonText": "Watch on DStv"
  },
  "live": [
    {
      "enabled": true,
      "title": "Arsenal vs Chelsea",
      "competition": "Premier League",
      "kickoff": "2026-12-13T17:30:00Z",
      "url": "https://…",
      "buttonText": "Watch live"
    }
  ],
  "ads": { "enabled": false, "bannerUnitId": "ca-app-pub-…/…" }
}
```

- **Watch tab**: lists today's Champions League and Premier League games automatically.
  "LIVE" is judged by the clock (kick-off plus about two hours): there is no live score feed.
  Upcoming games come from the tips job, and "Notify" sets a reminder 15 minutes before kick-off.
  - `watchAll` puts one button (e.g. "Watch on DStv") on **every** game. Set it once; no daily edits.
  - `live` is optional: a featured card at the top, and a game-specific link for any game whose
    teams appear in its `title` (it overrides `watchAll` for that game).
  - Use only licensed streams (e.g. DStv, where each viewer signs in with their own subscription).
    Google Play removes apps that link to pirated streams.
- **Ads**: once you have downloads, create an AdMob account, add the app, then:
  put your **AdMob app id** in `android/gradle.properties` (`admobAppId`) and release a new build,
  and put your **banner unit id** in `config.json` with `enabled: true`. Until then keep
  Google's test ids, which are already filled in.

## Where the data is served from

`android/gradle.properties` → `tipsDataUrl`. It points at this repo's `data/`
folder on GitHub. If you move the project to another repo or branch,
change that URL and rebuild.

## Honest expectations

Replayed on 260 match days since July 2019, using bookmaker probabilities only, the current rules got
**72% of single picks** right (74% since July 2023). Whole slips won at about the rate their odds
imply: Banker 73%, Safe 26%, 2 Odds 50%, Multibet 9%.

No model can make accumulators win most of the time. Each extra game multiplies the risk:
four 80% picks together win only about 41% of the time. The app shows a **win chance** for each
slip and keeps a public **track record** so you and your users can judge it on results.

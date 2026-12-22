# CryptoLabs Live Crypto Feed

Real-time crypto market dashboard built with **Vaadin Flow 24** and **Spring Boot 3.5** (Java 21).

- Live 24h tickers for a configurable list of pairs, streamed from Kraken's public WebSocket v2 API (no API key), priced in EUR
- Server push: one shared feed, and each browser gets one snapshot per second however busy the market is
- Grid with price-tick colouring, 24h change badges, high/low, volume and an inline SVG sparkline
- Detail panel with a live area chart and 24h stats for the selected pair
- KPI tiles: pairs tracked, top gainer and loser, and market breadth
- Search plus a per-session watchlist (star a pair, then filter with "Watchlist only")
- Auto-reconnect with exponential backoff, plus a stale-stream watchdog
- `/actuator/health` reports feed state, last tick and viewer count
- `simulated` provider for offline dev and demos

## Run

```bash
mvn                 # = mvn spring-boot:run, opens http://localhost:8080
```

Offline / demo mode:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--cryptofeed.provider=simulated
```

Production build:

```bash
mvn -Pproduction package
java -jar target/crypto-feed-1.0.0-SNAPSHOT.jar
# or
docker build -t crypto-feed . && docker run -p 8080:8080 crypto-feed
```

## Configuration (`application.properties`)

| Property | Default | Meaning |
|---|---|---|
| `cryptofeed.provider` | `kraken` | `kraken` or `simulated` |
| `cryptofeed.symbols` | All ~460 Kraken EUR crypto pairs, by volume | Comma-separated pairs, written `BTCEUR` or `BTC/EUR` |
| `cryptofeed.kraken-url` | `wss://ws.kraken.com/v2` | Kraken's public WebSocket v2 endpoint |
| `cryptofeed.ui-refresh-ms` | `1000` | Push interval, which is also the chart sample interval |
| `cryptofeed.history-size` | `300` | Points kept per pair (300 × 1 s = 5 min) |
| `cryptofeed.stale-after-seconds` | `30` | Force a reconnect after this long with no data |

### Database

The app connects to PostgreSQL via Spring Data JPA. Set these as environment variables, or locally in a git-ignored `.env` file in the working directory (`KEY=value` lines):

| Variable | Default | Meaning |
|---|---|---|
| `DB_PASSWORD` | none (required) | Database password. Never commit it |
| `DB_URL` | the Render `mycryptos` database (`sslmode=require`) | JDBC URL |
| `DB_USERNAME` | `mycryptos_user` | Database user |

`/actuator/health` now includes a `db` check.

The schema is managed by Flyway (`src/main/resources/db/migration`). Hibernate only validates it, so a schema change means adding a new `V<n>__description.sql` file.

### Portfolio

The dashboard has two tabs: **Market** (the live feed) and **Portfolio**. Signed-in users record how much of each coin they own (table `holding`, one row per user and asset). The tab shows, at live prices:

- the **total balance** in EUR, the **24h change** in value and percent (each pair's open price 24h ago × the quantity), the number of assets and the largest holding
- a grid per asset with quantity, price, value, 24h change and share of the balance, and **Buy** / **Sell** buttons on each row. They open a dialog showing what you hold, the live price and an estimated value, and Sell has a **Max** button
- **Buy** adds the entered amount to a holding and **Sell** subtracts it. Selling everything closes the holding, and you can't sell more than you hold. Holding rows are locked during a trade, so simultaneous trades from several tabs can't lose updates

You can hold any base asset of a tracked `…EUR` pair. Anonymous visitors see a sign-in prompt on this tab.

### Users and sign-in

- The live feed (`/`) is public, and signing in is optional. The header shows **Sign in** for visitors and the username plus **Sign out** for signed-in users. After sign-in (and sign-out) you land on the feed. New users register at `/register` with the `USER` role.
- The sign-in page (`/login`) has **Log in** and **Register** side by side. Register opens `/register`.
- Clicking your username in the header opens your **profile** (`/profile`, signed-in users only). It shows your account details (username, email, role, member since, number of portfolio assets) and lets you change your email or password. Both changes require your current password. Usernames can't be changed, because the sign-in token is tied to them. A password change doesn't sign out your other devices: tokens already issued stay valid until they expire.
- Passwords are stored as BCrypt hashes in the `app_user` table.
- At startup an `ADMIN` account is created if it doesn't exist yet: `admin` / `admin@mail.com` / `password`, overridable with `ADMIN_USERNAME`, `ADMIN_EMAIL` and `ADMIN_PASSWORD`. An existing account is never changed, so a password you set later is kept. **Set `ADMIN_PASSWORD` on any public deployment.**
- Sign-in is stateless: Spring Security plus Vaadin issue a signed JWT (HS256) in a pair of cookies, valid for **7 days** (`SecurityConfig.TOKEN_VALIDITY`). Logins survive restarts and redeploys.
- `JWT_SECRET` (required) is the signing key: at least 32 random bytes as base64 or URL-safe base64 (`openssl rand -base64 32`, or Render's **Generate** button), or a random text of 32+ characters. Set it in `.env` locally and as an environment variable on Render. Anyone who has it can forge a login, and changing it signs everyone out.

## Architecture

```
KrakenMarketFeed ──ticks──▶ TickerService ──1 snapshot/s──▶ DashboardView (per browser tab, via @Push)
 (java.net.http WebSocket)    latest + ring-buffer history      Grid · MarketDetail · StatCards
SimulatedMarketFeed ─────────┘          │
                                        └──▶ FeedHealthIndicator (/actuator/health)
```

- `market/`: feed abstraction, Kraken client and parser, simulator, the `TickerService` hub
- `ui/`: Vaadin view and components. Charts are SVG generated on the server, so no Vaadin Charts licence is needed
- To add an exchange, implement `MarketFeed` and add a case in `FeedConfig`
- Coin icons live in `src/main/resources/META-INF/resources/coins/` as `<base>.png` or `<base>.webp` (lowercase, e.g. `btc.png`); PNG wins if both exist. Most PNGs come from Binance's asset logos, the WebP files from Kraken's (`https://assets.kraken.com/marketing/web/icons-uni-webp/s_<base>.webp`). A pair with no icon shows a letter badge, so when you add a symbol, add its icon too

## Notes for commercial use

- Kraken names Bitcoin `XBT` and Dogecoin `XDG` in its REST API, but the WebSocket v2 API (and this app) use `BTC` and `DOGE`.
- If you redistribute exchange data to paying customers, check that exchange's market-data terms. Many exchanges require a licence for redistribution.
- The watchlist is kept in the HTTP session. For accounts that persist across sessions, back it with a database and add Spring Security.

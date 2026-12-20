# CryptoLabs Live Crypto Feed

Real-time crypto market dashboard built with **Vaadin Flow 24** and **Spring Boot 3.5** (Java 21).

- Live 24h tickers for a configurable list of pairs, streamed from Binance's public market-data WebSocket (no API key)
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
| `cryptofeed.provider` | `binance` | `binance` or `simulated` |
| `cryptofeed.symbols` | All ~390 USDT crypto pairs, by volume | Comma-separated Binance symbols |
| `cryptofeed.binance-url` | `wss://data-stream.binance.vision/stream` | Market-data-only endpoint. `wss://stream.binance.com:9443/stream` also works |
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

### Users and sign-in

- Every page except `/login`, `/register`, the coin icons, the logo and `/actuator/health` requires sign-in. New users register at `/register` with the `USER` role.
- Passwords are stored as BCrypt hashes in the `app_user` table.
- Sign-in is stateless: Spring Security plus Vaadin issue a signed JWT (HS256) in a pair of cookies, valid for **7 days** (`SecurityConfig.TOKEN_VALIDITY`). Logins survive restarts and redeploys.
- `JWT_SECRET` (required) is the base64 signing key, at least 32 random bytes (`openssl rand -base64 32`). Set it in `.env` locally and as an environment variable on Render. Anyone who has it can forge a login, and changing it signs everyone out.

## Architecture

```
BinanceMarketFeed ──ticks──▶ TickerService ──1 snapshot/s──▶ DashboardView (per browser tab, via @Push)
 (java.net.http WebSocket)    latest + ring-buffer history      Grid · MarketDetail · StatCards
SimulatedMarketFeed ─────────┘          │
                                        └──▶ FeedHealthIndicator (/actuator/health)
```

- `market/`: feed abstraction, Binance client and parser, simulator, the `TickerService` hub
- `ui/`: Vaadin view and components. Charts are SVG generated on the server, so no Vaadin Charts licence is needed
- To add an exchange, implement `MarketFeed` and add a case in `FeedConfig`
- Coin icons are 64 px PNGs in `src/main/resources/META-INF/resources/coins/<base>.png` (lowercase, e.g. `btc.png`), taken from Binance's asset logos. A pair with no icon shows a letter badge, so when you add a symbol, add its icon too

## Notes for commercial use

- Binance is unavailable in some jurisdictions (including the US: use a Binance.US endpoint or another provider there).
- If you redistribute exchange data to paying customers, check that exchange's market-data terms. Many exchanges require a licence for redistribution.
- The watchlist is kept in the HTTP session. For accounts that persist across sessions, back it with a database and add Spring Security.

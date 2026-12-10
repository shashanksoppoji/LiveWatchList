# Live Watchlist

Take-home assignment: a Jetpack Compose watchlist that streams live prices for 8 Binance spot pairs over a public WebSocket (no API key).

When a price moves, the changed digits roll, the row flashes green/red, and a direction arrow animates — without stuttering the list.

<img src="docs/screenshot.png" width="320" alt="Watchlist screenshot"/>

## Stack

- Kotlin, Coroutines / Flow
- Jetpack Compose + Material 3
- MVVM with a small Clean Architecture split (`data` / `domain` / `presentation`)
- Hilt, OkHttp WebSocket, kotlinx.serialization

## How it works

```
UI (Compose)  ←  WatchlistViewModel (StateFlow per row + connection)
                     ↑
                 ObserveWatchlistUseCase
                 (batch events every 200ms → WatchlistReducer)
                     ↑
                 BinanceMarketDataRepository
                 (OkHttp WS, reconnect + backoff, host fallback)
```

- Binance combined stream: `@trade` for last price, `@miniTicker` for 24h open/high/low.
- On disconnect the repo retries with exponential backoff and switches between `stream.binance.com` and `data-stream.binance.vision`.
- The ViewModel uses `WhileSubscribed(5s)` so the socket survives rotation but closes shortly after the app goes to the background.

## Compose performance

High-frequency updates are the main risk, so the UI is deliberately narrow:

1. Batches are capped at ~5/s (`chunkedByTime(200)`), and mapping/formatting runs on `Dispatchers.Default`.
2. The screen itself does not collect prices — only each row and the connection badge do.
3. Inside a row, only the price / change / range leaves read state (`derivedStateOf`). Avatar and symbol name stay still.
4. Digits are keyed from the right, so only digits that actually changed recompose and roll.
5. Flash / tint / arrow are `Animatable`s read in draw / `graphicsLayer`, so animation frames redraw without recomposing. They continue from the current value instead of snapping, so busy symbols don’t strobe.
6. Rows use stable `LazyColumn` keys + `@Immutable` models. Unchanged quotes keep the same instance via the mapper cache.

Use Layout Inspector’s recomposition counts to verify. Prefer a release build when judging smoothness (`./gradlew installRelease` — debug-signed for local installs).

## Run

Needs Android SDK (API 36) and JDK 17. `gradle/gradle-daemon-jvm.properties` pins the Gradle daemon to 17, which avoids Android Studio’s bundled JDK 25 (Gradle 8.14 can’t parse that version string).

```bash
./gradlew installDebug
./gradlew testDebugUnitTest
```

Or open the folder in Android Studio and run the `app` configuration.

## Tests

Unit tests cover:

- reducer (direction, conflation, identity reuse)
- `chunkedByTime`
- message parsing + backoff
- repository reconnect / host fallback
- ViewModel + per-row flows (fake repo, Turbine)

## Trade-offs

- **Crypto instead of equities** — free stock feeds usually need keys, rate limits, or market hours. Binance is keyless and busy enough to stress the UI. Swapping feeds is a new `MarketDataRepository`.
- **200ms batching** — up to 200ms display lag; a spike that reverses inside one window is collapsed.
- **`Double` for prices** — fine for display, not for order placement.
- **Single module** — layers are packages. A larger app would split Gradle modules.
- **Fixed watchlist** — see `DefaultWatchlist`. Dynamic subscribe would need Binance `SUBSCRIBE` messages or a reconnect.

# Ironman Companion Bridge

A read-only RuneLite plugin that writes a local JSON snapshot of the state you can already see in
the game client, so the [Ironman Companion](https://github.com/SyberFoxx/ironman-companion) desktop
app can show what you own and what to train next on your ironman.

## What it does

Every few seconds (when something changed and you are logged in) it writes
`~/.runelite/ironman-companion/state.json` with:

- Skills: real level, boosted level and experience.
- Inventory and equipment items.
- The last bank contents it saw (the bank is only known after you open it once).
- Quest names that are finished or in progress.

The path and the interval are configurable in the plugin settings.

## What it does not do

- No automation, no clicks, no macros, no packet manipulation.
- No network requests of any kind: the data stays in a local file on your machine.
- It only reads information the player can already see in the client.

## Installing

Once the plugin is available in the RuneLite Plugin Hub: open RuneLite, go to Configuration →
Plugin Hub, search for **Ironman Companion Bridge** and install it. Then enable it in your plugin
list, log in, and open your bank once.

The plugin is disabled by default; enable it after installing.

## Building

The plugin targets Java 11 and only depends on `net.runelite:client` (provided by RuneLite at
runtime). For Plugin Hub builds `runelite-plugin.properties` uses `build=standard`.

```sh
./gradlew build
```

## License

BSD 2-Clause. See [LICENSE](LICENSE).

# NovaMark

NovaMark is an Android performance benchmark focused on **GPU graphics, CPU computation, and RAM throughput**, with a planned online leaderboard.

> Early development / alpha. Scores are experimental and are not yet comparable across devices. The first build is a functional app foundation, not a certified benchmark suite.

## Modules

- **GPU** — graphics test is planned; the current alpha does not yet run a GPU workload or produce a GPU score.
- **CPU** — repeatable compute workload with elapsed-time reporting.
- **RAM** — allocation/copy throughput estimate.
- **Leaderboard** — not connected in this alpha; a backend and score validation are still required.

## Build APK

Push to `main` to run the GitHub Actions Android build. Download the APK from the workflow run's **Artifacts** section.

## Benchmark caveats

Thermal state, power mode, background apps, device drivers, Android version, and cooling affect scores. Run several times after the device cools down. NovaMark does not claim that early scores are equivalent to 3DMark or other established benchmark suites.

## License

MIT — see [LICENSE](LICENSE).

# NovaMark

NovaMark is an Android performance and device-monitoring app with native CPU, RAM and OpenGL ES GPU workloads. It is an early alpha; benchmark scores are experimental.

## Live task manager

- System CPU usage sampled once per second, plus per-core load where `/proc/stat` is readable.
- RAM used / total and percentage from Android's memory service.
- 60-second CPU and RAM history graphs.
- CPU frequency where the device exposes sysfs values.
- CPU / SoC thermal-zone temperature where Android permissions allow access.
- Battery temperature from Android's battery broadcast.
- GPU utilization and history only when the vendor driver exposes a readable load counter.

Android restricts access to some hardware counters. The app displays N/A when a sensor is unavailable; battery temperature is not presented as CPU temperature.

## Benchmark modules

- **CPU:** sustained multi-threaded native mathematical workload (5 seconds; uses available logical CPU threads).
- **RAM:** allocation plus repeated native read/write workload (96 MB default), reported as estimated throughput.
- **GPU:** off-screen OpenGL ES 3 fragment-shader workload, reported as rendered frames per second.

These workloads are being developed and validated. They are not certified or directly comparable with 3DMark or other established benchmark suites yet. Results vary with thermal state, power mode, background apps, drivers and cooling.

## Build APK

Push to `main` to run the GitHub Actions Android build. Download the APK from the workflow run's **Artifacts** section.

## License

MIT — see [LICENSE](LICENSE).

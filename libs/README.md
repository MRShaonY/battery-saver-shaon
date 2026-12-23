# Third-party libraries

Shizuku API 13.1.5 (`dev.rikka.shizuku:api/aidl/shared/provider`), downloaded
from Maven Central. Shizuku is open source under the Apache License 2.0:
https://github.com/RikkaApps/Shizuku

These jars let Battery Saver Shaon talk to the Shizuku app (if the user
installs and starts it) so it can really force-stop other apps with shell
privileges (`am force-stop`). Without Shizuku the app still installs and
runs; force-close then falls back to Android's weak
`killBackgroundProcesses()`.

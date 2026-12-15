# Security Review — Apex Client 0.4.0-alpha

This is a static source review only. No compiled JAR was analyzed for this release.

The inspected source uses Fabric client lifecycle, keybinding, HUD, and Minecraft entity/player APIs. The source contains no custom HTTP/TCP client, no `ProcessBuilder` or runtime process launching, no credential/browser-data access, and no background code downloader.

This is not a proof of zero risk. Review Gradle dependencies, inspect the final JAR, and scan the artifact before installation.

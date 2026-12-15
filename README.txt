Apex AC Gradle build configuration fix

Replace the repository-root build.gradle with the included build.gradle.
Copy .github/workflows/build.yml to the repository's .github/workflows/build.yml.

This is for the Paper/Bukkit Apex AC plugin (com.apexac), not the Fabric Apex Client.
It removes Fabric Loom from the build and adds Paper API plus PacketEvents to the
compile classpath. Both APIs are compileOnly because the Paper server and the
PacketEvents plugin provide them at runtime.

Target: Minecraft/Paper 1.21.11, Java 21.

If the repository uses a Gradle wrapper, you may change the workflow build command
to ./gradlew clean build --no-daemon --stacktrace and add gradlew/gradle-wrapper files
to the repository. This workflow currently installs Gradle 9.9.3 directly.

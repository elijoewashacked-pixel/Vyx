name: Build Apex Client

on:
  workflow_dispatch:
  push:
    branches: [ main, master ]
    paths:
      - '**.java'
      - '**.gradle'
      - 'gradle.properties'
      - 'src/**'
      - '.github/workflows/build.yml'

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'

      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '9.9.3'

      - name: Build
        run: gradle build --no-daemon --stacktrace

      - name: Show build outputs
        run: ls -lh build/libs

      - uses: actions/upload-artifact@v4
        with:
          name: ApexClient-0.6.7-alpha
          path: build/libs/apex-client-0.6.7-alpha.jar
          if-no-files-found: error

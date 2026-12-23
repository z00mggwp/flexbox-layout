# Contributing

Pull requests are welcome. There is no agreement to sign for this fork.

- A fix needs a test that fails without it. `ReportedProblemsTest.kt` has short examples.
- Tests run on a device or an emulator: `./gradlew :flexbox:connectedDebugAndroidTest`. In a pull request they run on
  API 23, 30 and 34 by themselves.
- Public names stay as they are, so that the library can replace the original.
- New files need the Apache 2.0 header, like the others.

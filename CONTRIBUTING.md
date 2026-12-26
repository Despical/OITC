# Contributing to One in the Chamber

Please check the [open issues](https://github.com/Despical/OITC/issues) first. Discuss the proposed change with the maintainer in an issue before starting work. Follow our [code of conduct](CODE_OF_CONDUCT.md).

## Reporting a bug

Use the bug report template. Give each problem a separate issue and check it against the latest compatible release. Include the exact Paper build, Java version, OITC version and steps to reproduce. Remove credentials and personal information from any logs. See [SECURITY.md](SECURITY.md) for private reports.

## Sending a pull request

- Use JDK 25 and the checked-in Gradle wrapper. Run `./gradlew clean build javadoc` or `.\gradlew.bat clean build javadoc` before submitting.
- Match the existing Java and Javadoc style. Use spaces and keep unrelated formatting and imports unchanged.
- Add a regression test for a fix. For gameplay changes, mention the Paper build, player count and commands you tried.
- Update affected messages, default settings and documentation. Leave release numbers to the maintainer.
- Link the related issue and describe any impact on existing server data or add-ons.

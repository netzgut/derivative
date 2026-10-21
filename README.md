# Derivative for Eclipse

Derivative marks resources as derived, so _Open Resource_ and _File Search_ show each file once.

- **Build folders:**\
  `target/` next to a `pom.xml`, `build/` and `.gradle/` in a Gradle build, `node_modules/`, IntelliJ's `out/`, and every JDT output folder.

- **Rule files:**\
  a `.derivative` file in any folder adds rules in `.gitignore` syntax.
  `!build/` switches a built-in folder off.

- **Nested modules:**\
  a module's folder inside its root project is derived while the module is open in the workspace.

- **Editor redirect:**\
  a module file opened through the root project is reopened in the module.

Derived resources are shown in parentheses and in the theme's muted color.
_General > Appearance > Label Decorations_ switches that off.

It adds no nature and no builder, and it does not change `.project`.
The full specification is `docs/specs/derivative-v1/SPEC.md`.

## Inspired By

This project is a modern reimagination of [AutoDeriv](https://github.com/nodj/AutoDeriv), which does a similar job, but ceased development 8 years ago.
So ,we decided to implement the foundation with a few improvements we'd like to see as a new plug-in.

## Settings

_Derivative_ as a preference pane.
Everything is on by default.

| Where                               | Setting                                                                   |
| ----------------------------------- | ------------------------------------------------------------------------- |
| _Preferences > Derivative_          | Mark build folders as derived, including the JDT output folders           |
| _Preferences > Derivative_          | Apply `.derivative` rule files                                            |
| _Preferences > Derivative_          | Mark nested module folders as derived in their outer project              |
| _Preferences > Derivative_          | Reopen a module file in its module when it opens through an outer project |
| _Project > Properties > Derivative_ | One switch for the first three, for this project only                     |

The project setting is stored in `.settings/net.netzgut.eclipse.derivative.prefs`.
A team can commit it to switch Derivative off for one repository.

Turning a setting off clears the flags it set.

## Flags set by others

m2e, Buildship and the _Derived_ checkbox in the resource properties set the same flag.
Derivative records which flags it set, and only ever clears those.
The one exception is a `!` line in `.derivative`, which clears the flag whoever set it.

A flag Derivative set comes back when it is cleared by hand.
Use a `!` line to keep a folder visible.

Uninstalling Derivative leaves its flags in place.
Turn off the first three preferences before uninstalling to clear them.

## Requirements

- Eclipse 2026-09 (4.41) or later, running on Java 25

## Installation

1. _Help > Install New Software..._
2. _Add..._ the update site `https://netzgut.github.io/derivative/`
3. Select _Derivative_ and finish the wizard.
   Releases are PGP-signed: on the first install, Eclipse asks whether to trust the signing key.
   Its fingerprint is `2965 0907 B006 5376 4FDE  2A24 43F3 9FDF 926D C24B`.

## Building

You need Java 25 and Maven 3.9 or later.

```sh
mvn clean verify  # or: just build
```

This runs the tests in a headless workbench and produces the update site in `net.netzgut.eclipse.derivative.repository/target/repository`.
Add that folder as a local update site to try a build.
Every build replaces it, so _Reload_ the site under _Available Software Sites_ before checking for updates.

For development, open the projects in an Eclipse with PDE and set `target-platform/derivative.target` as the active target platform.

## Releasing

Releases are built, PGP-signed and published.
You need [just](https://just.systems/), GnuPG with your signing key, and a clean `main` that is pushed to `origin`.

```sh
just release 0.1.0
```

This checks that `pom.xml` is at `0.1.0-SNAPSHOT` and `v0.1.0` doesn't exist yet.
It then builds and tests with `mvn -Prelease`, which signs the update site with the release signing key set in the `justfile`.
`gpg-agent` asks for the passphrase.

The site is committed to the `gh-pages` branch, and `main` is tagged `v0.1.0`.
Both are pushed only after confirmation.

Afterwards, raise the version for the next release and commit it:

```sh
just set-version 0.2.0-SNAPSHOT
```

## AI Disclosure

This project was built with the help of Claude.
I had no prior experience with developing Eclipse plugins, and the documentation is... let's say "not that good".
That's why AI can bridge the gap to get the project up and running and help with implementing the details.
It's a tool, and should be used as such, not as a replacement for the full process.

## License

[Apache License 2.0](LICENSE), see also [NOTICE](NOTICE).

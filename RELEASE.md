# Run-Control-Apps Releases

This document describes the release process for the GenevaERS Run-Control-Apps (RCA) component.

RCA produces the Java executables that convert Workbench XML into the VDP, JLT, and XLT control
files consumed by the Performance Engine. For the cross-component release picture — including which
RCA version pairs with which Workbench release — see the
[Community Release.md](https://github.com/genevaers/Community/blob/master/Release.md).

## Versioning

- **Format:** `<major>.<minor>.<patch>_RC<n>` — e.g. `4.1.0_RC27`
- **RC counter** is global and ever-increasing; it does not reset when the major/minor version changes
- **Source of truth:** the `<revision>` property in the root [`pom.xml`](pom.xml)
- **Tag format:** `RCA_<version>` — e.g. `RCA_4.1.0_RC27`

The global RC counter distinguishes RCA releases from Workbench releases, which reset their RC
counter per minor version. When you see `RCA_4.1.0_RC27` and `WB_4.21.1_RC19` in the same
GenevaERS release, the numbers are not related to each other.

## Release checklist

### 1. Prepare

- [ ] Ensure `main` is in a stable, buildable state
- [ ] Confirm all intended changes are merged into `main`
- [ ] Identify the next RC number (check existing tags: `git tag -l "RCA_*" | sort`)

### 2. Bump the version

Edit the `<revision>` property in the root `pom.xml`:

```xml
<properties>
    <revision>4.1.0_RC28</revision>   <!-- was RC27 -->
</properties>
```

Commit with a clear message:

```bash
git add pom.xml
git commit -s -m "chore: bump version to 4.1.0_RC28"
```

### 3. Build and verify

```bash
mvn install -DskipTests -Drat.skip=true
```

Verify the output jar is named correctly:

```
RCApps/target/rcapps-4.1.0_RC28-jar-with-dependencies.jar
```

### 4. Tag the release

```bash
git tag -a RCA_4.1.0_RC28 -m "RCA_4.1.0_RC28"
git push origin RCA_4.1.0_RC28
```

### 5. Notify Workbench maintainers

After the tag is pushed, open an issue or PR comment in the
[Workbench repo](https://github.com/genevaers/Workbench) noting the new RCA version.
The WB maintainer then:

1. Updates `prebuild/RCAPPS_VERSION` to the new version
2. Runs `./prebuild/updateRcappsVersionFromTo.sh <old> <new>`
3. Commits and opens a WB PR

This is the only file the WB maintainer needs to change — the scripts handle the rest.

### 6. Update the Community version table

Update the version table in
[Community/Release.md](https://github.com/genevaers/Community/blob/master/Release.md)
to record which GenevaERS release this RCA version is part of.

## Branch strategy

- Development happens on `main`
- Release branches are created from `main` using the GenevaERS umbrella RC name: e.g. `RC27`, `RC28`
- Security/dependency fixes that do not change behaviour can be merged directly to `main` and tagged
  without a feature branch

## CHANGELOG

See [CHANGELOG.md](CHANGELOG.md) for user-facing changes by release.

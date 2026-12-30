# The learner's records

`learning.db` holds what a learner marks. It can't be downloaded again, so every app update has to keep it.

Each `src/main/sqldelight/databases/N.db` is an empty copy of version N. The build upgrades each one, compares it
with the `.sq` files, and fails if a table was changed without a migration.

To change a table once a version has been released:

1. Edit the `.sq` file.
2. Add `src/main/sqldelight/migrations/N.sqm`, where N is the version being upgraded from, starting at 1.
   It should add or alter tables, never drop a learner's rows.
3. Run `./gradlew :common:learning:generateDebugLearningDatabaseSchema` to add an empty copy of the new version.
4. Run `./gradlew :common:learning:verifySqlDelightMigration :common:learning:testReleaseUnitTest`.
   `LearningDatabaseTest` upgrades a version 1 database that has a mistake in it, and checks that it's still there.

Never edit a migration or a `.db` file that has been released. The kinds in `MistakeKind` and `Grade` are stored by their
`storedName`, so those can't change either.

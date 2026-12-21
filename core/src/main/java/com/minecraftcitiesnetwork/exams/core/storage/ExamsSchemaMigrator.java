package com.minecraftcitiesnetwork.exams.core.storage;

import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.SchemaMigrator;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** The version table is namespaced so another plugin sharing the database cannot read it as its own. */
public final class ExamsSchemaMigrator extends SchemaMigrator {

    /** Adding a migration means adding the V*.sql file and a step here. The list is not discovered. */
    public static final List<MigrationStep> MIGRATIONS = List.of(
            new MigrationStep(1, "exam blocks", "V1__exam_blocks.sql"),
            new MigrationStep(2, "exam attempts", "V2__exam_attempts.sql"),
            new MigrationStep(3, "open attempts", "V3__open_attempts.sql")
    );

    @Override
    protected @NotNull String bootstrapDdl() {
        return """
                CREATE TABLE IF NOT EXISTS exams_schema_version (
                    version INTEGER PRIMARY KEY,
                    description TEXT NOT NULL,
                    applied_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """;
    }

    @Override
    protected @NotNull String selectVersion() {
        return "SELECT COALESCE(MAX(version), 0) FROM exams_schema_version";
    }

    @Override
    protected @NotNull String insertVersion() {
        return "INSERT INTO exams_schema_version (version, description) VALUES (?, ?)";
    }
}

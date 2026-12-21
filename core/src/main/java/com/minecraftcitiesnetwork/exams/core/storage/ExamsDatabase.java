package com.minecraftcitiesnetwork.exams.core.storage;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;
import java.util.logging.Logger;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.apache.ibatis.type.JdbcType;
import org.jetbrains.annotations.NotNull;

/** The plugin's SQLite file. Every call is blocking IO: never on the main thread, except at startup. */
public final class ExamsDatabase implements AutoCloseable {

    private final PooledDataSource dataSource;
    private final SqlSessionFactory sessionFactory;
    private final Logger logger;

    public ExamsDatabase(@NotNull Path file, @NotNull Logger logger) {
        // The driver is loaded by name, through the plugin's class loader, from the sqlite-jdbc Paper ships.
        this.dataSource = new PooledDataSource(ExamsDatabase.class.getClassLoader(), "org.sqlite.JDBC",
                "jdbc:sqlite:" + file.toAbsolutePath(), null, null);
        // SQLite allows one writer at a time. One pooled connection queues writers in the pool
        // instead of failing them with SQLITE_BUSY.
        this.dataSource.setPoolMaximumActiveConnections(1);
        this.dataSource.setPoolMaximumIdleConnections(1);
        this.logger = logger;
        Environment environment = new Environment("production", new JdbcTransactionFactory(), this.dataSource);
        Configuration configuration = new Configuration(environment);
        // Registered before the mappers: MyBatis has no UUID handler, and addMapper fails without one.
        configuration.getTypeHandlerRegistry().register(UUID.class, JdbcType.OTHER, UUIDAsBin16Handler.class);
        // Every mapper is registered here, by hand.
        configuration.addMapper(SqliteExamBlockMapper.class);
        configuration.addMapper(SqliteExamAttemptMapper.class);
        configuration.addMapper(SqliteOpenAttemptMapper.class);
        this.sessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    public void migrate() throws SQLException {
        new ExamsSchemaMigrator().migrate(this.dataSource, Path.of("sql/migrations"), ExamsSchemaMigrator.MIGRATIONS,
                ExamsDatabase.class.getClassLoader(), this.logger);
    }

    /** {@code true} for single statements and reads; {@code false} when the caller commits. */
    public @NotNull SqlSessionWrapper openSession(boolean autoCommit) {
        return new SqlSessionWrapper(this.sessionFactory.openSession(autoCommit));
    }

    @Override
    public void close() {
        this.dataSource.forceCloseAll();
    }
}

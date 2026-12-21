package com.minecraftcitiesnetwork.exams.core.storage;

import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

/** One unit of work, with typed access to the mappers. Always used in try-with-resources. */
public final class SqlSessionWrapper implements AutoCloseable {

    private final SqlSession session;

    SqlSessionWrapper(@NotNull SqlSession session) {
        this.session = session;
    }

    public @NotNull ExamTriggerMapper triggerMapper() {
        return this.session.getMapper(SqliteExamTriggerMapper.class);
    }

    public @NotNull ExamAttemptMapper attemptMapper() {
        return this.session.getMapper(SqliteExamAttemptMapper.class);
    }

    public @NotNull SqlSession session() {
        return this.session;
    }

    /** Commits a session opened with {@code autoCommit} false. */
    public void commit() {
        this.session.commit();
    }

    @Override
    public void close() {
        this.session.close();
    }
}

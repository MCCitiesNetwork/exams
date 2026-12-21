package com.minecraftcitiesnetwork.exams.core.storage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

public interface SqliteExamAttemptMapper extends ExamAttemptMapper {

    @Override
    @Insert("""
            INSERT INTO ExamAttempt (playerUuid, examId, outcome, score, startedTime, finishedTime)
            VALUES (#{attempt.playerUuid}, #{attempt.examId}, #{attempt.outcome}, #{attempt.score},
                    #{attempt.startedTime}, #{attempt.finishedTime})
            """)
    int insert(@Param("attempt") @NotNull ExamAttemptEntity attempt);

    @Override
    @Select("""
            SELECT playerUuid, examId, outcome, score, startedTime, finishedTime
            FROM ExamAttempt
            WHERE playerUuid = #{playerUuid}
            ORDER BY finishedTime DESC, attemptId DESC
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUuid", javaType = UUID.class),
            @Arg(column = "examId", javaType = String.class),
            @Arg(column = "outcome", javaType = String.class),
            @Arg(column = "score", javaType = double.class),
            @Arg(column = "startedTime", javaType = Instant.class),
            @Arg(column = "finishedTime", javaType = Instant.class)
    })
    @NotNull List<ExamAttemptEntity> selectByPlayer(@Param("playerUuid") @NotNull UUID playerUuid,
                                                    @Param("limit") int limit);
}

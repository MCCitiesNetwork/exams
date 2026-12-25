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
            INSERT INTO ExamAttempt (playerUuid, examId, outcome, percent, startedTime, finishedTime)
            VALUES (#{attempt.playerUuid}, #{attempt.examId}, #{attempt.outcome}, #{attempt.percent},
                    #{attempt.startedTime}, #{attempt.finishedTime})
            """)
    int insert(@Param("attempt") @NotNull ExamAttemptEntity attempt);

    @Override
    @Select("""
            SELECT playerUuid, examId, outcome, percent, startedTime, finishedTime
            FROM ExamAttempt
            WHERE playerUuid = #{playerUuid}
            ORDER BY finishedTime DESC, attemptId DESC
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUuid", javaType = UUID.class),
            @Arg(column = "examId", javaType = String.class),
            @Arg(column = "outcome", javaType = String.class),
            @Arg(column = "percent", javaType = double.class),
            @Arg(column = "startedTime", javaType = Instant.class),
            @Arg(column = "finishedTime", javaType = Instant.class)
    })
    @NotNull List<ExamAttemptEntity> selectByPlayer(@Param("playerUuid") @NotNull UUID playerUuid,
                                                    @Param("limit") int limit);

    // The latest outcome is read by a subquery on the (playerUuid, examId, finishedTime) index; among
    // equal times the later row wins, as in ExamRecord.with.
    @Override
    @Select("""
            <script>
            SELECT a.examId AS examId,
                   COUNT(*) AS attempts,
                   MAX(CASE WHEN a.outcome IN
                       <foreach item="outcome" collection="scored" open="(" separator="," close=")">#{outcome}</foreach>
                       THEN a.percent END) AS best,
                   MAX(a.outcome = #{passed}) AS passed,
                   MAX(a.finishedTime) AS lastFinished,
                   (SELECT b.outcome FROM ExamAttempt b
                    WHERE b.playerUuid = a.playerUuid AND b.examId = a.examId
                    ORDER BY b.finishedTime DESC, b.attemptId DESC LIMIT 1) AS lastOutcome
            FROM ExamAttempt a
            WHERE a.playerUuid = #{playerUuid}
            GROUP BY a.examId
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "examId", javaType = String.class),
            @Arg(column = "attempts", javaType = int.class),
            @Arg(column = "best", javaType = Double.class),
            @Arg(column = "passed", javaType = boolean.class),
            @Arg(column = "lastFinished", javaType = Instant.class),
            @Arg(column = "lastOutcome", javaType = String.class)
    })
    @NotNull List<ExamSummaryEntity> selectSummaries(@Param("playerUuid") @NotNull UUID playerUuid,
                                                     @Param("scored") @NotNull List<String> scored,
                                                     @Param("passed") @NotNull String passed);
}

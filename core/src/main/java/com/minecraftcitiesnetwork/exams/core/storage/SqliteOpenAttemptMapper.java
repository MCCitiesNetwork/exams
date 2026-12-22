package com.minecraftcitiesnetwork.exams.core.storage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

public interface SqliteOpenAttemptMapper extends OpenAttemptMapper {

    @Override
    @Insert("""
            INSERT INTO OpenAttempt (playerUuid, examId, examName, fingerprint, feeAccount, fee, passPercentage, draw,
                                     questionCount, questionIndex, correctAnswers, startedTime, timeLeftMillis)
            VALUES (#{attempt.playerUuid}, #{attempt.examId}, #{attempt.examName}, #{attempt.fingerprint},
                    #{attempt.feeAccount}, #{attempt.fee}, #{attempt.passPercentage}, #{attempt.draw},
                    #{attempt.questionCount}, #{attempt.questionIndex}, #{attempt.correctAnswers},
                    #{attempt.startedTime}, #{attempt.timeLeftMillis})
            ON CONFLICT (playerUuid) DO UPDATE SET
                examId = excluded.examId, examName = excluded.examName, fingerprint = excluded.fingerprint,
                feeAccount = excluded.feeAccount, fee = excluded.fee, passPercentage = excluded.passPercentage,
                draw = excluded.draw, questionCount = excluded.questionCount, questionIndex = excluded.questionIndex,
                correctAnswers = excluded.correctAnswers, startedTime = excluded.startedTime, timeLeftMillis = excluded.timeLeftMillis
            """)
    int upsert(@Param("attempt") @NotNull OpenAttemptEntity attempt);

    @Override
    @Delete("DELETE FROM OpenAttempt WHERE playerUuid = #{playerUuid}")
    int delete(@Param("playerUuid") @NotNull UUID playerUuid);

    @Override
    @Select("""
            SELECT playerUuid, examId, examName, fingerprint, feeAccount, fee, passPercentage, draw, questionCount,
                   questionIndex, correctAnswers, startedTime, timeLeftMillis
            FROM OpenAttempt
            """)
    @ConstructorArgs({
            @Arg(column = "playerUuid", javaType = UUID.class),
            @Arg(column = "examId", javaType = String.class),
            @Arg(column = "examName", javaType = String.class),
            @Arg(column = "fingerprint", javaType = String.class),
            @Arg(column = "feeAccount", javaType = String.class),
            @Arg(column = "fee", javaType = double.class),
            @Arg(column = "passPercentage", javaType = double.class),
            @Arg(column = "draw", javaType = String.class),
            @Arg(column = "questionCount", javaType = int.class),
            @Arg(column = "questionIndex", javaType = int.class),
            @Arg(column = "correctAnswers", javaType = int.class),
            @Arg(column = "startedTime", javaType = Instant.class),
            @Arg(column = "timeLeftMillis", javaType = Long.class)
    })
    @NotNull List<OpenAttemptEntity> selectAll();
}

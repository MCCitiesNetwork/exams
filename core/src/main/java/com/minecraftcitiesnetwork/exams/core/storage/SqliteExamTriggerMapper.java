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

public interface SqliteExamTriggerMapper extends ExamTriggerMapper {

    @Override
    @Insert("""
            INSERT INTO ExamTrigger (worldUuid, x, y, z, examId, createdTime)
            VALUES (#{trigger.worldUuid}, #{trigger.x}, #{trigger.y}, #{trigger.z}, #{trigger.examId},
                    #{trigger.createdTime})
            """)
    int insert(@Param("trigger") @NotNull ExamTriggerEntity trigger);

    @Override
    @Select("""
            SELECT worldUuid, x, y, z, examId, createdTime
            FROM ExamTrigger
            """)
    @ConstructorArgs({
            @Arg(column = "worldUuid", javaType = UUID.class),
            @Arg(column = "x", javaType = int.class),
            @Arg(column = "y", javaType = int.class),
            @Arg(column = "z", javaType = int.class),
            @Arg(column = "examId", javaType = String.class),
            @Arg(column = "createdTime", javaType = Instant.class)
    })
    @NotNull List<ExamTriggerEntity> selectAll();

    @Override
    @Delete("""
            DELETE FROM ExamTrigger
            WHERE worldUuid = #{worldUuid}
            AND x = #{x}
            AND y = #{y}
            AND z = #{z}
            """)
    int delete(@Param("worldUuid") @NotNull UUID worldUuid, @Param("x") int x, @Param("y") int y, @Param("z") int z);
}

package codes.bronze.mc.exams;

import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.util.BlockPosition;
import codes.bronze.mc.exams.util.State;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.Collection;
import java.util.Optional;

public interface IExamRegistry extends State {

    @NotNull
    @UnmodifiableView Collection<String> getExamNames();

    @NotNull
    @UnmodifiableView Collection<ExamData> getExams();

    @NotNull Optional<ExamData> findExamByName(@NotNull String name);

    @NotNull Optional<ExamData> findExamByBlock(@Nullable Block block);

    @NotNull Optional<String> removeExamTrigger(@Nullable Block block);

    @NotNull Optional<String> removeExamTrigger(@NotNull BlockPosition blockPosition);

    @NotNull Optional<String> createExamTrigger(@NotNull Block block, @NotNull ExamData exam, @NotNull Player player);

    void clear();

}

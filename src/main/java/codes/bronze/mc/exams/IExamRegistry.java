package codes.bronze.mc.exams;

import codes.bronze.mc.exams.base.State;
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.util.BlockPosition;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import javax.swing.text.html.Option;
import java.util.Collection;
import java.util.Optional;

public interface IExamRegistry extends State {

    @NotNull
    @UnmodifiableView Collection<String> getExamNames();

    @NotNull Optional<ExamData> findExamByName(@NotNull String name);

    @NotNull Optional<ExamData> findExamBySign(@Nullable Block block);

    @NotNull Optional<String> removeExamSign(@Nullable Block block);

    @NotNull Optional<String> removeExamSign(@NotNull BlockPosition blockPosition);

    @NotNull Optional<Exam> retrieveExam(@NotNull Player player);

    @NotNull Optional<String> createExamSign(@NotNull Block block, @NotNull ExamData exam, @NotNull Player player);

    void clear();

}

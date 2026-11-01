package com.minecraftcitiesnetwork.exams;

import com.minecraftcitiesnetwork.exams.data.Exam;
import com.minecraftcitiesnetwork.exams.data.ExamData;
import com.minecraftcitiesnetwork.exams.util.BlockPosition;
import com.minecraftcitiesnetwork.exams.util.State;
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

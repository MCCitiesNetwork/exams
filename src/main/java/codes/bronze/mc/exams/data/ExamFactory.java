package codes.bronze.mc.exams.data;

import com.google.inject.assistedinject.Assisted;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface ExamFactory {

    @NotNull FormData createFormData(
            @Nullable @Assisted("header") String header,
            @Nullable @Assisted("prompt") String prompt,
            @Nullable @Assisted("choice") String choice,
            @Nullable @Assisted("footer") String footer
    );


    @NotNull FormDataBuilder formDataBuilder();

    @NotNull Exam createExam(@NotNull ExamData data, @NotNull UUID player);

}

package codes.bronze.mc.exams.module;

import codes.bronze.mc.exams.Examiner;
import codes.bronze.mc.exams.ExamsPlugin;
import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.hook.Replacer;
import com.google.inject.AbstractModule;
import org.jetbrains.annotations.NotNull;

public class BukkitModule extends AbstractModule {

    private final ExamsPlugin plugin;

    public BukkitModule(@NotNull ExamsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    protected void configure() {
        bind(ExamsPlugin.class).toInstance(plugin);
        bind(GlobalSettings.class).asEagerSingleton();
        bind(Examiner.class).asEagerSingleton();
        bind(Replacer.class).asEagerSingleton();
    }

}

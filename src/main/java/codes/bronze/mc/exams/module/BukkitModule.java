package codes.bronze.mc.exams.module;

import co.aikar.commands.BukkitCommandManager;
import co.aikar.commands.PaperCommandManager;
import codes.bronze.mc.exams.ExamDialogHandler;
import codes.bronze.mc.exams.Examiner;
import codes.bronze.mc.exams.ExamsPlugin;
import codes.bronze.mc.exams.IExamRegistry;
import codes.bronze.mc.exams.SimpleExamRegistry;
import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.data.ExamFactory;
import codes.bronze.mc.exams.hook.EconomyService;
import codes.bronze.mc.exams.hook.PermissionService;
import codes.bronze.mc.exams.hook.Replacer;
import codes.bronze.mc.exams.util.MessageBridge;
import codes.bronze.mc.exams.yaml.YamlReaderFormData;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.google.inject.assistedinject.FactoryModuleBuilder;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

public class BukkitModule extends AbstractModule {

    private final ExamsPlugin plugin;
    private final EconomyService economyService;
    private final PermissionService permissionService;

    public BukkitModule(
            @NotNull ExamsPlugin plugin,
            @NotNull EconomyService economyService,
            @NotNull PermissionService permissionService
    ) {
        this.plugin = plugin;
        this.economyService = economyService;
        this.permissionService = permissionService;
    }

    @Override
    protected void configure() {
        bind(Server.class).toInstance(this.plugin.getServer());

        bind(BukkitCommandManager.class).to(PaperCommandManager.class);
        bind(ExamsPlugin.class).toInstance(plugin);

        bind(EconomyService.class).toInstance(economyService);
        bind(PermissionService.class).toInstance(permissionService);

        bind(Replacer.class).asEagerSingleton();
        bind(MessageBridge.class).asEagerSingleton();
        bind(GlobalSettings.class).asEagerSingleton();

        install(new FactoryModuleBuilder().build(ExamFactory.class));
        bind(YamlReaderFormData.class).asEagerSingleton();

        bind(IExamRegistry.class).to(SimpleExamRegistry.class).in(Singleton.class);
        bind(Examiner.class).asEagerSingleton();
        bind(ExamDialogHandler.class).asEagerSingleton();
    }

    @Provides
    @Singleton
    public PaperCommandManager provideCommandManager(@NotNull ExamsPlugin plugin) {
        return new PaperCommandManager(plugin);
    }

}

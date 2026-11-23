package com.minecraftcitiesnetwork.exams.module;

import co.aikar.commands.BukkitCommandManager;
import co.aikar.commands.PaperCommandManager;
import com.minecraftcitiesnetwork.exams.ExamDialogHandler;
import com.minecraftcitiesnetwork.exams.Examiner;
import com.minecraftcitiesnetwork.exams.ExamsPlugin;
import com.minecraftcitiesnetwork.exams.IExamRegistry;
import com.minecraftcitiesnetwork.exams.SimpleExamRegistry;
import com.minecraftcitiesnetwork.exams.configuration.GlobalSettings;
import com.minecraftcitiesnetwork.exams.data.ExamFactory;
import com.minecraftcitiesnetwork.exams.hook.BedrockFormService;
import com.minecraftcitiesnetwork.exams.hook.EconomyService;
import com.minecraftcitiesnetwork.exams.hook.PermissionService;
import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.minecraftcitiesnetwork.exams.util.MessageBridge;
import com.minecraftcitiesnetwork.exams.yaml.YamlReaderFormData;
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
    private final BedrockFormService bedrockFormService;

    public BukkitModule(
            @NotNull ExamsPlugin plugin,
            @NotNull EconomyService economyService,
            @NotNull PermissionService permissionService,
            @NotNull BedrockFormService bedrockFormService
    ) {
        this.plugin = plugin;
        this.economyService = economyService;
        this.permissionService = permissionService;
        this.bedrockFormService = bedrockFormService;
    }

    @Override
    protected void configure() {
        bind(Server.class).toInstance(this.plugin.getServer());

        bind(BukkitCommandManager.class).to(PaperCommandManager.class);
        bind(ExamsPlugin.class).toInstance(plugin);

        bind(EconomyService.class).toInstance(economyService);
        bind(PermissionService.class).toInstance(permissionService);
        bind(BedrockFormService.class).toInstance(bedrockFormService);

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

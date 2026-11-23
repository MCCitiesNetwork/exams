package com.minecraftcitiesnetwork.exams;

import co.aikar.commands.PaperCommandManager;
import com.minecraftcitiesnetwork.exams.ExamDialogHandler;
import com.minecraftcitiesnetwork.exams.cmds.ExamsCommand;
import com.minecraftcitiesnetwork.exams.configuration.GlobalSettings;
import com.minecraftcitiesnetwork.exams.data.Exam;
import com.minecraftcitiesnetwork.exams.data.Question;
import com.minecraftcitiesnetwork.exams.hook.BedrockFormService;
import com.minecraftcitiesnetwork.exams.hook.EconomyService;
import com.minecraftcitiesnetwork.exams.hook.FloodgateFormService;
import com.minecraftcitiesnetwork.exams.hook.LuckPermsPermissionService;
import com.minecraftcitiesnetwork.exams.hook.PermissionService;
import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.minecraftcitiesnetwork.exams.hook.VaultEconomyService;
import com.minecraftcitiesnetwork.exams.hook.VaultPermissionService;
import com.minecraftcitiesnetwork.exams.module.BukkitModule;
import com.minecraftcitiesnetwork.exams.util.Format;
import com.minecraftcitiesnetwork.exams.util.MessageBridge;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Stage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.stream.IntStream;

import static com.google.common.io.Files.getFileExtension;
import static com.google.common.io.Files.getNameWithoutExtension;

public final class ExamsPlugin extends JavaPlugin {

    private EconomyService economyService;
    private PermissionService permissionService;
    private Replacer replacer;
    private MessageBridge messageBridge;
    private Examiner examiner;
    private ExamDialogHandler examDialogHandler;
    private IExamRegistry examRegistry;
    private GlobalSettings globalSettings;


    private PaperCommandManager commands;

    @Override
    public void onLoad() {
        saveDefaultConfig();

        getConfig().options().copyDefaults(false);
        getConfig().setDefaults(new YamlConfiguration());
    }

    @Override
    public void onDisable() {
        replacer.kill();
        examiner.kill();
        if (examDialogHandler != null) {
            examDialogHandler.kill();
        }
        examRegistry.kill();

        // Shutdown services
        economyService.kill();
        permissionService.kill();
    }

    @Override
    public void onEnable() {

        loadInjector();
        reloadSettingsObject();
        // Init services first
        economyService.load();
        permissionService.load();

        replacer.load();
        examRegistry.load();
        examiner.load();
        examDialogHandler.load();

        saveDefaultLanguageFiles();
        initializeCommandManager();
        loadStorageLanguageFiles();

    }

    public void loadInjector() {
        this.economyService = provideEconomyService();
        this.permissionService = providePermissionService();
        BukkitModule bukkitModule = new BukkitModule(
                this,
                this.economyService,
                this.permissionService,
                provideBedrockFormService()
        );
        Injector injector = Guice.createInjector(Stage.PRODUCTION, bukkitModule);
        this.replacer = injector.getInstance(Replacer.class);
        this.commands = injector.getInstance(PaperCommandManager.class);
        this.messageBridge = injector.getInstance(MessageBridge.class);
        this.globalSettings = injector.getInstance(GlobalSettings.class);
        this.examRegistry = injector.getInstance(IExamRegistry.class);
        this.examiner = injector.getInstance(Examiner.class);
        this.examDialogHandler = injector.getInstance(ExamDialogHandler.class);
    }

    private void reloadSettingsObject() {
        ConfigurationSection section = getConfig().getConfigurationSection("plugin");
        if (section == null) {
            section = getConfig().createSection("plugin");
        }
        this.globalSettings.load(section);
    }

    private @NotNull EconomyService provideEconomyService() {
        return new VaultEconomyService();
    }

    private @NotNull PermissionService providePermissionService() {
        PermissionService permissionService = new VaultPermissionService();
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            getLogger().info("Detected LuckPerms! Initializing LP permission service...");
            try {
                permissionService = new LuckPermsPermissionService();
            } catch (Exception ex) {
                ex.printStackTrace();
                getLogger().warning("Could not initialize the LuckPerms vault provider! Falling back to vault.");
            }
        }
        return permissionService;
    }


    private @NotNull BedrockFormService provideBedrockFormService() {
        if (!Bukkit.getPluginManager().isPluginEnabled("floodgate")) {
            return BedrockFormService.NONE;
        }
        try {
            final BedrockFormService service = new FloodgateFormService(this);
            getLogger().info("Detected Floodgate! Bedrock players will get native exam forms.");
            return service;
        } catch (Exception | LinkageError ex) {
            getLogger().log(
                    Level.WARNING,
                    "Could not initialize Floodgate forms! Bedrock players will get the Java dialog.",
                    ex
            );
            return BedrockFormService.NONE;
        }
    }

    @NotNull
    @Contract(pure = true)
    public EconomyService getEconomyService() {
        return economyService;
    }

    @NotNull
    @Contract(pure = true)
    public Examiner getExaminer() {
        return examiner;
    }

    @NotNull
    @Contract(pure = true)
    public Replacer getReplacer() {
        return replacer;
    }

    @NotNull
    @Contract(pure = true)
    public GlobalSettings getGlobalSettings() {
        return globalSettings;
    }


    public void reloadPlugin() {
        reloadConfig();
        reloadSettingsObject();

        loadStorageLanguageFiles();

        replacer.kill();
        economyService.kill();
        examiner.kill();
        examDialogHandler.kill();
        examRegistry.kill();

        economyService.load();
        replacer.load();
        examiner.load();
        examDialogHandler.load();
        examRegistry.load();
    }


    private void saveDefaultLanguageFiles() {
        final File path = new File(getDataFolder(), "lang");
        if (!path.exists() && !path.mkdirs()) {
            return;
        }

        final String[] langs = {"en-US.yml"};

        for (final String lang : langs) {
            final File file = new File(path, lang);
            if (file.exists()) {
                continue;
            }

            try (final InputStream resource = getResource("lang/" + lang)) {
                if (resource == null) {
                    continue;
                }

                Files.copy(resource, file.toPath());
            } catch (IOException ex) {
                getLogger().log(Level.WARNING, () -> "could not save language file for " + lang);
                getLogger().throwing(getClass().getSimpleName(), "saveDefaultLanguageFiles", ex);
            }
        }
    }

    private void loadStorageLanguageFiles() {
        final File[] langs =
                new File(getDataFolder(), "lang").listFiles((unused, name) -> getFileExtension(name).equalsIgnoreCase(
                "yml"));
        if (langs != null) {
            for (final File lang : langs) {
                final Locale locale = Locale.forLanguageTag(getNameWithoutExtension(lang.getName()));

                commands.addSupportedLanguage(locale);
                try {
                    commands.getLocales().loadYamlLanguageFile(lang, locale);

                    getLogger().info("loaded locale: " + locale.getDisplayName());
                } catch (final IOException | InvalidConfigurationException ex) {
                    getLogger().log(Level.WARNING, () -> "could not load language file for " + lang);
                    getLogger().throwing(getClass().getSimpleName(), "loadStorageLanguageFiles", ex);
                }
            }
        }
    }

    private void initializeCommandManager() {

        this.commands.enableUnstableAPI("brigadier");
        this.commands.usePerIssuerLocale(true, true);


        this.commands.getLocales()
                .setDefaultLocale(Locale.forLanguageTag(Optional
                        .ofNullable(globalSettings.defaultLanguage())
                        .orElse("en-US")));


        this.commands.getCommandCompletions().registerCompletion("exams", context -> this.examRegistry.getExamNames());

        this.commands.getCommandCompletions().registerCompletion("answers", context -> {
            final Player player = context.getPlayer();
            if (player == null) {
                return Collections.emptyList();
            }

            final Question question = examiner.retrieveExam(player).flatMap(Exam::getQuestion).orElse(null);
            if (question == null) {
                return Collections.emptyList();
            }

            return IntStream
                    .range(0, question.getResponse().size())
                    .mapToObj(Format::asResponseLet)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .map(Objects::toString)
                    .toList();
        });
        //noinspection deprecation
        this.commands.enableUnstableAPI("help");

        ExamsCommand command = new ExamsCommand(this, examRegistry, examiner, globalSettings, messageBridge, economyService);
        this.commands.registerCommand(command);
    }

}

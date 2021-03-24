package codes.bronze.mc.exams;

import co.aikar.commands.ACFUtil;
import co.aikar.commands.BukkitCommandIssuer;
import co.aikar.commands.PaperCommandManager;
import co.aikar.locales.MessageKeyProvider;
import codes.bronze.mc.exams.cmds.ExamsCommand;
import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.Question;
import codes.bronze.mc.exams.hook.Exchange;
import codes.bronze.mc.exams.hook.Replacer;
import codes.bronze.mc.exams.module.BukkitModule;
import codes.bronze.mc.exams.util.Colors;
import codes.bronze.mc.exams.util.Format;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Stage;
import org.bukkit.command.CommandSender;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.google.common.io.Files.getFileExtension;
import static com.google.common.io.Files.getNameWithoutExtension;

public final class ExamsPlugin extends JavaPlugin {

    private Injector injector;
    private Exchange exchange;
    private Replacer replacer;

    private Examiner examiner;
    private IExamRegistry examRegistry;
    private GlobalSettings globalSettings;


    private PaperCommandManager commands;


    @Override
    public void onLoad() {
        saveDefaultConfig();

        getConfig().options().copyDefaults(false);
        getConfig().setDefaults(new YamlConfiguration());
        loadInjector();
        setupSettingsObject();
    }

    @Override
    public void onDisable() {
        replacer.kill();
        exchange.kill();
        examiner.kill();
        examRegistry.kill();
    }

    @Override
    public void onEnable() {
        exchange.load();
        replacer.load();
        examRegistry.load();
        examiner.load();

        saveDefaultLanguageFiles();
        initializeCommandManager();
        loadStorageLanguageFiles();
    }

    @Override
    public void reloadConfig() {
        super.reloadConfig();
        setupSettingsObject();
    }

    public void loadInjector() {
        this.injector = Guice.createInjector(Stage.PRODUCTION, new BukkitModule(this));
        this.globalSettings = injector.getInstance(GlobalSettings.class);
        this.examRegistry = injector.getInstance(IExamRegistry.class);
        this.examiner = injector.getInstance(Examiner.class);
        this.exchange = injector.getInstance(Exchange.class);
    }

    private void setupSettingsObject() {
        ConfigurationSection section = getConfig().getConfigurationSection("plugin");
        if (section == null) {
            section = getConfig().createSection("plugin");
        }
        this.globalSettings.load(section);
    }

    @NotNull
    @Contract(pure = true)
    public Exchange getExchange() {
        return exchange;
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

        loadStorageLanguageFiles();

        replacer.kill();
        exchange.kill();
        examiner.kill();

        exchange.load();
        replacer.load();
        examiner.load();
    }


    public void sendMessage(final CommandSender sender, final MessageKeyProvider provider, final String... replacements) {
        final BukkitCommandIssuer issuer = commands.getCommandIssuer(sender);
        final String message = commands.getLocales().getMessage(issuer, provider.getMessageKey());

        issuer.sendMessage(
                Colors.color(replacer.set(
                        issuer.getPlayer(),
                        replacements.length == 0 ? message : ACFUtil.replaceStrings(message, replacements)
                )));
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
                getLogger().log(Level.WARNING, "could not save language file for " + lang, ex);
            }
        }
    }

    private void loadStorageLanguageFiles() {
        //noinspection UnstableApiUsage
        final File[] langs = new File(getDataFolder(), "lang").listFiles(($, name) -> getFileExtension(name).equalsIgnoreCase(
                "yml"));
        if (langs != null && langs.length > 0) {
            for (final File lang : langs) {
                //noinspection UnstableApiUsage
                final Locale locale = Locale.forLanguageTag(getNameWithoutExtension(lang.getName()));

                commands.addSupportedLanguage(locale);
                try {
                    commands.getLocales().loadYamlLanguageFile(lang, locale);

                    getLogger().info("loaded locale: " + locale.getDisplayName());
                } catch (final IOException | InvalidConfigurationException ex) {
                    getLogger().log(Level.WARNING, "could not load language file for " + lang, ex);
                }
            }
        }
    }

    private void initializeCommandManager() {
        this.commands = new PaperCommandManager(this);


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

            final Question question = examRegistry.retrieveExam(player).flatMap(Exam::getQuestion).orElse(null);
            if (question == null) {
                return Collections.emptyList();
            }

            return IntStream
                    .range(0, question.getResponse().size())
                    .mapToObj(Format::asResponseLet)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .map(Objects::toString)
                    .collect(Collectors.toList());
        });


        this.commands.registerCommand(new ExamsCommand(this, commands, examRegistry, examiner, globalSettings));
    }

}

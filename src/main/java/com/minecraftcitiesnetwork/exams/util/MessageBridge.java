package com.minecraftcitiesnetwork.exams.util;

import co.aikar.commands.ACFUtil;
import co.aikar.commands.BukkitCommandIssuer;
import co.aikar.commands.BukkitCommandManager;
import co.aikar.locales.MessageKeyProvider;
import com.minecraftcitiesnetwork.exams.configuration.GlobalSettings;
import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.google.inject.Inject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public class MessageBridge {

    @Inject
    private BukkitCommandManager commandManager;
    @Inject
    private Replacer replacer;
    @Inject
    private GlobalSettings settings;

    public void sendMessage(final CommandSender sender, final MessageKeyProvider provider, final String... replacements) {
        final String finalMessage;
        if (replacements.length == 0) {
            finalMessage = commandManager.getLocales()
                    .getMessage(commandManager.getCommandIssuer(sender), provider.getMessageKey());
        } else {
            final String raw = commandManager.getLocales()
                    .getMessage(commandManager.getCommandIssuer(sender), provider.getMessageKey());
            finalMessage = ACFUtil.replaceStrings(raw, replacements);
        }
        final Component component = deserializeForSender(sender, finalMessage);
        sender.sendMessage(component);
    }

    private @NotNull Component deserializeForSender(final CommandSender sender, final String message, final TagResolver... resolvers) {
        final BukkitCommandIssuer issuer = commandManager.getCommandIssuer(sender);
        final OfflinePlayer player = sender instanceof OfflinePlayer offlinePlayer ? offlinePlayer : null;
        final String processed = replacer.set(player, message);
        final MiniMessage mini = MiniMessage.miniMessage();
        final Component component = resolvers.length == 0
                ? mini.deserialize(processed)
                : mini.deserialize(processed, TagResolver.resolver(resolvers));
        return component.colorIfAbsent(settings.defaultMessageColor());
    }

    /**
     * Resolves a message key to a component for the given sender (used for dialog button labels etc.).
     */
    @NotNull
    public Component getComponent(final CommandSender sender, final MessageKeyProvider provider, final TagResolver... resolvers) {
        final BukkitCommandIssuer issuer = commandManager.getCommandIssuer(sender);
        final String message = commandManager.getLocales().getMessage(issuer, provider.getMessageKey());
        return deserializeForSender(sender, message, resolvers);
    }

}

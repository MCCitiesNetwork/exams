package codes.bronze.mc.exams.util;

import co.aikar.commands.ACFUtil;
import co.aikar.commands.BukkitCommandIssuer;
import co.aikar.commands.BukkitCommandManager;
import co.aikar.locales.MessageKeyProvider;
import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.hook.Replacer;
import com.google.inject.Inject;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;

public class MessageBridge {

    @Inject
    private BukkitCommandManager commandManager;
    @Inject
    private Replacer replacer;
    @Inject
    private GlobalSettings settings;

    public void sendMessage(final CommandSender sender, final MessageKeyProvider provider, final String... replacements) {
        final BukkitCommandIssuer issuer = commandManager.getCommandIssuer(sender);
        final String message = commandManager.getLocales().getMessage(issuer, provider.getMessageKey());
        final String finalMessage;
        if (replacements.length == 0) {
            finalMessage = message;
        } else {
            finalMessage = ACFUtil.replaceStrings(message, replacements);
        }
        final OfflinePlayer player = sender instanceof OfflinePlayer ? (OfflinePlayer) sender : null;
        final String processedMessage = replacer.set(player, finalMessage);
        final LegacyComponentSerializer legacyComponentSerializer = LegacyComponentSerializer.legacyAmpersand();
        final Component component;
        if (TextUtil.isLegacy(processedMessage)) {
            component = legacyComponentSerializer.deserialize(processedMessage);
        } else {
            // Try to use mini message
            component = MiniMessage.miniMessage().deserialize(processedMessage);
        }
        final Component colorized = component.colorIfAbsent(settings.defaultMessageColor());
        sender.sendMessage(Identity.nil(), colorized);
    }

}

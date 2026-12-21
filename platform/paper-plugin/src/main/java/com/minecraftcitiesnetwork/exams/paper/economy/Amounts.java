package com.minecraftcitiesnetwork.exams.paper.economy;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.pluginInfrastructure.util.CurrencyFormatter;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;

/** A fee as messages show it. */
public final class Amounts {

    private Amounts() {
    }

    /** {@code <amount>}. */
    public static @NotNull TagResolver amount(double fee) {
        return MessageContainer.value("amount", CurrencyFormatter.format(fee));
    }
}

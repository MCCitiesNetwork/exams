package codes.bronze.mc.exams.hook;

import codes.bronze.mc.exams.base.State;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class Exchange implements State {

    private Economy economy;


    @Override
    public void load() {
        final RegisteredServiceProvider<Economy> provider = Bukkit
                .getServer()
                .getServicesManager()
                .getRegistration(Economy.class);
        if (provider == null) {
            throw new IllegalStateException("server missing economy!");
        }

        this.economy = provider.getProvider();
    }

    @Override
    public void kill() {
        this.economy = null;
    }


    public boolean charge(final OfflinePlayer player, final double amount) {
        return this.economy != null && this.economy.withdrawPlayer(player, amount).transactionSuccess();
    }

}

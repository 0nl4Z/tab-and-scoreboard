package pl.tablica;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public final class TablicaPlugin extends JavaPlugin {
    private final Set<UUID> ukryte = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getScheduler().runTaskTimer(this, () -> {
            getServer().getOnlinePlayers().forEach(p -> {
                tab(p); // TAB widac tez po /tablica
                odswiez(p);
            });
        }, 20L, 20L);
    }

    @Override
    public void onDisable() {
        Scoreboard glowna = Bukkit.getScoreboardManager().getMainScoreboard();
        getServer().getOnlinePlayers().forEach(p -> p.setScoreboard(glowna));
    }

    /** Naglowek i stopka listy graczy (klawisz TAB). */
    private void tab(Player p) {
        TextColor kolor = TextColor.fromHexString(getConfig().getString("kolor-tytulu", "#FFAA00"));
        Component gora = Component.text(getConfig().getString("tytul", "LORIMC.PL"),
                        kolor == null ? NamedTextColor.GOLD : kolor).decoration(TextDecoration.BOLD, true)
                .append(Component.newline())
                .append(Component.text("Online: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                        NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false))
                .append(Component.newline());
        // gracze podzieleni na grupy wedlug nazwy rangi
        Component dol = Component.newline()
                .append(grupa("Administracja", "administracja", NamedTextColor.RED))
                .append(grupa("VIP", "vip", NamedTextColor.YELLOW))
                .append(grupa("Gracze", null, NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("Ping: " + p.getPing() + " ms", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text(getConfig().getString("stopka", "www.lorimc.pl"), NamedTextColor.YELLOW));
        p.sendPlayerListHeaderAndFooter(gora, dol);
    }

    /** sekcja == null: wszyscy, ktorzy nie naleza do administracji ani VIP. */
    private Component grupa(String naglowek, String sekcja, NamedTextColor kolor) {
        List<String> admin = getConfig().getStringList("grupy.administracja");
        List<String> vip = getConfig().getStringList("grupy.vip");
        Scoreboard glowna = Bukkit.getScoreboardManager().getMainScoreboard();
        Component nicki = Component.empty();
        int ile = 0;
        for (Player g : Bukkit.getOnlinePlayers()) {
            Team t = glowna.getEntryTeam(g.getName());
            String ranga = t == null ? "" : PlainTextComponentSerializer.plainText()
                    .serialize(t.prefix()).replace("[", "").replace("]", "").trim();
            String jego = admin.contains(ranga) ? "administracja" : vip.contains(ranga) ? "vip" : null;
            if (!java.util.Objects.equals(jego, sekcja)) continue;
            if (ile > 0) {
                // po 5 nickow w linii
                nicki = nicki.append(ile % 5 == 0 ? Component.newline() : Component.text(", ", NamedTextColor.DARK_GRAY));
            }
            nicki = nicki.append(Component.text(g.getName(), t == null ? NamedTextColor.GRAY
                    : t.hasColor() ? NamedTextColor.nearestTo(t.color()) : NamedTextColor.WHITE));
            ile++;
        }
        return Component.text("— " + naglowek + " (" + ile + ") —", kolor)
                .append(Component.newline())
                .append(ile == 0 ? Component.text("brak", NamedTextColor.DARK_GRAY) : nicki)
                .append(Component.newline());
    }

    private void odswiez(Player p) {
        if (ukryte.contains(p.getUniqueId())) return;
        Scoreboard glowna = Bukkit.getScoreboardManager().getMainScoreboard();
        Scoreboard t = p.getScoreboard();
        Objective cel = t.getObjective("lorimc");
        if (cel == null) {
            t = Bukkit.getScoreboardManager().getNewScoreboard();
            TextColor kolor = TextColor.fromHexString(getConfig().getString("kolor-tytulu", "#FFAA00"));
            cel = t.registerNewObjective("lorimc", Criteria.DUMMY,
                    Component.text(getConfig().getString("tytul", "LORIMC.PL"),
                            kolor == null ? NamedTextColor.GOLD : kolor).decoration(TextDecoration.BOLD, true));
            cel.setDisplaySlot(DisplaySlot.SIDEBAR);
            cel.numberFormat(NumberFormat.blank()); // bez czerwonych cyferek
            p.setScoreboard(t);
        }
        kopiujDruzyny(glowna, t);

        Team ranga = glowna.getEntryTeam(p.getName());
        Vault v = vault();
        List<Component> linie = List.of(
                Component.empty(),
                wiersz("Nick: ", Component.text(p.getName(), NamedTextColor.WHITE)),
                wiersz("Ranga: ", ranga == null ? Component.text("Gracz", NamedTextColor.GRAY) : ranga.prefix()),
                wiersz("Kasa: ", Component.text(v == null ? "-" : skrot(v.saldo(p)) + "$",
                        NamedTextColor.GREEN)),
                Component.text(""),
                wiersz("Online: ", Component.text(Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                        NamedTextColor.WHITE)),
                wiersz("Ping: ", Component.text(p.getPing() + " ms", NamedTextColor.WHITE)),
                Component.space(),
                Component.text(getConfig().getString("stopka", "www.lorimc.pl"), NamedTextColor.YELLOW));
        for (int i = 0; i < linie.size(); i++) {
            Score s = cel.getScore("linia" + i);
            s.setScore(linie.size() - i);
            s.customName(linie.get(i));
        }
    }

    /** Od 10 000 skrot: 10k, 12.5k, 1.2m, 3b. Zawsze w dol, zeby nie zawyzac. */
    static String skrot(double kwota) {
        long n = (long) Math.floor(kwota);
        if (n < 10_000) return Long.toString(n);
        long dzielnik = n >= 1_000_000_000L ? 1_000_000_000L : n >= 1_000_000 ? 1_000_000 : 1_000;
        String litera = dzielnik == 1_000_000_000L ? "b" : dzielnik == 1_000_000 ? "m" : "k";
        long dziesiate = n / (dzielnik / 10);
        return dziesiate / 10 + (dziesiate % 10 == 0 ? "" : "." + dziesiate % 10) + litera;
    }

    private static Component wiersz(String opis, Component wartosc) {
        return Component.text(opis, NamedTextColor.GRAY).append(wartosc);
    }

    /** Kazdy gracz ma wlasna tablice, wiec rangi (druzyny) trzeba na nia przeniesc. */
    private static void kopiujDruzyny(Scoreboard z, Scoreboard na) {
        for (Team stara : Set.copyOf(na.getTeams())) {
            if (z.getTeam(stara.getName()) == null) stara.unregister();
        }
        for (Team wzor : z.getTeams()) {
            Team t = na.getTeam(wzor.getName());
            if (t == null) t = na.registerNewTeam(wzor.getName());
            if (!t.prefix().equals(wzor.prefix())) t.prefix(wzor.prefix());
            if (!t.suffix().equals(wzor.suffix())) t.suffix(wzor.suffix());
            if (wzor.hasColor()) t.color(NamedTextColor.nearestTo(wzor.color()));
            for (String wpis : Set.copyOf(t.getEntries())) {
                if (!wzor.hasEntry(wpis)) t.removeEntry(wpis);
            }
            for (String wpis : wzor.getEntries()) {
                if (!t.hasEntry(wpis)) t.addEntry(wpis);
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender nadawca, Command komenda, String label, String[] args) {
        if (!(nadawca instanceof Player p)) return true;
        if (ukryte.remove(p.getUniqueId())) {
            odswiez(p);
        } else {
            ukryte.add(p.getUniqueId());
            p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        return true;
    }

    /** Ekonomia z Vaulta przez refleksje, wiec build nie wymaga VaultAPI. */
    private Vault vault() {
        try {
            var vaultPlugin = Bukkit.getPluginManager().getPlugin("Vault");
            if (vaultPlugin == null) return null;
            Class<?> typ = Class.forName("net.milkbowl.vault.economy.Economy", true,
                    vaultPlugin.getClass().getClassLoader());
            var rejestracja = Bukkit.getServicesManager().getRegistration(typ);
            return rejestracja == null ? null : new Vault(typ, rejestracja.getProvider());
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private record Vault(Class<?> typ, Object ekonomia) {
        private Object wywolaj(String metoda, Class<?>[] typy, Object... args) {
            try {
                return typ.getMethod(metoda, typy).invoke(ekonomia, args);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Blad Vault: " + metoda, e);
            }
        }

        double saldo(OfflinePlayer g) {
            return ((Number) wywolaj("getBalance", new Class<?>[]{OfflinePlayer.class}, g)).doubleValue();
        }

        /** metoda: depositPlayer lub withdrawPlayer. */
        boolean transakcja(String metoda, OfflinePlayer g, double ile) {
            Object wynik = wywolaj(metoda, new Class<?>[]{OfflinePlayer.class, double.class}, g, ile);
            try {
                return (boolean) wynik.getClass().getMethod("transactionSuccess").invoke(wynik);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Blad Vault: transactionSuccess", e);
            }
        }
    }
}

package com.jacob.jjk.compat.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.snbt.SNBT;
import dev.ftb.mods.ftblibrary.snbt.SNBTCompoundTag;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * FTB Quests support. Only touched when FTB Quests is installed (see JJKMod), so nothing here loads without it.
 *
 * - Registers the "jjk:sorcerer_xp" reward type.
 * - Installs the mod's quest book: its chapters go into config/ftbquests/quests/chapters (one file each, jjk_*.snbt),
 *   inside their own "Jujutsu Sorcery" chapter group, next to whatever book the pack already has. The marker file
 *   jjk_quest_book.txt records which version was installed; a newer mod version rewrites only its own chapter files.
 *   Write "keep" in the marker to stop that (for packs that edit the chapters).
 */
public final class FtbQuestsCompat {
    static final Logger LOG = LoggerFactory.getLogger("JJK-Quests");
    /** Bump when the shipped chapters change, so existing installs pick them up. */
    public static final int BOOK_VERSION = 8;
    public static final String GROUP_ID = "4A4A4B0000000001";
    public static final String MARKER = "jjk_quest_book.txt";

    public static RewardType SORCERER_XP;

    private FtbQuestsCompat() {}

    public static void init() {
        SORCERER_XP = RewardTypes.register(ResourceLocation.fromNamespaceAndPath("jjk", "sorcerer_xp"), SorcererXpReward::new,
                () -> Icon.getIcon("jjk:item/sorcerer_xp"));
        if (QuestBookTest.ENABLED) {   // dev only: /jjkquesttest runs QuestBookTest on the calling player
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> QuestBookTest.tick());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) ->
                    e.getDispatcher().register(net.minecraft.commands.Commands.literal("jjkquesttest").requires(s -> s.hasPermission(2))
                            .executes(c -> { QuestBookTest.start(c.getSource().getPlayerOrException()); return 1; })));
        }
        try {
            install(FMLPaths.CONFIGDIR.get().resolve("ftbquests/quests"));
        } catch (Exception e) {
            LOG.error("Couldn't install the Jujutsu Sorcery quest book", e);
        }
    }

    /** Copies the chapters in if they're missing or older than this version. Returns true if it wrote anything. */
    public static boolean install(Path quests) throws Exception {
        Path marker = quests.resolve(MARKER);
        if (Files.exists(marker)) {
            String m = Files.readString(marker).trim();
            if (m.toLowerCase().startsWith("keep")) return false;
            try {
                if (Integer.parseInt(m) >= BOOK_VERSION) return false;
            } catch (NumberFormatException ignored) {}
        }
        List<String> files = new ArrayList<>();
        try (InputStream in = FtbQuestsCompat.class.getResourceAsStream("/jjk_quests/index.txt")) {
            if (in == null) throw new IllegalStateException("jjk_quests/index.txt missing from the jar");
            new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().map(String::trim).filter(s -> !s.isEmpty()).forEach(files::add);
        }
        Files.createDirectories(quests.resolve("chapters"));
        for (String f : files) {
            try (InputStream in = FtbQuestsCompat.class.getResourceAsStream("/jjk_quests/" + f)) {
                if (in == null) throw new IllegalStateException("jjk_quests/" + f + " missing from the jar");
                Files.copy(in, quests.resolve(f), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        addGroup(quests.resolve("chapter_groups.snbt"));
        Files.writeString(marker, Integer.toString(BOOK_VERSION));
        LOG.info("Installed the Jujutsu Sorcery quest book (version {}, {} chapters) into {}", BOOK_VERSION, files.size(), quests);
        return true;
    }

    /** Adds the mod's chapter group to chapter_groups.snbt, keeping the pack's own groups. */
    static void addGroup(Path file) {
        SNBTCompoundTag root = Files.exists(file) ? SNBT.read(file) : null;
        if (root == null) root = new SNBTCompoundTag();
        ListTag groups = root.getList("chapter_groups", Tag.TAG_COMPOUND);
        for (int i = 0; i < groups.size(); i++)
            if (GROUP_ID.equals(groups.getCompound(i).getString("id"))) return;
        CompoundTag g = new CompoundTag();
        g.putString("id", GROUP_ID);
        g.putString("title", "Jujutsu Sorcery");
        groups.add(g);
        root.put("chapter_groups", groups);
        SNBT.write(file, root);
    }
}

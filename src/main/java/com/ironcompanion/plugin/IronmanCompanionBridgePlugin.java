package com.ironcompanion.plugin;

import com.google.gson.Gson;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Read-only bridge: periodically writes a JSON snapshot of the state the player can already see
 * (skills, inventory, equipment, last opened bank, quest states) to a local file that the
 * Ironman Companion app reads. It never performs actions, clicks or sends anything over the network.
 */
@PluginDescriptor(
    name = "Ironman Companion Bridge",
    description = "Writes a read-only local snapshot (skills, inventory, bank, quests) for the Ironman Companion app.",
    tags = {"ironman", "companion", "snapshot"},
    enabledByDefault = false
)
public class IronmanCompanionBridgePlugin extends Plugin {
    private static final Logger log = LoggerFactory.getLogger(IronmanCompanionBridgePlugin.class);

    @Inject
    private Client client;

    @Inject
    private IronmanCompanionBridgeConfig config;

    @Inject
    private Gson gson;

    private Gson snapshotGson;

    private ScheduledExecutorService executor;

    private volatile List<SnapshotWriter.ItemEntry> lastBank;

    private volatile boolean dirty = true;

    @Override
    protected void startUp() {
        log.info("Ironman Companion Bridge starting");
        // Use the client's injected Gson instead of creating a fresh instance.
        snapshotGson = gson.newBuilder().setPrettyPrinting().create();
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ironman-companion-bridge");
            thread.setDaemon(true);
            return thread;
        });
        executor = scheduler;
        long interval = Math.max(1, config.intervalSeconds());
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                writeSnapshotIfDirty();
            } catch (Exception e) {
                log.warn("Failed to write Ironman Companion snapshot", e);
            }
        }, 0L, interval, TimeUnit.SECONDS);
    }

    @Override
    protected void shutDown() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        log.info("Ironman Companion Bridge stopped");
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event) {
        int containerId = event.getContainerId();
        if (containerId == InventoryID.BANK) {
            lastBank = toStacks(event.getItemContainer());
        } else if (containerId == InventoryID.INV || containerId == InventoryID.WORN) {
            dirty = true;
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event) {
        if (event.getGameState() == GameState.LOGIN_SCREEN) {
            lastBank = null;
            dirty = true;
        }
    }

    @Subscribe
    public void onStatChanged(StatChanged event) {
        dirty = true;
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event) {
        dirty = true;
    }

    private void writeSnapshotIfDirty() throws Exception {
        if (!dirty) {
            return;
        }
        if (client.getGameState() != GameState.LOGGED_IN) {
            dirty = false;
            return;
        }
        dirty = false;

        List<SnapshotWriter.ItemEntry> bank = lastBank;
        SnapshotWriter.Snapshot snapshot = new SnapshotWriter.Snapshot();
        snapshot.generatedAt = Instant.now().toString();
        snapshot.loggedIn = true;
        snapshot.skills = collectSkills();
        snapshot.inventory = toStacks(client.getItemContainer(InventoryID.INV));
        snapshot.equipment = toStacks(client.getItemContainer(InventoryID.WORN));
        snapshot.bank = bank != null ? bank : new ArrayList<>();
        snapshot.bankKnown = bank != null;
        snapshot.questsFinished = collectQuests(QuestState.FINISHED);
        snapshot.questsInProgress = collectQuests(QuestState.IN_PROGRESS);
        SnapshotWriter.write(snapshot, snapshotPath(), snapshotGson);
    }

    private Path snapshotPath() {
        return SnapshotWriter.resolvePath(config.outputPath(), System.getProperty("user.home"));
    }

    @SuppressWarnings("deprecation")
    private Map<String, SnapshotWriter.SkillEntry> collectSkills() {
        Map<String, SnapshotWriter.SkillEntry> skills = new LinkedHashMap<>();
        for (Skill skill : Skill.values()) {
            if (skill == Skill.OVERALL) {
                continue;
            }
            skills.put(skill.name(), new SnapshotWriter.SkillEntry(
                client.getRealSkillLevel(skill),
                client.getBoostedSkillLevel(skill),
                client.getSkillExperience(skill)
            ));
        }
        return skills;
    }

    private List<String> collectQuests(QuestState state) {
        List<String> names = new ArrayList<>();
        for (Quest quest : Quest.values()) {
            if (quest.getState(client) == state) {
                names.add(quest.getName());
            }
        }
        Collections.sort(names);
        return names;
    }

    private static List<SnapshotWriter.ItemEntry> toStacks(ItemContainer container) {
        List<SnapshotWriter.ItemEntry> items = new ArrayList<>();
        if (container == null) {
            return items;
        }
        Item[] containerItems = container.getItems();
        if (containerItems == null) {
            return items;
        }
        for (Item item : containerItems) {
            if (item.getId() > 0 && item.getQuantity() > 0) {
                items.add(new SnapshotWriter.ItemEntry(item.getId(), item.getQuantity()));
            }
        }
        return items;
    }
}

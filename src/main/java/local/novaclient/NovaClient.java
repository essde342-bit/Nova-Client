package local.novaclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Properties;

/**
 * Main client entrypoint and module runtime.
 * Module state is persisted in config/novaclient.properties.
 */
public final class NovaClient implements ClientModInitializer {
    public enum Category {
        COMBAT("Combat"),
        PLAYER("Player"),
        VISUAL("Visual"),
        WORLD("World");

        public final String title;

        Category(String title) {
            this.title = title;
        }
    }

    public enum Feature {
        KILLAURA("KillAura", "Attacks the closest visible target", Category.COMBAT, true),
        TRIGGERBOT("Triggerbot", "Attacks a living target under the crosshair", Category.COMBAT, true),
        AUTOTOTEM("AutoTotem", "Moves a totem into your offhand", Category.PLAYER, true),
        AUTOARMOR("AutoArmor", "Equips armor from your inventory", Category.PLAYER, true),
        FREECAM("Freecam", "Camera detachment is not implemented yet", Category.PLAYER, false),
        FULLBRIGHT("Fullbright", "Raises gamma while the module is enabled", Category.VISUAL, true),
        ESP("ESP", "Entity outlines are not implemented yet", Category.VISUAL, false),
        NAMETAGS("Nametags", "Custom nametags are not implemented yet", Category.VISUAL, false),
        XRAY("Xray", "X-ray block rendering is not implemented yet", Category.VISUAL, false),
        CHESTSTEALER("ChestStealer", "Quick-moves items from open containers", Category.WORLD, true);

        public final String title;
        public final String description;
        public final Category category;
        public final boolean implemented;
        public boolean enabled;

        Feature(String title, String description, Category category, boolean implemented) {
            this.title = title;
            this.description = description;
            this.category = category;
            this.implemented = implemented;
        }

        public void toggle() {
            if (!implemented) return;
            enabled = !enabled;
            saveConfig();
        }

        private void setEnabled(boolean value) {
            enabled = implemented && value;
        }
    }

    private static final String CONFIG_FILE = "novaclient.properties";
    private static final double COMBAT_RANGE = 4.0;

    private static KeyBinding menuKey;
    private static double oldGamma = -1.0;
    private static int totemCooldown;
    private static int armorCooldown;
    private static int chestDelay;

    @Override
    public void onInitializeClient() {
        loadConfig();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.novaclient.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.novaclient.keys"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(NovaClient::tick);
    }

    private static void tick(MinecraftClient client) {
        while (menuKey.wasPressed()) {
            client.setScreen(new NovaScreen());
        }

        if (client.player == null || client.world == null || client.interactionManager == null) {
            restoreGamma(client);
            totemCooldown = 0;
            armorCooldown = 0;
            chestDelay = 0;
            return;
        }

        updateFullbright(client);

        // Combat actions are never run while a screen is open.
        if (client.currentScreen == null) {
            boolean triggered = runTriggerbot(client);
            if (!triggered) runKillAura(client);
            runAutoTotem(client);
            runAutoArmor(client);
        } else {
            // Avoid carrying an old cooldown into the next inventory/container session.
            totemCooldown = 0;
            armorCooldown = 0;
        }

        runChestStealer(client);
    }

    private static void updateFullbright(MinecraftClient client) {
        if (enabled(Feature.FULLBRIGHT)) {
            if (oldGamma < 0.0) oldGamma = client.options.getGamma().getValue();
            client.options.getGamma().setValue(16.0);
        } else {
            restoreGamma(client);
        }
    }

    private static void restoreGamma(MinecraftClient client) {
        if (oldGamma >= 0.0) {
            client.options.getGamma().setValue(oldGamma);
            oldGamma = -1.0;
        }
    }

    private static boolean runTriggerbot(MinecraftClient client) {
        if (!enabled(Feature.TRIGGERBOT) || !(client.crosshairTarget instanceof EntityHitResult hit)) {
            return false;
        }

        if (!(hit.getEntity() instanceof LivingEntity target) || !isValidTarget(client, target)) {
            return false;
        }

        if (client.player.getAttackCooldownProgress(0.0f) < 0.92f) return false;
        attack(client, target);
        return true;
    }

    private static void runKillAura(MinecraftClient client) {
        if (!enabled(Feature.KILLAURA)) return;

        Box searchBox = client.player.getBoundingBox().expand(COMBAT_RANGE);
        client.world.getEntitiesByClass(LivingEntity.class, searchBox,
                        target -> isValidTarget(client, target)
                                && client.player.squaredDistanceTo(target) <= COMBAT_RANGE * COMBAT_RANGE
                                && client.player.canSee(target))
                .stream()
                .min(Comparator.comparingDouble(client.player::squaredDistanceTo))
                .ifPresent(target -> {
                    if (client.player.getAttackCooldownProgress(0.0f) >= 0.92f) {
                        client.player.lookAt(
                                net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,
                                target.getEyePos()
                        );
                        attack(client, target);
                    }
                });
    }

    private static boolean isValidTarget(MinecraftClient client, LivingEntity target) {
        if (!target.isAlive() || target == client.player) return false;
        return !(target instanceof PlayerEntity player && (player.isSpectator() || player.isCreative()));
    }

    private static void attack(MinecraftClient client, LivingEntity target) {
        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);
    }

    private static void runAutoTotem(MinecraftClient client) {
        if (!enabled(Feature.AUTOTOTEM)) return;
        if (client.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        if (totemCooldown > 0) {
            totemCooldown--;
            return;
        }

        totemCooldown = 6;
        for (int inventoryIndex = 0; inventoryIndex < client.player.getInventory().size(); inventoryIndex++) {
            if (!client.player.getInventory().getStack(inventoryIndex).isOf(Items.TOTEM_OF_UNDYING)) continue;

            // Player inventory indices 0-8 map to handler slots 36-44; 9-35 map directly.
            int handlerSlot = inventoryIndex < 9 ? inventoryIndex + 36 : inventoryIndex;
            client.interactionManager.clickSlot(
                    client.player.currentScreenHandler.syncId,
                    handlerSlot,
                    40,
                    SlotActionType.SWAP,
                    client.player
            );
            break;
        }
    }

    private static void runAutoArmor(MinecraftClient client) {
        if (!enabled(Feature.AUTOARMOR)) return;
        if (armorCooldown > 0) {
            armorCooldown--;
            return;
        }

        armorCooldown = 12;
        // Only scan the main inventory and hotbar. Equipped armor slots are not included.
        for (int slot = 9; slot <= 44; slot++) {
            if (slot >= client.player.currentScreenHandler.slots.size()) break;
            if (client.player.currentScreenHandler.getSlot(slot).getStack().getItem() instanceof ArmorItem) {
                client.interactionManager.clickSlot(
                        client.player.currentScreenHandler.syncId,
                        slot,
                        0,
                        SlotActionType.QUICK_MOVE,
                        client.player
                );
                break; // One armor move per cooldown; keeps slot updates in sync.
            }
        }
    }

    private static void runChestStealer(MinecraftClient client) {
        if (!enabled(Feature.CHESTSTEALER)
                || !(client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.GenericContainerScreen)
                || !(client.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) {
            chestDelay = 0;
            return;
        }

        if (chestDelay > 0) {
            chestDelay--;
            return;
        }
        chestDelay = 4;

        int containerSlots = handler.getRows() * 9;
        for (int slot = 0; slot < containerSlots; slot++) {
            if (handler.getSlot(slot).getStack().isEmpty()) continue;
            client.interactionManager.clickSlot(
                    handler.syncId,
                    slot,
                    0,
                    SlotActionType.QUICK_MOVE,
                    client.player
            );
            break;
        }
    }

    public static boolean enabled(Feature feature) {
        return feature.enabled;
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE);
    }

    private static void loadConfig() {
        Path path = configPath();
        if (!Files.isRegularFile(path)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            for (Feature feature : Feature.values()) {
                String value = properties.getProperty("module." + feature.name());
                feature.setEnabled(Boolean.parseBoolean(value));
            }
        } catch (IOException exception) {
            System.err.println("[NovaClient] Could not read config: " + exception.getMessage());
        }
    }

    public static void saveConfig() {
        Properties properties = new Properties();
        for (Feature feature : Feature.values()) {
            properties.setProperty("module." + feature.name(), Boolean.toString(feature.enabled));
        }

        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "Nova Client module settings");
            }
        } catch (IOException exception) {
            System.err.println("[NovaClient] Could not save config: " + exception.getMessage());
        }
    }
}
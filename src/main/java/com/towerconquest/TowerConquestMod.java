package com.towerconquest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class TowerConquestMod implements ModInitializer {
    public static final String MOD_ID = "tower_conquest";
    public static final Identifier OPEN_MENU = new Identifier(MOD_ID, "open_menu");
    public static final Identifier START_MATCH = new Identifier(MOD_ID, "start_match");
    public static final Identifier SUMMON_UNIT = new Identifier(MOD_ID, "summon_unit");
    public static final Identifier USE_ABILITY = new Identifier(MOD_ID, "use_ability");
    public static final Identifier SYNC_STATS = new Identifier(MOD_ID, "sync_stats");

    private static final String MANA_OBJECTIVE = "tc_mana";
    private static final int MAX_MANA = 500;
    private static final Set<String> BUILT_DIMENSIONS = new HashSet<>();
    private static MatchMode mode = MatchMode.NONE;
    private static boolean running;
    private static int wave;
    private static long ticks;
    private static BlockPos arenaSpawn;

    @Override
    public void onInitialize() {
        registerNetwork();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            BUILT_DIMENSIONS.clear();
            arenaSpawn = null;
            running = false;
            mode = MatchMode.NONE;
            wave = 0;
            ticks = 0;
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            ServerWorld world = player.getServerWorld();
            server.execute(() -> {
                String dimension = world.getRegistryKey().getValue().toString();
                if (!BUILT_DIMENSIONS.contains(dimension)) {
                    arenaSpawn = ArenaBuilder.build(world);
                    BUILT_DIMENSIONS.add(dimension);
                } else if (arenaSpawn == null) {
                    arenaSpawn = ArenaBuilder.build(world);
                }

                if (getMana(server, player) <= 0) setMana(server, player, 150);
                if (running) {
                    if (mode == MatchMode.COOP) setTeam(player, "coop");
                    else assignDuelTeam(server, player);
                    teleportToTeamSpawn(player);
                } else if (arenaSpawn != null) {
                    player.requestTeleport(arenaSpawn.getX() + 0.5, arenaSpawn.getY(), arenaSpawn.getZ() + 7.5);
                }

                ServerPlayNetworking.send(player, OPEN_MENU, PacketByteBufs.create());
                syncStats(server, player);
            });
        });

        ServerTickEvents.END_SERVER_TICK.register(TowerConquestMod::tick);
    }

    private static void registerNetwork() {
        ServerPlayNetworking.registerGlobalReceiver(START_MATCH, (server, player, handler, buf, responseSender) -> {
            String selected = buf.readString(16);
            server.execute(() -> startMatch(server, player, selected));
        });
        ServerPlayNetworking.registerGlobalReceiver(SUMMON_UNIT, (server, player, handler, buf, responseSender) -> {
            String id = buf.readString(32);
            server.execute(() -> summon(server, player, id));
        });
        ServerPlayNetworking.registerGlobalReceiver(USE_ABILITY, (server, player, handler, buf, responseSender) -> {
            String id = buf.readString(32);
            server.execute(() -> useAbility(server, player, id));
        });
    }

    private static void startMatch(MinecraftServer server, ServerPlayerEntity initiator, String selected) {
        MatchMode chosen = switch (selected.toLowerCase(Locale.ROOT)) {
            case "duel" -> MatchMode.DUEL;
            case "coop" -> MatchMode.COOP;
            default -> MatchMode.NONE;
        };
        if (chosen == MatchMode.NONE) return;
        if (running) {
            initiator.sendMessage(Text.literal("Матч уже идёт. Открой управление клавишей G."), false);
            return;
        }

        running = true;
        mode = chosen;
        wave = 0;
        ticks = 0;

        int index = 0;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            setMana(server, player, 150);
            clearTeams(player);
            if (chosen == MatchMode.COOP) {
                setTeam(player, "coop");
            } else {
                setTeam(player, index++ % 2 == 0 ? "red" : "blue");
            }
            teleportToTeamSpawn(player);
        }

        String message = chosen == MatchMode.DUEL
                ? "⚔ PvP-дуэль началась. Красная и синяя башни готовы!"
                : "🤝 Кооператив начался. Первая волна прибудет через 45 секунд.";
        server.getPlayerManager().broadcast(Text.literal(message), false);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) syncStats(server, player);
    }

    private static void summon(MinecraftServer server, ServerPlayerEntity player, String id) {
        Unit unit = Unit.byId(id);
        if (unit == null || !running) {
            player.sendMessage(Text.literal("Сначала выбери режим в меню."), false);
            return;
        }
        if (mode == MatchMode.DUEL && !hasTeam(player, "red") && !hasTeam(player, "blue")) {
            player.sendMessage(Text.literal("Ты ещё не выбрал сторону."), false);
            return;
        }

        int mana = getMana(server, player);
        if (mana < unit.cost) {
            player.sendMessage(Text.literal("Не хватает маны: нужно " + unit.cost + ", у тебя " + mana + "."), false);
            return;
        }

        ServerWorld world = player.getServerWorld();
        MobEntity mob = unit.type.create(world);
        if (mob == null) return;

        Vec3d look = player.getRotationVec(1.0F);
        double x = player.getX() + look.x * 2.5;
        double z = player.getZ() + look.z * 2.5;
        mob.refreshPositionAndAngles(x, player.getY(), z, player.getYaw(), 0);
        mob.setCustomName(Text.literal(unit.name));
        mob.setCustomNameVisible(true);
        mob.setPersistent();
        mob.addCommandTag("tc_unit");
        mob.addCommandTag("tc_unit_" + unit.id);
        for (String tag : List.of("tc_red", "tc_blue", "tc_coop")) {
            if (player.getCommandTags().contains(tag)) mob.addCommandTag(tag);
        }

        setStats(mob, unit.health, unit.damage, unit.speed);
        equipUnit(mob, unit.id);
        if (!world.spawnEntity(mob)) return;

        setMana(server, player, mana - unit.cost);
        player.sendMessage(Text.literal("Призван: " + unit.name + "  |  −" + unit.cost + " маны"), false);
        syncStats(server, player);
    }

    private static void useAbility(MinecraftServer server, ServerPlayerEntity player, String id) {
        Unit unit = Unit.byId(id);
        if (unit == null || !running) return;
        int mana = getMana(server, player);
        if (mana < unit.abilityCost) {
            player.sendMessage(Text.literal("Для способности нужно " + unit.abilityCost + " маны."), false);
            return;
        }

        Box area = player.getBoundingBox().expand(10);
        List<MobEntity> allies = player.getWorld().getEntitiesByClass(MobEntity.class, area,
                mob -> mob.getCommandTags().contains("tc_unit") && isSameTeam(player, mob));
        List<LivingEntity> enemies = player.getWorld().getEntitiesByClass(LivingEntity.class, area,
                entity -> isEnemy(player, entity));

        switch (unit.id) {
            case "hrun" -> {
                buff(allies, StatusEffects.RESISTANCE, 220, 1);
                buff(allies, StatusEffects.REGENERATION, 120, 1);
                debuff(enemies, StatusEffects.WEAKNESS, 100, 1);
                player.sendMessage(Text.literal("Хрюн IV издал императорское хрюканье!"), false);
            }
            case "ronin" -> buff(allies, StatusEffects.SPEED, 180, 2);
            case "golem" -> buff(allies, StatusEffects.RESISTANCE, 240, 2);
            case "storm_mage" -> debuff(enemies, StatusEffects.SLOWNESS, 120, 2);
            case "burrower" -> buff(allies, StatusEffects.INVISIBILITY, 100, 0);
            case "rune_knight" -> {
                buff(allies, StatusEffects.RESISTANCE, 200, 1);
                buff(allies, StatusEffects.REGENERATION, 160, 1);
            }
            case "chicken_knight" -> {
                buff(allies, StatusEffects.SPEED, 180, 1);
                player.sendMessage(Text.literal("КУДАХ-ТАКТИКА активирована!"), false);
            }
            case "goblin_accountant" -> {
                buff(allies, StatusEffects.STRENGTH, 180, 0);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 240, 1));
            }
            default -> { return; }
        }

        setMana(server, player, mana - unit.abilityCost);
        player.sendMessage(Text.literal("Способность «" + unit.ability + "» использована."), false);
        syncStats(server, player);
    }

    private static void tick(MinecraftServer server) {
        if (!running) return;
        ticks++;
        if (ticks % 20 == 0) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                setMana(server, player, Math.min(MAX_MANA, getMana(server, player) + 2));
                syncStats(server, player);
            }
            updateTargets(server);
        }
        if (mode == MatchMode.COOP && ticks % 900 == 0) spawnWave(server);
    }

    private static void spawnWave(MinecraftServer server) {
        wave++;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ServerWorld world = player.getServerWorld();
            int count = Math.min(3 + wave, 14);
            for (int i = 0; i < count; i++) {
                EntityType<? extends MobEntity> type = switch (i % 4) {
                    case 0 -> EntityType.ZOMBIE;
                    case 1 -> EntityType.SKELETON;
                    case 2 -> EntityType.SPIDER;
                    default -> EntityType.PILLAGER;
                };
                MobEntity enemy = type.create(world);
                if (enemy == null) continue;
                double angle = Math.PI * 2 * i / Math.max(1, count);
                enemy.refreshPositionAndAngles(
                        player.getX() + Math.cos(angle) * 15,
                        player.getY(),
                        player.getZ() + Math.sin(angle) * 15,
                        player.getYaw(), 0);
                enemy.setPersistent();
                enemy.addCommandTag("tc_enemy");
                enemy.setCustomName(Text.literal("Отряд волны " + wave));
                enemy.setCustomNameVisible(true);
                double hp = 24 + wave * 5;
                setStats(enemy, hp, 3 + wave * 0.7, 0.24);
                world.spawnEntity(enemy);
            }
        }
        server.getPlayerManager().broadcast(Text.literal("ВОЛНА " + wave + "! Противник приближается."), false);
    }

    private static void updateTargets(MinecraftServer server) {
        if (arenaSpawn == null) return;
        // Only inspect entities around the arena instead of querying the entire world.
        Box arenaBounds = new Box(arenaSpawn).expand(40.0, 20.0, 48.0);
        for (ServerWorld world : server.getWorlds()) {
            List<MobEntity> units = world.getEntitiesByClass(MobEntity.class, arenaBounds,
                    mob -> mob.getCommandTags().contains("tc_unit") || mob.getCommandTags().contains("tc_enemy"));
            for (MobEntity mob : units) {
                LivingEntity currentTarget = mob.getTarget();
                if (currentTarget != null && currentTarget.isAlive() && isTargetFor(mob, currentTarget)) continue;
                mob.setTarget(null);

                List<LivingEntity> candidates = world.getEntitiesByClass(LivingEntity.class,
                        mob.getBoundingBox().expand(24),
                        target -> target != mob && target.isAlive() && isTargetFor(mob, target));
                LivingEntity nearest = null;
                double nearestDistance = Double.MAX_VALUE;
                for (LivingEntity candidate : candidates) {
                    double distance = mob.squaredDistanceTo(candidate);
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = candidate;
                    }
                }
                if (nearest != null) mob.setTarget(nearest);
            }
        }
    }

    private static boolean isTargetFor(MobEntity source, LivingEntity target) {
        if (source.getCommandTags().contains("tc_enemy")) {
            return target instanceof ServerPlayerEntity || target.getCommandTags().contains("tc_unit");
        }
        if (source.getCommandTags().contains("tc_red")) return target.getCommandTags().contains("tc_blue") || target.getCommandTags().contains("tc_enemy");
        if (source.getCommandTags().contains("tc_blue")) return target.getCommandTags().contains("tc_red") || target.getCommandTags().contains("tc_enemy");
        if (source.getCommandTags().contains("tc_coop")) return target.getCommandTags().contains("tc_enemy");
        return false;
    }

    private static boolean isSameTeam(ServerPlayerEntity player, MobEntity mob) {
        for (String team : List.of("tc_red", "tc_blue", "tc_coop")) {
            if (player.getCommandTags().contains(team) && mob.getCommandTags().contains(team)) return true;
        }
        return false;
    }

    private static boolean isEnemy(ServerPlayerEntity player, LivingEntity entity) {
        if (entity == player) return false;
        if (entity.getCommandTags().contains("tc_enemy")) return true;
        if (player.getCommandTags().contains("tc_red")) return entity.getCommandTags().contains("tc_blue");
        if (player.getCommandTags().contains("tc_blue")) return entity.getCommandTags().contains("tc_red");
        return false;
    }

    private static void buff(List<? extends LivingEntity> targets, net.minecraft.entity.effect.StatusEffect effect, int duration, int amplifier) {
        for (LivingEntity entity : targets) entity.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier));
    }

    private static void debuff(List<? extends LivingEntity> targets, net.minecraft.entity.effect.StatusEffect effect, int duration, int amplifier) {
        for (LivingEntity entity : targets) entity.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier));
    }

    private static void equipUnit(MobEntity mob, String id) {
        switch (id) {
            case "hrun" -> {
                mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                mob.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
            }
            case "ronin" -> {
                mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
                mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            }
            case "golem" -> mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            case "storm_mage" -> mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BLAZE_ROD));
            case "rune_knight" -> {
                mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                mob.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            }
            case "chicken_knight" -> mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            case "goblin_accountant" -> {
                mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WRITABLE_BOOK));
            }
            default -> { }
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) mob.setEquipmentDropChance(slot, 0.0F);
    }

    private static void setStats(LivingEntity entity, double health, double damage, double speed) {
        setAttribute(entity, EntityAttributes.GENERIC_MAX_HEALTH, health);
        setAttribute(entity, EntityAttributes.GENERIC_ATTACK_DAMAGE, damage);
        setAttribute(entity, EntityAttributes.GENERIC_MOVEMENT_SPEED, speed);
        entity.setHealth((float) health);
    }

    private static void setAttribute(LivingEntity entity, EntityAttribute attribute, double value) {
        EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    private static void teleportToTeamSpawn(ServerPlayerEntity player) {
        if (arenaSpawn == null) return;
        double x = arenaSpawn.getX() + 0.5;
        double z = arenaSpawn.getZ();
        if (hasTeam(player, "red")) z -= 10;
        else if (hasTeam(player, "blue")) z += 10;
        else z += 7;
        player.requestTeleport(x, arenaSpawn.getY(), z);
    }

    private static void assignDuelTeam(MinecraftServer server, ServerPlayerEntity player) {
        if (hasTeam(player, "red") || hasTeam(player, "blue")) return;
        int red = 0;
        int blue = 0;
        for (ServerPlayerEntity online : server.getPlayerManager().getPlayerList()) {
            if (hasTeam(online, "red")) red++;
            if (hasTeam(online, "blue")) blue++;
        }
        setTeam(player, red <= blue ? "red" : "blue");
    }

    private static void clearTeams(ServerPlayerEntity player) {
        player.getCommandTags().remove("tc_red");
        player.getCommandTags().remove("tc_blue");
        player.getCommandTags().remove("tc_coop");
    }

    private static void setTeam(ServerPlayerEntity player, String team) {
        clearTeams(player);
        player.addCommandTag("tc_" + team);
    }

    private static boolean hasTeam(ServerPlayerEntity player, String team) {
        return player.getCommandTags().contains("tc_" + team);
    }

    private static void ensureManaObjective(MinecraftServer server) {
        Scoreboard scoreboard = server.getScoreboard();
        if (scoreboard.getNullableObjective(MANA_OBJECTIVE) == null) {
            ScoreboardObjective objective = scoreboard.addObjective(MANA_OBJECTIVE, ScoreboardCriterion.DUMMY,
                    Text.literal("Мана"), ScoreboardCriterion.RenderType.INTEGER);
        }
    }

    private static int getMana(MinecraftServer server, ServerPlayerEntity player) {
        ensureManaObjective(server);
        return server.getScoreboard().getPlayerScore(player.getEntityName(),
                server.getScoreboard().getNullableObjective(MANA_OBJECTIVE)).getScore();
    }

    private static void setMana(MinecraftServer server, ServerPlayerEntity player, int amount) {
        ensureManaObjective(server);
        server.getScoreboard().getPlayerScore(player.getEntityName(),
                server.getScoreboard().getNullableObjective(MANA_OBJECTIVE)).setScore(Math.max(0, amount));
    }

    private static void syncStats(MinecraftServer server, ServerPlayerEntity player) {
        var buffer = PacketByteBufs.create();
        buffer.writeInt(getMana(server, player));
        buffer.writeInt(wave);
        buffer.writeString(mode.name().toLowerCase(Locale.ROOT));
        ServerPlayNetworking.send(player, SYNC_STATS, buffer);
    }

    private enum MatchMode { NONE, DUEL, COOP }

    private record Unit(String id, String name, String ability, int cost, int abilityCost,
                        double health, double damage, double speed, EntityType<? extends MobEntity> type) {
        static Unit byId(String id) {
            return switch (id.toLowerCase(Locale.ROOT)) {
                case "hrun" -> new Unit("hrun", "Хрюн IV — Император", "Императорское хрюканье", 350, 80, 2500, 110, 0.24, EntityType.HOGLIN);
                case "ronin" -> new Unit("ronin", "Теневой ронин", "Шаг тени", 70, 40, 90, 16, 0.34, EntityType.WITHER_SKELETON);
                case "golem" -> new Unit("golem", "Кристальный голем", "Кристальная броня", 160, 70, 420, 28, 0.16, EntityType.IRON_GOLEM);
                case "storm_mage" -> new Unit("storm_mage", "Штормовой маг", "Грозовой разряд", 120, 55, 75, 12, 0.23, EntityType.WITCH);
                case "burrower" -> new Unit("burrower", "Подкопник", "Подземный рывок", 90, 40, 110, 18, 0.30, EntityType.CAVE_SPIDER);
                case "rune_knight" -> new Unit("rune_knight", "Рунный рыцарь", "Рунический щит", 110, 45, 220, 22, 0.19, EntityType.VINDICATOR);
                case "chicken_knight" -> new Unit("chicken_knight", "Курицарь", "Боевой клекот", 60, 30, 55, 8, 0.26, EntityType.CHICKEN);
                case "goblin_accountant" -> new Unit("goblin_accountant", "Гоблин-бухгалтер", "Аудит реальности", 80, 35, 95, 10, 0.27, EntityType.PILLAGER);
                default -> null;
            };
        }
    }
}

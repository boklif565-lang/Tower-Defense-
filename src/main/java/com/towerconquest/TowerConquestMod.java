package com.towerconquest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TowerConquestMod implements ModInitializer {
    public static final String MOD_ID = "tower_conquest";
    public static final Identifier OPEN_MENU = id("open_menu");
    public static final Identifier START_MATCH = id("start_match");
    public static final Identifier SUMMON_UNIT = id("summon_unit");
    public static final Identifier USE_ABILITY = id("use_ability");
    public static final Identifier UPGRADE_MANA = id("upgrade_mana");
    public static final Identifier POSSESS_UNIT = id("possess_unit");
    public static final Identifier CONTROL_UNIT = id("control_unit");
    public static final Identifier SYNC_STATS = id("sync_stats");

    private static final String MANA_OBJECTIVE = "tc_mana";
    private static final String LEVEL_OBJECTIVE = "tc_mana_lv";
    private static final int MAX_MANA = 700;
    private static final int STARTING_MANA = 250;
    private static final int TOWER_HEALTH = 1000;
    private static final int MAX_MANA_LEVEL = 5;

    private static final Set<String> BUILT_DIMENSIONS = new HashSet<>();
    private static final Map<UUID, Long> ABILITY_COOLDOWNS = new HashMap<>();

    private static MatchMode mode = MatchMode.NONE;
    private static Difficulty difficulty = Difficulty.NORMAL;
    private static boolean running;
    private static int wave;
    private static long ticks;
    private static BlockPos arenaSpawn;

    private static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModEntities.registerAttributes();
        registerNetwork();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            BUILT_DIMENSIONS.clear();
            arenaSpawn = null;
            mode = MatchMode.NONE;
            difficulty = Difficulty.NORMAL;
            running = false;
            wave = 0;
            ticks = 0;
            ABILITY_COOLDOWNS.clear();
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

                if (getMana(server, player) <= 0) setMana(server, player, STARTING_MANA);
                getManaLevel(server, player);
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

        ServerLivingEntityEvents.AFTER_DEATH.register(TowerConquestMod::onEntityDeath);
        ServerTickEvents.END_SERVER_TICK.register(TowerConquestMod::tick);
    }

    private static void registerNetwork() {
        ServerPlayNetworking.registerGlobalReceiver(START_MATCH, (server, player, handler, buf, responseSender) -> {
            String selectedMode = buf.readString(16);
            String selectedDifficulty = buf.readString(16);
            server.execute(() -> startMatch(server, player, selectedMode, selectedDifficulty));
        });
        ServerPlayNetworking.registerGlobalReceiver(SUMMON_UNIT, (server, player, handler, buf, responseSender) -> {
            String unitId = buf.readString(32);
            server.execute(() -> summon(server, player, unitId));
        });
        ServerPlayNetworking.registerGlobalReceiver(USE_ABILITY, (server, player, handler, buf, responseSender) -> {
            String unitId = buf.readString(32);
            server.execute(() -> useAbility(server, player, unitId));
        });
        ServerPlayNetworking.registerGlobalReceiver(UPGRADE_MANA, (server, player, handler, buf, responseSender) ->
                server.execute(() -> upgradeMana(server, player)));
        ServerPlayNetworking.registerGlobalReceiver(POSSESS_UNIT, (server, player, handler, buf, responseSender) ->
                server.execute(() -> togglePossession(player)));
        ServerPlayNetworking.registerGlobalReceiver(CONTROL_UNIT, (server, player, handler, buf, responseSender) -> {
            float strafe = buf.readFloat();
            float forward = buf.readFloat();
            float yaw = buf.readFloat();
            boolean jump = buf.readBoolean();
            server.execute(() -> {
                if (player.getVehicle() instanceof UnitEntity unit
                        && unit.getCommandTags().contains("tc_unit") && isSameTeam(player, unit)) {
                    unit.setPilotInput(player, strafe, forward, yaw, jump);
                }
            });
        });
    }

    private static void startMatch(MinecraftServer server, ServerPlayerEntity initiator, String selectedMode, String selectedDifficulty) {
        MatchMode selected = switch (selectedMode.toLowerCase(Locale.ROOT)) {
            case "duel" -> MatchMode.DUEL;
            case "coop" -> MatchMode.COOP;
            default -> MatchMode.NONE;
        };
        if (selected == MatchMode.NONE) return;
        if (running) {
            initiator.sendMessage(Text.literal("Матч уже идёт. Сначала заверши текущий бой."), false);
            return;
        }

        mode = selected;
        difficulty = Difficulty.fromId(selectedDifficulty);
        running = true;
        wave = 0;
        ticks = 0;
        ABILITY_COOLDOWNS.clear();

        int index = 0;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            setMana(server, player, STARTING_MANA);
            setManaLevel(server, player, 0);
            clearTeams(player);
            if (selected == MatchMode.COOP) setTeam(player, "coop");
            else setTeam(player, index++ % 2 == 0 ? "red" : "blue");
        }

        if (!server.getPlayerManager().getPlayerList().isEmpty()) {
            ServerPlayerEntity first = server.getPlayerManager().getPlayerList().get(0);
            spawnTowerCores(first.getServerWorld());
        }

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) teleportToTeamSpawn(player);

        String modeText = selected == MatchMode.DUEL ? "PvP-дуэль" : "кооператив";
        server.getPlayerManager().broadcast(Text.literal("Начат режим " + modeText + ". Сложность: " + difficulty.label + "."), false);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) syncStats(server, player);
    }

    private static void spawnTowerCores(ServerWorld world) {
        if (arenaSpawn == null) return;
        Box area = new Box(arenaSpawn).expand(50.0, 24.0, 60.0);
        for (UnitEntity old : world.getEntitiesByClass(UnitEntity.class, area,
                entity -> entity.getCommandTags().contains("tc_tower"))) old.discard();

        spawnTowerCore(world, arenaSpawn.getX() + 0.5, arenaSpawn.getY() + 4.0, arenaSpawn.getZ() - 22.0, "red");
        spawnTowerCore(world, arenaSpawn.getX() + 0.5, arenaSpawn.getY() + 4.0, arenaSpawn.getZ() + 22.0, "blue");
    }

    private static void spawnTowerCore(ServerWorld world, double x, double y, double z, String team) {
        UnitEntity core = ModEntities.TOWER_CORE.create(world);
        if (core == null) return;
        core.refreshPositionAndAngles(x, y, z, 0.0F, 0.0F);
        core.setNoGravity(true);
        core.setInvisible(true);
        core.setPersistent();
        core.setCustomName(Text.literal(team.equals("red") ? "Красная башня" : "Синяя башня"));
        core.addCommandTag("tc_tower");
        core.addCommandTag("tc_tower_" + team);
        setStats(core, TOWER_HEALTH, 0.0, 0.0);
        world.spawnEntity(core);
    }

    private static void summon(MinecraftServer server, ServerPlayerEntity player, String id) {
        UnitSpec spec = UnitSpec.byId(id);
        if (spec == null || !running) {
            player.sendMessage(Text.literal("Сначала выбери режим в меню Tower Conquest."), false);
            return;
        }
        int mana = getMana(server, player);
        if (mana < spec.cost) {
            player.sendMessage(Text.literal("Не хватает маны: нужно " + spec.cost + ", у тебя " + mana + "."), false);
            return;
        }

        UnitEntity unit = spec.type.create(player.getServerWorld());
        if (unit == null) return;
        Vec3d look = player.getRotationVec(1.0F);
        double spawnX = player.getX() + look.x * 2.6;
        double spawnZ = player.getZ() + look.z * 2.6;
        double spawnY = player.getY();
        if (arenaSpawn != null) {
            spawnX = arenaSpawn.getX() + 0.5 + (player.getId() % 3 - 1) * 1.5;
            spawnY = arenaSpawn.getY();
            if (hasTeam(player, "red") || hasTeam(player, "coop")) spawnZ = arenaSpawn.getZ() - 15.0;
            else if (hasTeam(player, "blue")) spawnZ = arenaSpawn.getZ() + 15.0;
        }
        unit.refreshPositionAndAngles(spawnX, spawnY, spawnZ, player.getYaw(), 0.0F);
        unit.setCustomName(Text.literal(spec.name));
        unit.setCustomNameVisible(true);
        unit.setPersistent();
        unit.addCommandTag("tc_unit");
        unit.addCommandTag("tc_unit_" + spec.id);
        for (String team : List.of("red", "blue", "coop")) {
            if (hasTeam(player, team)) unit.addCommandTag("tc_" + team);
        }
        setStats(unit, spec.health, spec.damage, spec.speed);
        if (spec.id.equals("hrun")) {
            // 1000 normal health + 1500 absorption = roughly 2500 effective durability.
            unit.setAbsorptionAmount(1500.0F);
        }
        player.getServerWorld().spawnEntity(unit);
        setMana(server, player, mana - spec.cost);
        player.sendMessage(Text.literal(spec.name + " призван. −" + spec.cost + " маны."), false);
        syncStats(server, player);
    }

    private static void useAbility(MinecraftServer server, ServerPlayerEntity player, String id) {
        UnitSpec spec = UnitSpec.byId(id);
        if (spec == null || !running) return;

        long lastUse = ABILITY_COOLDOWNS.getOrDefault(player.getUuid(), -100000L);
        if (ticks - lastUse < 100) {
            player.sendMessage(Text.literal("Способности восстанавливаются. Подожди немного."), false);
            return;
        }

        int mana = getMana(server, player);
        if (mana < spec.abilityCost) {
            player.sendMessage(Text.literal("Для способности нужно " + spec.abilityCost + " маны."), false);
            return;
        }

        Box area = player.getBoundingBox().expand(22.0);
        List<UnitEntity> allies = player.getWorld().getEntitiesByClass(UnitEntity.class, area,
                entity -> entity.getCommandTags().contains("tc_unit")
                        && !entity.getCommandTags().contains("tc_enemy") && isSameTeam(player, entity));
        List<LivingEntity> enemies = player.getWorld().getEntitiesByClass(LivingEntity.class, area,
                entity -> entity != player && isEnemyForPlayer(player, entity));

        switch (spec.id) {
            case "hrun" -> {
                buff(allies, StatusEffects.RESISTANCE, 240, 1);
                buff(allies, StatusEffects.REGENERATION, 160, 1);
                debuff(enemies, StatusEffects.WEAKNESS, 120, 1);
                damageEnemies(player, enemies, 10.0F);
                player.sendMessage(Text.literal("ХРЮ-УДАР! Император усилил союзников."), false);
            }
            case "ronin" -> {
                buff(allies, StatusEffects.SPEED, 220, 2);
                buff(allies, StatusEffects.STRENGTH, 140, 1);
                buff(allies, StatusEffects.INVISIBILITY, 70, 0);
            }
            case "golem" -> {
                buff(allies, StatusEffects.RESISTANCE, 260, 2);
                buff(allies, StatusEffects.ABSORPTION, 240, 1);
            }
            case "storm_mage" -> {
                debuff(enemies, StatusEffects.SLOWNESS, 160, 2);
                damageEnemies(player, enemies, 18.0F);
                player.sendMessage(Text.literal("ГРОЗОВОЙ РАЗРЯД! Враги получили урон."), false);
            }
            case "burrower" -> {
                buff(allies, StatusEffects.INVISIBILITY, 130, 0);
                buff(allies, StatusEffects.SPEED, 130, 1);
                debuff(enemies, StatusEffects.POISON, 100, 0);
            }
            case "rune_knight" -> {
                buff(allies, StatusEffects.RESISTANCE, 220, 1);
                buff(allies, StatusEffects.REGENERATION, 180, 1);
                buff(allies, StatusEffects.ABSORPTION, 180, 0);
            }
            case "chicken_knight" -> {
                buff(allies, StatusEffects.SPEED, 220, 1);
                debuff(enemies, StatusEffects.SLOWNESS, 100, 2);
                debuff(enemies, StatusEffects.NAUSEA, 70, 0);
                player.sendMessage(Text.literal("КУДАХ-ТАКТИКА! Враг растерялся."), false);
            }
            case "goblin_accountant" -> {
                buff(allies, StatusEffects.STRENGTH, 180, 1);
                setMana(server, player, Math.min(MAX_MANA, mana - spec.abilityCost + 35));
                player.sendMessage(Text.literal("Гоблин провёл аудит: +35 маны сверху."), false);
            }
            default -> { return; }
        }

        if (!spec.id.equals("goblin_accountant")) setMana(server, player, mana - spec.abilityCost);
        ABILITY_COOLDOWNS.put(player.getUuid(), ticks);
        player.sendMessage(Text.literal("Способность «" + spec.ability + "» активирована."), false);
        syncStats(server, player);
    }

    private static void damageEnemies(ServerPlayerEntity player, List<LivingEntity> enemies, float amount) {
        for (LivingEntity enemy : enemies) enemy.damage(player.getWorld().getDamageSources().magic(), amount);
    }

    private static void upgradeMana(MinecraftServer server, ServerPlayerEntity player) {
        if (!running) {
            player.sendMessage(Text.literal("Улучшать генератор можно во время матча."), false);
            return;
        }
        int level = getManaLevel(server, player);
        if (level >= MAX_MANA_LEVEL) {
            player.sendMessage(Text.literal("Генератор уже улучшен до максимума."), false);
            return;
        }
        int cost = manaUpgradeCost(level);
        int mana = getMana(server, player);
        if (mana < cost) {
            player.sendMessage(Text.literal("Для улучшения нужно " + cost + " маны."), false);
            return;
        }
        setMana(server, player, mana - cost);
        setManaLevel(server, player, level + 1);
        player.sendMessage(Text.literal("Генератор улучшен до уровня " + (level + 1)
                + ". Теперь он производит " + manaRate(level + 1) + " маны/сек."), false);
        syncStats(server, player);
    }

    private static void togglePossession(ServerPlayerEntity player) {
        if (player.getVehicle() instanceof UnitEntity current && current.getCommandTags().contains("tc_unit")
                && isSameTeam(player, current)) {
            player.stopRiding();
            player.sendMessage(Text.literal("Ты вышел из управления бойцом."), false);
            return;
        }

        Box range = player.getBoundingBox().expand(18.0, 8.0, 18.0);
        List<UnitEntity> candidates = player.getWorld().getEntitiesByClass(UnitEntity.class, range,
                unit -> unit.getCommandTags().contains("tc_unit")
                        && !unit.getCommandTags().contains("tc_enemy") && isSameTeam(player, unit)
                        && !unit.hasPassengers());
        UnitEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (UnitEntity unit : candidates) {
            double distance = player.squaredDistanceTo(unit);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = unit;
            }
        }
        if (nearest == null) {
            player.sendMessage(Text.literal("Рядом нет свободного союзного бойца. Подойди к своему юниту."), false);
            return;
        }
        if (player.startRiding(nearest, true)) {
            player.sendMessage(Text.literal("Управление бойцом включено. WASD — движение, G — выйти."), false);
        }
    }

    private static void tick(MinecraftServer server) {
        if (!running) return;
        ticks++;
        if (ticks % 20 == 0) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                int level = getManaLevel(server, player);
                setMana(server, player, Math.min(MAX_MANA, getMana(server, player) + manaRate(level)));
                syncStats(server, player);
            }
            updateTargets(server);
            checkTowerVictory(server);
        }
        if (mode == MatchMode.COOP && ticks % difficulty.waveIntervalTicks == 0) spawnWave(server);
    }

    private static void spawnWave(MinecraftServer server) {
        if (server.getPlayerManager().getPlayerList().isEmpty() || arenaSpawn == null) return;
        ServerPlayerEntity player = server.getPlayerManager().getPlayerList().get(0);
        ServerWorld world = player.getServerWorld();
        wave++;
        int count = Math.min(3 + wave + difficulty.extraEnemies, 18);

        for (int i = 0; i < count; i++) {
            UnitSpec spec = switch (i % 5) {
                case 0 -> UnitSpec.byId("ronin");
                case 1 -> UnitSpec.byId("burrower");
                case 2 -> UnitSpec.byId("golem");
                case 3 -> UnitSpec.byId("storm_mage");
                default -> UnitSpec.byId("chicken_knight");
            };
            UnitEntity enemy = spec.type.create(world);
            if (enemy == null) continue;
            double x = arenaSpawn.getX() + ((i % 6) - 2.5) * 2.5;
            double z = arenaSpawn.getZ() + 12.0 + (i / 6) * 2.2;
            enemy.refreshPositionAndAngles(x, arenaSpawn.getY(), z, 180.0F, 0.0F);
            enemy.setPersistent();
            enemy.addCommandTag("tc_unit");
            enemy.addCommandTag("tc_enemy");
            enemy.setCustomName(Text.literal("Рейдер волны " + wave));
            enemy.setCustomNameVisible(true);
            double health = (70.0 + wave * 12.0) * difficulty.healthMultiplier;
            double damage = (7.0 + wave * 1.25) * difficulty.damageMultiplier;
            double speed = 0.23 + Math.min(0.08, wave * 0.003);
            setStats(enemy, health, damage, speed);
            world.spawnEntity(enemy);
        }
        server.getPlayerManager().broadcast(Text.literal("ВОЛНА " + wave + "! Противник: " + count + " бойцов."), false);
    }

    private static void updateTargets(MinecraftServer server) {
        if (arenaSpawn == null) return;
        Box arenaBounds = new Box(arenaSpawn).expand(42.0, 22.0, 52.0);
        for (ServerWorld world : server.getWorlds()) {
            List<UnitEntity> units = world.getEntitiesByClass(UnitEntity.class, arenaBounds,
                    entity -> entity.getCommandTags().contains("tc_unit")
                            && !entity.getCommandTags().contains("tc_tower"));
            for (UnitEntity mob : units) {
                LivingEntity current = mob.getTarget();
                if (current != null && current.isAlive() && isTargetFor(mob, current)) continue;
                mob.setTarget(null);

                List<LivingEntity> candidates = world.getEntitiesByClass(LivingEntity.class,
                        mob.getBoundingBox().expand(22.0),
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
                if (nearest == null) {
                    String targetTag = targetTowerTag(mob);
                    if (targetTag != null) nearest = findTower(world, targetTag);
                }
                if (nearest != null && nearest.isAlive()) mob.setTarget(nearest);
            }
        }
    }

    private static String targetTowerTag(UnitEntity source) {
        if (source.getCommandTags().contains("tc_enemy")) return mode == MatchMode.COOP ? "tc_tower_red" : null;
        if (source.getCommandTags().contains("tc_red")) return "tc_tower_blue";
        if (source.getCommandTags().contains("tc_blue")) return "tc_tower_red";
        return null;
    }

    private static UnitEntity findTower(ServerWorld world, String tag) {
        if (arenaSpawn == null) return null;
        Box area = new Box(arenaSpawn).expand(48.0, 24.0, 60.0);
        return world.getEntitiesByClass(UnitEntity.class, area,
                tower -> tower.getCommandTags().contains(tag) && tower.isAlive()).stream().findFirst().orElse(null);
    }

    private static boolean isTargetFor(UnitEntity source, LivingEntity target) {
        boolean targetEnemy = target.getCommandTags().contains("tc_enemy");
        boolean targetRed = target.getCommandTags().contains("tc_red") || target.getCommandTags().contains("tc_tower_red");
        boolean targetBlue = target.getCommandTags().contains("tc_blue") || target.getCommandTags().contains("tc_tower_blue");
        boolean targetCoop = target.getCommandTags().contains("tc_coop");

        if (source.getCommandTags().contains("tc_enemy")) {
            return mode == MatchMode.COOP ? targetCoop || targetRed : targetRed || targetBlue;
        }
        if (source.getCommandTags().contains("tc_red")) return targetBlue || targetEnemy;
        if (source.getCommandTags().contains("tc_blue")) return targetRed || targetEnemy;
        if (source.getCommandTags().contains("tc_coop")) return targetEnemy;
        return false;
    }

    private static boolean isEnemyForPlayer(ServerPlayerEntity player, LivingEntity target) {
        if (target == player) return false;
        if (target.getCommandTags().contains("tc_enemy")) return true;
        if (hasTeam(player, "red")) return target.getCommandTags().contains("tc_blue")
                || target.getCommandTags().contains("tc_tower_blue");
        if (hasTeam(player, "blue")) return target.getCommandTags().contains("tc_red")
                || target.getCommandTags().contains("tc_tower_red");
        return false;
    }

    private static boolean isSameTeam(ServerPlayerEntity player, UnitEntity unit) {
        for (String team : List.of("red", "blue", "coop")) {
            if (hasTeam(player, team) && unit.getCommandTags().contains("tc_" + team)) return true;
        }
        return false;
    }

    private static void onEntityDeath(LivingEntity entity, net.minecraft.entity.damage.DamageSource source) {
        if (!entity.getCommandTags().contains("tc_enemy") || !(entity.getWorld() instanceof ServerWorld world) || !running) return;
        Entity attacker = source.getAttacker();
        String team = null;
        if (attacker != null) {
            for (String candidate : List.of("red", "blue", "coop")) {
                if (attacker.getCommandTags().contains("tc_" + candidate)) {
                    team = candidate;
                    break;
                }
            }
        }

        ServerPlayerEntity rewarded = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayerEntity player : world.getServer().getPlayerManager().getPlayerList()) {
            if (team != null && !hasTeam(player, team)) continue;
            if (team == null && mode != MatchMode.COOP) continue;
            double distance = entity.squaredDistanceTo(player);
            if (distance < best && distance <= 48.0 * 48.0) {
                best = distance;
                rewarded = player;
            }
        }
        if (rewarded != null) {
            setMana(world.getServer(), rewarded, getMana(world.getServer(), rewarded) + 25);
            rewarded.sendMessage(Text.literal("За победу над врагом: +25 маны."), true);
            syncStats(world.getServer(), rewarded);
        }
    }

    private static void checkTowerVictory(MinecraftServer server) {
        if (arenaSpawn == null || server.getPlayerManager().getPlayerList().isEmpty()) return;
        ServerWorld world = server.getPlayerManager().getPlayerList().get(0).getServerWorld();
        float red = towerHealth(world, "tc_tower_red");
        float blue = towerHealth(world, "tc_tower_blue");
        if (mode == MatchMode.COOP && red <= 0.0F) {
            running = false;
            server.getPlayerManager().broadcast(Text.literal("ПОРАЖЕНИЕ! Ваша башня разрушена на волне " + wave + "."), false);
        } else if (mode == MatchMode.DUEL && (red <= 0.0F || blue <= 0.0F)) {
            running = false;
            String winner = red <= 0.0F ? "СИНЯЯ КОМАНДА" : "КРАСНАЯ КОМАНДА";
            server.getPlayerManager().broadcast(Text.literal("ПОБЕДА! " + winner + " разрушила вражескую башню."), false);
        }
    }

    private static float towerHealth(ServerWorld world, String tag) {
        UnitEntity tower = findTower(world, tag);
        return tower == null ? 0.0F : tower.getHealth();
    }

    private static void buff(List<? extends LivingEntity> targets, StatusEffect effect, int duration, int amplifier) {
        for (LivingEntity entity : targets) entity.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier));
    }

    private static void debuff(List<? extends LivingEntity> targets, StatusEffect effect, int duration, int amplifier) {
        for (LivingEntity entity : targets) entity.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier));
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
        double z = arenaSpawn.getZ() + 7.0;
        if (hasTeam(player, "red")) z = arenaSpawn.getZ() - 10.0;
        else if (hasTeam(player, "blue")) z = arenaSpawn.getZ() + 10.0;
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

    private static void ensureObjectives(MinecraftServer server) {
        Scoreboard scoreboard = server.getScoreboard();
        if (scoreboard.getNullableObjective(MANA_OBJECTIVE) == null) {
            scoreboard.addObjective(MANA_OBJECTIVE, ScoreboardCriterion.DUMMY,
                    Text.literal("Мана"), ScoreboardCriterion.RenderType.INTEGER);
        }
        if (scoreboard.getNullableObjective(LEVEL_OBJECTIVE) == null) {
            scoreboard.addObjective(LEVEL_OBJECTIVE, ScoreboardCriterion.DUMMY,
                    Text.literal("Уровень генератора"), ScoreboardCriterion.RenderType.INTEGER);
        }
    }

    private static int getMana(MinecraftServer server, ServerPlayerEntity player) {
        ensureObjectives(server);
        return server.getScoreboard().getPlayerScore(player.getEntityName(),
                server.getScoreboard().getNullableObjective(MANA_OBJECTIVE)).getScore();
    }

    private static void setMana(MinecraftServer server, ServerPlayerEntity player, int amount) {
        ensureObjectives(server);
        server.getScoreboard().getPlayerScore(player.getEntityName(),
                server.getScoreboard().getNullableObjective(MANA_OBJECTIVE)).setScore(Math.max(0, Math.min(MAX_MANA, amount)));
    }

    private static int getManaLevel(MinecraftServer server, ServerPlayerEntity player) {
        ensureObjectives(server);
        return server.getScoreboard().getPlayerScore(player.getEntityName(),
                server.getScoreboard().getNullableObjective(LEVEL_OBJECTIVE)).getScore();
    }

    private static void setManaLevel(MinecraftServer server, ServerPlayerEntity player, int level) {
        ensureObjectives(server);
        server.getScoreboard().getPlayerScore(player.getEntityName(),
                server.getScoreboard().getNullableObjective(LEVEL_OBJECTIVE)).setScore(Math.max(0, Math.min(MAX_MANA_LEVEL, level)));
    }

    private static int manaRate(int level) {
        return 4 + Math.max(0, level) * 2;
    }

    private static int manaUpgradeCost(int currentLevel) {
        return 120 + currentLevel * 110;
    }

    private static void syncStats(MinecraftServer server, ServerPlayerEntity player) {
        var buffer = PacketByteBufs.create();
        int level = getManaLevel(server, player);
        buffer.writeInt(getMana(server, player));
        buffer.writeInt(manaRate(level));
        buffer.writeInt(level);
        buffer.writeInt(level >= MAX_MANA_LEVEL ? -1 : manaUpgradeCost(level));
        buffer.writeInt(wave);
        buffer.writeString(mode.name().toLowerCase(Locale.ROOT));
        buffer.writeString(difficulty.id);
        ServerWorld world = player.getServerWorld();
        buffer.writeFloat(towerHealth(world, "tc_tower_red"));
        buffer.writeFloat(towerHealth(world, "tc_tower_blue"));
        buffer.writeBoolean(player.getVehicle() instanceof UnitEntity);
        ServerPlayNetworking.send(player, SYNC_STATS, buffer);
    }

    private enum MatchMode { NONE, DUEL, COOP }

    private enum Difficulty {
        EASY("easy", "Лёгкая", 1200, 0, 0.78, 0.78),
        NORMAL("normal", "Нормальная", 900, 1, 1.0, 1.0),
        HARD("hard", "Сложная", 700, 2, 1.35, 1.28),
        NIGHTMARE("nightmare", "Кошмарная", 500, 4, 1.8, 1.65);

        final String id;
        final String label;
        final int waveIntervalTicks;
        final int extraEnemies;
        final double healthMultiplier;
        final double damageMultiplier;

        Difficulty(String id, String label, int waveIntervalTicks, int extraEnemies,
                    double healthMultiplier, double damageMultiplier) {
            this.id = id;
            this.label = label;
            this.waveIntervalTicks = waveIntervalTicks;
            this.extraEnemies = extraEnemies;
            this.healthMultiplier = healthMultiplier;
            this.damageMultiplier = damageMultiplier;
        }

        static Difficulty fromId(String id) {
            for (Difficulty value : values()) if (value.id.equalsIgnoreCase(id)) return value;
            return NORMAL;
        }
    }

    private record UnitSpec(String id, String name, String ability, int cost, int abilityCost,
                            double health, double damage, double speed, EntityType<UnitEntity> type) {
        static UnitSpec byId(String id) {
            return switch (id.toLowerCase(Locale.ROOT)) {
                case "hrun" -> new UnitSpec("hrun", "Хрюн IV — Император", "Императорское хрюканье",
                        350, 80, 1000, 110, 0.18, ModEntities.HRUN);
                case "ronin" -> new UnitSpec("ronin", "Теневой ронин", "Шаг тени",
                        70, 40, 100, 16, 0.34, ModEntities.RONIN);
                case "golem" -> new UnitSpec("golem", "Кристальный голем", "Кристальная броня",
                        170, 70, 480, 28, 0.16, ModEntities.GOLEM);
                case "storm_mage" -> new UnitSpec("storm_mage", "Штормовой маг", "Грозовой разряд",
                        120, 55, 85, 10, 0.23, ModEntities.STORM_MAGE);
                case "burrower" -> new UnitSpec("burrower", "Подкопник", "Подземный рывок",
                        95, 45, 130, 18, 0.30, ModEntities.BURROWER);
                case "rune_knight" -> new UnitSpec("rune_knight", "Рунный рыцарь", "Рунический щит",
                        115, 50, 250, 22, 0.19, ModEntities.RUNE_KNIGHT);
                case "chicken_knight" -> new UnitSpec("chicken_knight", "Курицарь", "Боевой клекот",
                        65, 30, 65, 9, 0.28, ModEntities.CHICKEN_KNIGHT);
                case "goblin_accountant" -> new UnitSpec("goblin_accountant", "Гоблин-бухгалтер", "Аудит реальности",
                        85, 35, 110, 12, 0.27, ModEntities.GOBLIN_ACCOUNTANT);
                default -> null;
            };
        }
    }
}
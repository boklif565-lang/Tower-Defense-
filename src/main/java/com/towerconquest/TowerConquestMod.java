package com.towerconquest;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.List;
import java.util.Locale;

public final class TowerConquestMod implements ModInitializer {
    public static final String MOD_ID = "tower_conquest";
    private static final String MANA = "tc_mana";
    private static final int MAX_MANA = 500;
    private static boolean running;
    private static Mode mode = Mode.NONE;
    private static int wave;
    private static long ticks;

    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
            dispatcher.register(CommandManager.literal("tc")
                .then(CommandManager.literal("help").executes(c -> help(c.getSource())))
                .then(CommandManager.literal("start").then(CommandManager.argument("mode", StringArgumentType.word())
                    .suggests((c,b) -> { b.suggest("duel"); b.suggest("coop"); return b.buildFuture(); })
                    .executes(c -> start(c.getSource(), StringArgumentType.getString(c,"mode")))))
                .then(CommandManager.literal("stop").executes(c -> stop(c.getSource())))
                .then(CommandManager.literal("status").executes(c -> status(c.getSource())))
                .then(CommandManager.literal("mana").executes(c -> mana(c.getSource())))
                .then(CommandManager.literal("team").then(CommandManager.argument("side", StringArgumentType.word())
                    .suggests((c,b) -> { b.suggest("red"); b.suggest("blue"); return b.buildFuture(); })
                    .executes(c -> team(c.getSource(), StringArgumentType.getString(c,"side")))))
                .then(CommandManager.literal("summon").then(CommandManager.argument("unit", StringArgumentType.word())
                    .suggests((c,b) -> { for (String id : Unit.IDS) b.suggest(id); return b.buildFuture(); })
                    .executes(c -> summon(c.getSource(), StringArgumentType.getString(c,"unit")))))
                .then(CommandManager.literal("ability").then(CommandManager.argument("unit", StringArgumentType.word())
                    .suggests((c,b) -> { for (String id : Unit.IDS) b.suggest(id); return b.buildFuture(); })
                    .executes(c -> ability(c.getSource(), StringArgumentType.getString(c,"unit")))))
            ));
        ServerTickEvents.END_SERVER_TICK.register(TowerConquestMod::tick);
    }

    private static int help(ServerCommandSource s) {
        tell(s, "/tc start duel|coop — начать матч", Formatting.GOLD);
        tell(s, "/tc team red|blue — выбрать сторону в дуэли", Formatting.AQUA);
        tell(s, "/tc summon <unit> — призвать юнита за ману", Formatting.GREEN);
        tell(s, "/tc ability <unit> — способность за ману", Formatting.LIGHT_PURPLE);
        tell(s, "/tc mana, /tc status, /tc stop", Formatting.YELLOW);
        tell(s, "Юниты: hrun, ronin, golem, storm_mage, burrower, rune_knight, chicken_knight, goblin_accountant", Formatting.GRAY);
        return 1;
    }

    private static int start(ServerCommandSource s, String raw) {
        Mode selected = switch (raw.toLowerCase(Locale.ROOT)) {
            case "duel" -> Mode.DUEL; case "coop" -> Mode.COOP; default -> Mode.NONE;
        };
        if (selected == Mode.NONE) { s.sendError(Text.literal("Выбери duel или coop.")); return 0; }
        running = true; mode = selected; wave = 0; ticks = 0;
        for (ServerPlayerEntity p : s.getServer().getPlayerManager().getPlayerList()) {
            setMana(s.getServer(), p, 150);
            p.getCommandTags().remove("tc_red"); p.getCommandTags().remove("tc_blue"); p.getCommandTags().remove("tc_coop");
            s.getServer().getScoreboard().clearPlayerTeam(p.getEntityName());
            if (selected == Mode.COOP) { p.addCommandTag("tc_coop"); assign(s.getServer(), p, "tc_coop"); }
        }
        broadcast(s.getServer(), selected == Mode.DUEL
            ? "⚔ PvP-дуэль началась! Выберите /tc team red или /tc team blue."
            : "🤝 Кооператив начался! Первая волна через 45 секунд.", Formatting.GOLD);
        return 1;
    }

    private static int stop(ServerCommandSource s) {
        running = false; mode = Mode.NONE; wave = 0;
        for (ServerPlayerEntity p : s.getServer().getPlayerManager().getPlayerList()) {
            p.getCommandTags().remove("tc_red"); p.getCommandTags().remove("tc_blue"); p.getCommandTags().remove("tc_coop");
            s.getServer().getScoreboard().clearPlayerTeam(p.getEntityName());
        }
        broadcast(s.getServer(), "Матч Tower Conquest завершён.", Formatting.YELLOW);
        return 1;
    }

    private static int status(ServerCommandSource s) {
        tell(s, running ? "Матч: " + mode + (mode == Mode.COOP ? ", волна " + wave : "") : "Матч не запущен", Formatting.GOLD);
        return 1;
    }

    private static int mana(ServerCommandSource s) {
        ServerPlayerEntity p = player(s); if (p == null) return 0;
        tell(s, "Мана: " + getMana(s.getServer(), p) + "/" + MAX_MANA, Formatting.AQUA); return 1;
    }

    private static int team(ServerCommandSource s, String raw) {
        ServerPlayerEntity p = player(s); if (p == null) return 0;
        String side = raw.toLowerCase(Locale.ROOT);
        if (!running || mode != Mode.DUEL) { s.sendError(Text.literal("Выбор стороны доступен только в дуэли.")); return 0; }
        if (!side.equals("red") && !side.equals("blue")) { s.sendError(Text.literal("Сторона: red или blue.")); return 0; }
        p.getCommandTags().remove("tc_red"); p.getCommandTags().remove("tc_blue"); p.addCommandTag("tc_" + side);
        assign(s.getServer(), p, "tc_" + side);
        tell(s, side.equals("red") ? "Ты за КРАСНЫХ." : "Ты за СИНИХ.", side.equals("red") ? Formatting.RED : Formatting.BLUE);
        return 1;
    }

    private static int summon(ServerCommandSource s, String raw) {
        ServerPlayerEntity p = player(s); if (p == null) return 0;
        Unit u = Unit.of(raw.toLowerCase(Locale.ROOT));
        if (u == null) { s.sendError(Text.literal("Неизвестный юнит. /tc help")); return 0; }
        if (!running) { s.sendError(Text.literal("Сначала /tc start duel или /tc start coop.")); return 0; }
        if (mode == Mode.DUEL && !p.getCommandTags().contains("tc_red") && !p.getCommandTags().contains("tc_blue")) {
            s.sendError(Text.literal("Сначала выбери сторону: /tc team red или blue.")); return 0;
        }
        int current = getMana(s.getServer(), p);
        if (current < u.cost) { s.sendError(Text.literal("Нужно " + u.cost + " маны, у тебя " + current + ".")); return 0; }
        World world = p.getWorld();
        BlockPos pos = p.getBlockPos().offset(p.getHorizontalFacing(), 2);
        ZombieEntity mob = EntityType.ZOMBIE.create(world);
        if (mob == null) { s.sendError(Text.literal("Не удалось создать юнита.")); return 0; }
        mob.refreshPositionAndAngles(pos, p.getYaw(), 0);
        mob.setCustomName(Text.literal(u.name).formatted(u.color)); mob.setCustomNameVisible(true); mob.setPersistent();
        mob.addCommandTag("tc_ally"); mob.addCommandTag("tc_unit_" + u.id);
        for (String tag : List.of("tc_red","tc_blue","tc_coop")) if (p.getCommandTags().contains(tag)) mob.addCommandTag(tag);
        // Faction is copied through command tags. Scoreboard teams are player-only here.
        attribute(mob, EntityAttributes.GENERIC_MAX_HEALTH, u.hp);
        attribute(mob, EntityAttributes.GENERIC_MOVEMENT_SPEED, u.speed);
        attribute(mob, EntityAttributes.GENERIC_ATTACK_DAMAGE, u.damage);
        mob.setHealth((float)u.hp);
        if (u.tank) mob.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 24000, 0));
        if (!world.spawnEntity(mob)) { s.sendError(Text.literal("Не удалось разместить юнита.")); return 0; }
        setMana(s.getServer(), p, current - u.cost);
        tell(s, "Призван " + u.name + " (−" + u.cost + " маны).", Formatting.GREEN);
        return 1;
    }

    private static int ability(ServerCommandSource s, String raw) {
        ServerPlayerEntity p = player(s); if (p == null) return 0;
        Unit u = Unit.of(raw.toLowerCase(Locale.ROOT));
        if (u == null) { s.sendError(Text.literal("Неизвестный юнит.")); return 0; }
        if (!running) { s.sendError(Text.literal("Сначала начни матч.")); return 0; }
        int current = getMana(s.getServer(), p);
        if (current < u.abilityCost) { s.sendError(Text.literal("Для способности нужно " + u.abilityCost + " маны.")); return 0; }
        switch (u.id) {
            case "hrun" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 160, 1)); nearby(p, StatusEffects.WEAKNESS, 100, 0, 8); }
            case "ronin" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 2)); p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 100, 0)); }
            case "golem" -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 240, 2));
            case "storm_mage" -> { nearby(p, StatusEffects.SLOWNESS, 100, 1, 10); nearby(p, StatusEffects.WEAKNESS, 100, 0, 10); }
            case "burrower" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 120, 0)); p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 120, 1)); }
            case "rune_knight" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 200, 1)); p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1)); }
            case "chicken_knight" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 1)); nearby(p, StatusEffects.NAUSEA, 80, 0, 5); }
            case "goblin_accountant" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 300, 0)); p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 200, 1)); }
            default -> { return 0; }
        }
        setMana(s.getServer(), p, current - u.abilityCost);
        tell(s, "Способность «" + u.ability + "» активирована (−" + u.abilityCost + " маны).", Formatting.LIGHT_PURPLE);
        return 1;
    }

    private static void nearby(ServerPlayerEntity p, StatusEffect effect, int duration, int amp, double radius) {
        List<LivingEntity> entities = p.getWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(radius),
            e -> e != p && !e.getCommandTags().contains("tc_ally") && !e.isTeammate(p));
        for (LivingEntity e : entities) e.addStatusEffect(new StatusEffectInstance(effect, duration, amp));
    }

    private static void tick(MinecraftServer server) {
        if (!running) return;
        ticks++;
        if (ticks % 20 == 0) {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                setMana(server, p, Math.min(MAX_MANA, getMana(server, p) + 2));
                if (mode == Mode.COOP && !p.getCommandTags().contains("tc_coop")) {
                    p.addCommandTag("tc_coop"); assign(server, p, "tc_coop");
                }
            }
        }
        if (mode == Mode.COOP && ticks % 900 == 0) spawnWave(server);
    }

    private static void spawnWave(MinecraftServer server) {
        wave++;
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        int count = Math.min(2 + wave, 12);
        for (ServerPlayerEntity p : players) for (int i = 0; i < count; i++) {
            ZombieEntity enemy = EntityType.ZOMBIE.create(p.getWorld());
            if (enemy == null) continue;
            double angle = Math.PI * 2 * i / Math.max(1, count);
            enemy.refreshPositionAndAngles(p.getX() + Math.cos(angle)*9, p.getY(), p.getZ() + Math.sin(angle)*9, p.getYaw(), 0);
            enemy.setPersistent(); enemy.addCommandTag("tc_enemy");
            enemy.setCustomName(Text.literal("Враг волны " + wave).formatted(Formatting.DARK_RED)); enemy.setCustomNameVisible(true);
            double hp = 20 + wave * 4;
            attribute(enemy, EntityAttributes.GENERIC_MAX_HEALTH, hp);
            attribute(enemy, EntityAttributes.GENERIC_ATTACK_DAMAGE, 3 + wave * .6);
            enemy.setHealth((float)hp); p.getWorld().spawnEntity(enemy);
        }
        broadcast(server, "ВОЛНА " + wave + "! Врагов на каждого игрока: " + count, Formatting.RED);
    }

    private static void ensureObjective(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        if (board.getNullableObjective(MANA) == null) {
            ScoreboardObjective obj = board.addObjective(MANA, ScoreboardCriterion.DUMMY, Text.literal("Мана"), ScoreboardCriterion.RenderType.INTEGER);
            board.setObjectiveSlot(Scoreboard.SIDEBAR_DISPLAY_SLOT_ID, obj);
        }
    }
    private static int getMana(MinecraftServer server, ServerPlayerEntity p) {
        ensureObjective(server);
        return server.getScoreboard().getPlayerScore(p.getEntityName(), server.getScoreboard().getNullableObjective(MANA)).getScore();
    }
    private static void setMana(MinecraftServer server, ServerPlayerEntity p, int amount) {
        ensureObjective(server);
        server.getScoreboard().getPlayerScore(p.getEntityName(), server.getScoreboard().getNullableObjective(MANA)).setScore(Math.max(0, amount));
    }
    private static ServerPlayerEntity player(ServerCommandSource s) {
        try { return s.getPlayerOrThrow(); } catch (Exception e) { s.sendError(Text.literal("Команда доступна только игроку.")); return null; }
    }
    private static void assign(MinecraftServer server, Entity entity, String name) {
        Scoreboard board = server.getScoreboard();
        Team team = board.getTeam(name);
        if (team == null) team = board.addTeam(name);
        team.setFriendlyFireAllowed(false);
        board.clearPlayerTeam(entity.getEntityName());
        board.addPlayerToTeam(entity.getEntityName(), team);
    }
    private static void attribute(LivingEntity e, EntityAttribute a, double value) {
        EntityAttributeInstance instance = e.getAttributeInstance(a);
        if (instance != null) instance.setBaseValue(value);
    }
    private static void tell(ServerCommandSource s, String message, Formatting color) {
        s.sendFeedback(() -> Text.literal(message).formatted(color), false);
    }
    private static void broadcast(MinecraftServer server, String message, Formatting color) {
        server.getPlayerManager().broadcast(Text.literal(message).formatted(color), false);
    }

    private enum Mode { NONE, DUEL, COOP }
    private record Unit(String id, String name, String ability, int cost, int abilityCost,
                        double hp, double damage, double speed, boolean tank, Formatting color) {
        static final String[] IDS = {"hrun","ronin","golem","storm_mage","burrower","rune_knight","chicken_knight","goblin_accountant"};
        static Unit of(String id) {
            return switch (id) {
                case "hrun" -> new Unit(id,"Хрюн IV — Император Свиного Королевства","Императорское хрюканье",350,80,250,16,.18,true,Formatting.GOLD);
                case "ronin" -> new Unit(id,"Теневой ронин","Шаг тени",70,40,40,9,.36,false,Formatting.DARK_PURPLE);
                case "golem" -> new Unit(id,"Кристальный голем","Кристальная броня",160,70,160,14,.12,true,Formatting.AQUA);
                case "storm_mage" -> new Unit(id,"Штормовой маг","Грозовой разряд",120,55,36,6,.22,false,Formatting.BLUE);
                case "burrower" -> new Unit(id,"Подкопник","Подземный рывок",90,40,55,9,.27,false,Formatting.DARK_GREEN);
                case "rune_knight" -> new Unit(id,"Рунный рыцарь","Рунический щит",110,45,110,12,.17,true,Formatting.LIGHT_PURPLE);
                case "chicken_knight" -> new Unit(id,"Курицарь","Боевой клекот",60,30,28,5,.30,false,Formatting.YELLOW);
                case "goblin_accountant" -> new Unit(id,"Гоблин-бухгалтер","Аудит реальности",80,35,38,4,.24,false,Formatting.GREEN);
                default -> null;
            };
        }
    }
}
